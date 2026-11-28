package com.himatech.keyboard.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotSame
import org.junit.Test
import java.time.Instant
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

/** Runs tasks inline so tests are deterministic. */
private class DirectExecutor : AbstractExecutorService() {
    override fun execute(command: Runnable) = command.run()
    override fun shutdown() {}
    override fun shutdownNow(): MutableList<Runnable> = mutableListOf()
    override fun isShutdown() = false
    override fun isTerminated() = false
    override fun awaitTermination(timeout: Long, unit: TimeUnit) = true
}

class AnalysisPipelineTest {
    private val events = mutableListOf<RiskEvent>()
    private val seenContext = mutableListOf<List<String>>()
    private var calls = 0
    private val profile = ChildProfile("c_1", "9-11")

    private fun pipeline(classifier: RiskClassifier, errors: MutableList<Throwable> = mutableListOf()) =
        AnalysisPipeline(
            classifier = classifier,
            sink = { events += it },
            profile = profile,
            executor = DirectExecutor(),
            clock = { Instant.parse("2026-10-12T21:37:15Z") },
            onError = { errors += it },
        )

    private val recording = object : RiskClassifier {
        val fake = FakeClassifier()
        override fun classify(message: String, context: List<String>): RiskResult {
            calls++; seenContext += context
            return fake.classify(message, context)
        }
    }

    @Test fun riskyMessageBecomesTextFreeEvent() {
        pipeline(recording).submit("com.whatsapp", MessageTracker.Pending("هلا #test_bullying", true, false))
        assertEquals(1, events.size)
        val map = events[0].toMap()
        assertEquals("cyberbullying", map["category"])
        assertEquals("Insulting_Flaming", map["type"])
        assertEquals(1, map["severity"])
        assertEquals("2026-10-12T21:00", map["time_bucket"])
        assertFalse(map.values.any { it.toString().contains("هلا") })
        assertEquals(
            setOf(
                "child_id", "time_bucket", "category", "type", "role", "severity", "type_weight",
                "confidence", "age_band", "model_version",
            ),
            map.keys,
        )
    }

    @Test fun normalMessageSendsNothing() {
        pipeline(recording).submit("app", MessageTracker.Pending("صباح الخير", true, false))
        assertEquals(0, events.size)
    }

    @Test fun contextIsPerAppAndOnlySentMessages() {
        val p = pipeline(recording)
        p.submit("a", MessageTracker.Pending("draft", isFinal = false, alreadyAnalyzed = false))
        p.submit("a", MessageTracker.Pending("one", isFinal = true, alreadyAnalyzed = false))
        p.submit("b", MessageTracker.Pending("other app", isFinal = true, alreadyAnalyzed = false))
        p.submit("a", MessageTracker.Pending("two", isFinal = true, alreadyAnalyzed = false))
        assertEquals(listOf(emptyList(), emptyList(), emptyList(), listOf("one")), seenContext)
    }

    @Test fun alreadyAnalyzedIsNotClassifiedAgain() {
        val p = pipeline(recording)
        p.submit("a", MessageTracker.Pending("x #test_threat", isFinal = false, alreadyAnalyzed = false))
        p.submit("a", MessageTracker.Pending("x #test_threat", isFinal = true, alreadyAnalyzed = true))
        p.submit("a", MessageTracker.Pending("next", isFinal = true, alreadyAnalyzed = false))
        assertEquals(2, calls)
        assertEquals(1, events.size)
        assertEquals(listOf("x #test_threat"), seenContext.last())
    }

    @Test fun classifierFailureIsReportedAndPipelineContinues() {
        val errors = mutableListOf<Throwable>()
        val boom = object : RiskClassifier {
            override fun classify(message: String, context: List<String>): RiskResult = error("model crashed")
        }
        val p = pipeline(boom, errors)
        p.submit("a", MessageTracker.Pending("x", true, false))
        p.submit("a", MessageTracker.Pending("y", true, false))
        assertEquals(2, errors.size)
        assertTrue(events.isEmpty())
    }

    @Test fun modelLabelsMapToCategoryAndSeverity() {
        val model = object : RiskClassifier {
            override fun classify(message: String, context: List<String>) =
                RiskResult("Personal disclosure", Role.UNCLEAR, 0.95f, "t")
        }
        pipeline(model).submit("a", MessageTracker.Pending("x", true, false))
        assertEquals("grooming", events.single().category)
        assertEquals(100.0 / 3, events.single().typeWeight, 1e-9)
    }

    @Test fun lowConfidenceIsDropped() {
        val unsure = object : RiskClassifier {
            override fun classify(message: String, context: List<String>) =
                RiskResult("Threatening", Role.UNCLEAR, 0.79f, "t")
        }
        pipeline(unsure).submit("a", MessageTracker.Pending("x", true, false))
        assertTrue(events.isEmpty())
    }

    @Test fun diagnosticModeReportsAllScoresWithoutEventsOrContext() {
        val results = mutableListOf<RiskResult>()
        val c = object : RiskClassifier {
            override fun classify(message: String, context: List<String>): RiskResult {
                assertTrue(context.isEmpty())
                return RiskResult("Threatening", Role.UNCLEAR, .1f, "experimental")
            }
        }
        val p = AnalysisPipeline(c, { events += it }, profile, DirectExecutor(),
            diagnosticOnly = true, onResult = { results += it })
        repeat(2) { p.submit("app", MessageTracker.Pending("synthetic", true, false)) }
        assertEquals(2, results.size)
        assertTrue(events.isEmpty())
    }

    @Test fun backgroundInferenceCoalescesPendingWork() {
        val executor = Executors.newSingleThreadExecutor()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val done = CountDownLatch(2)
        val messages = java.util.Collections.synchronizedList(mutableListOf<String>())
        val caller = Thread.currentThread()
        val c = object : RiskClassifier {
            override fun classify(message: String, context: List<String>): RiskResult {
                assertNotSame(caller, Thread.currentThread())
                messages += message
                if (message == "first") { entered.countDown(); check(release.await(3, TimeUnit.SECONDS)) }
                return RiskResult("Normal", Role.UNCLEAR, .9f, "test")
            }
        }
        val p = AnalysisPipeline(c, { error("No events allowed") }, profile, executor,
            diagnosticOnly = true, onResult = { done.countDown() })
        try {
            p.submit("app", MessageTracker.Pending("first", false, false))
            assertTrue(entered.await(3, TimeUnit.SECONDS))
            p.submit("app", MessageTracker.Pending("superseded", false, false))
            p.submit("app", MessageTracker.Pending("latest", false, false))
            release.countDown()
            assertTrue(done.await(3, TimeUnit.SECONDS))
            assertEquals(listOf("first", "latest"), messages)
        } finally { release.countDown(); p.shutdown() }
        assertTrue(executor.awaitTermination(3, TimeUnit.SECONDS))
    }

    @Test fun shutdownWaitsForInferenceBeforeClosingAndSuppressesResult() {
        val executor = Executors.newSingleThreadExecutor()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        var closed = false
        val c = object : RiskClassifier {
            override fun classify(message: String, context: List<String>): RiskResult {
                entered.countDown()
                check(release.await(3, TimeUnit.SECONDS))
                check(!closed)
                return RiskResult("Normal", Role.UNCLEAR, .9f, "test")
            }
            override fun close() { closed = true }
        }
        val results = mutableListOf<RiskResult>()
        val p = AnalysisPipeline(c, { error("No events") }, profile, executor,
            diagnosticOnly = true, onResult = { results += it })
        p.submit("app", MessageTracker.Pending("first", false, false))
        try {
            assertTrue(entered.await(3, TimeUnit.SECONDS))
            p.shutdown()
            assertFalse(closed)
        } finally { release.countDown() }
        assertTrue(executor.awaitTermination(3, TimeUnit.SECONDS))
        assertTrue(closed)
        assertTrue(results.isEmpty())
    }

    @Test fun messageEndReportsTheAppItWasTypedIn() {
        val ended = mutableListOf<String>()
        val p = AnalysisPipeline(classifier = recording, sink = { events += it }, profile = profile,
            executor = DirectExecutor(), diagnosticOnly = true, onMessageEnd = { ended += it })
        p.submit("com.whatsapp", MessageTracker.Pending("هلا", false, false))
        assertTrue(ended.isEmpty())
        p.submit("com.whatsapp", MessageTracker.Pending("هلا والله", true, false))
        assertEquals(listOf("com.whatsapp"), ended)
    }
}
