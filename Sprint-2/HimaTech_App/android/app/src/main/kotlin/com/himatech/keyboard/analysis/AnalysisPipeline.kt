package com.himatech.keyboard.analysis

import java.time.Instant
import java.util.concurrent.ExecutorService

/**
 * Runs the classifier off the main thread and turns a risky result into a text-free [RiskEvent].
 *
 * Text rules (from the plan):
 *  - text lives only in memory and is dropped right after analysis, even when analysis fails;
 *  - nothing here logs or sends text.
 * JVM strings can't be zeroed, so "dropped" means no reference is kept; the GC reclaims it.
 */
class AnalysisPipeline(
    private val classifier: RiskClassifier,
    private val sink: EventSink,
    private val profile: ChildProfile,
    private val executor: ExecutorService,
    private val context: ContextBuffer = ContextBuffer(),
    // Legacy event policy; never used for experimental diagnostic results.
    private val minConfidence: Float = 0.80f,
    private val clock: () -> Instant = Instant::now,
    private val onError: (Throwable) -> Unit = {},
    private val diagnosticOnly: Boolean = false,
    private val onResult: (RiskResult) -> Unit = {},
    /** Diagnostic mode: the message was sent or its field left (after its last result, if any). Gets the app's package. */
    private val onMessageEnd: (app: String) -> Unit = {},
    /** Diagnostic mode: right after [onMessageEnd], with the finished message (in memory only; for on-phone word learning). */
    private val onFinalMessage: (MessageTracker.Pending) -> Unit = {},
) {
    private val lock = Any()
    private var latest: Pair<String, MessageTracker.Pending>? = null
    private var draining = false
    @Volatile private var stopped = false
    /**
     * Only sent messages join the context, so a draft analyzed at idle isn't counted twice,
     * and a sent message already classified at idle isn't classified (or reported) again.
     */
    fun submit(app: String, pending: MessageTracker.Pending) {
        if (diagnosticOnly) {
            synchronized(lock) {
                if (stopped) return
                latest = app to pending // At most one pending snapshot; superseded text is released.
                if (!draining) {
                    draining = true
                    executor.execute {
                        while (true) {
                            val work = synchronized(lock) {
                                val next = latest
                                latest = null
                                if (next == null || stopped) { draining = false; null } else next
                            } ?: break
                            analyze(work.first, work.second)
                        }
                    }
                }
            }
            return
        }
        executor.execute {
            analyze(app, pending)
        }
    }

    private fun analyze(app: String, pending: MessageTracker.Pending) {
            var text: String? = pending.message
            try {
                if (!pending.alreadyAnalyzed) {
                    val result = classifier.classify(text!!, if (diagnosticOnly) emptyList() else context.recent(app))
                    if (diagnosticOnly) {
                        if (!stopped) onResult(result)
                    } else if (result.isRisk && result.confidence >= minConfidence) {
                        sink.send(RiskEvent.from(result, profile, clock()))
                    }
                }
                if (diagnosticOnly && pending.isFinal && !stopped) {
                    onMessageEnd(app)
                    onFinalMessage(pending)
                }
                if (!diagnosticOnly && pending.isFinal) context.add(app, text!!)
            } catch (t: Throwable) {
                onError(t) // the throwable must not carry the text; classifiers don't put it there
            } finally {
                text = null
            }
    }

    fun clearPending() = synchronized(lock) { latest = null }

    fun executeControl(action: () -> Unit) = synchronized(lock) {
        if (!stopped) executor.execute(action)
    }

    fun clearContext() = context.clear()

    fun shutdown() {
        synchronized(lock) {
            if (stopped) return
            stopped = true
            latest = null
            context.clear()
            // Close after an in-flight native call finishes, on its owning worker.
            executor.execute { classifier.close() }
            executor.shutdown()
        }
    }
}
