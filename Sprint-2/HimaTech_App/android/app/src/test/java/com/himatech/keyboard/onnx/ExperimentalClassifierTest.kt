package com.himatech.keyboard.onnx

import com.himatech.keyboard.analysis.*
import org.junit.Assert.*
import org.junit.Test

class ExperimentalClassifierTest {
    private var loads = 0
    private var closes = 0
    private val real = object : RiskClassifier {
        override fun classify(message: String, context: List<String>): RiskResult {
            assertTrue(context.isEmpty())
            return RiskResult("Normal", Role.UNCLEAR, .9f, "fp32-test")
        }
        override fun close() { closes++ }
    }
    @Test fun defaultFakeAndSessionReuse() {
        val c = ExperimentalClassifier({ loads++; real }, { true })
        assertEquals("fake-v0", c.classify("hello", emptyList()).modelVersion)
        assertEquals(0, loads)
        c.setEnabled(true)
        repeat(2) { assertEquals("fp32-test", c.classify("hello", listOf("ignored")).modelVersion) }
        assertEquals(1, loads)
        c.setEnabled(false)
        assertEquals(0, closes) // UI toggle must not close a running native session.
        c.releaseIfDisabled()
        c.close()
        assertEquals(1, closes)
    }
    @Test fun lowMemoryPausesAndRecoversWithoutLoadingUntilSafe() {
        var safe = false
        val c = ExperimentalClassifier({ loads++; real }, { safe })
        c.setEnabled(true)
        assertEquals("fake-v0", c.classify("hello", emptyList()).modelVersion)
        assertTrue(c.enabled)
        assertEquals(0, loads)
        safe = true
        assertEquals("fp32-test", c.classify("synthetic", emptyList()).modelVersion)
        assertEquals(1, loads)
        c.pauseForMemory()
        assertTrue(c.enabled)
        assertEquals(1, closes)
        assertEquals("fp32-test", c.classify("synthetic", emptyList()).modelVersion)
        assertEquals(2, loads)
    }
    @Test fun failureDoesNotRetry() {
        val c = ExperimentalClassifier({ loads++; error("load failure") }, { true })
        c.setEnabled(true)
        repeat(2) { c.classify("hello", emptyList()) }
        assertEquals(1, loads)
        assertFalse(c.enabled)
    }
}
