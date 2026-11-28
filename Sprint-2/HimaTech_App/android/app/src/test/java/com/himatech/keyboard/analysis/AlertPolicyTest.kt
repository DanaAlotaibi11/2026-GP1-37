package com.himatech.keyboard.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlertPolicyTest {
    private fun result(type: String, p: Float, model: String = "marbertv2") =
        RiskResult(type = type, role = Role.AGGRESSOR, confidence = p, modelVersion = model, track = Role.AGGRESSOR)

    @Test fun onlyTheLastResultOfAMessageCounts() {
        val policy = AlertPolicy()
        policy.onResult(result("Threatening", 0.95f)) // a word in the middle looked risky
        policy.onResult(result("Normal", 0.99f))      // the finished message is normal
        assertNull(policy.onMessageEnd())
    }

    @Test fun harmfulAndConfidentMessageRaisesOneAlert() {
        val policy = AlertPolicy()
        policy.onResult(result("Normal", 0.90f))
        policy.onResult(result("Threatening", 0.97f))
        assertEquals("Threatening", policy.onMessageEnd()?.type)
        assertNull("the message is forgotten after it ends", policy.onMessageEnd())
    }

    @Test fun belowThresholdDoesNotAlert() {
        val policy = AlertPolicy()
        policy.onResult(result("secrecy", 0.79f))
        assertNull(policy.onMessageEnd())
    }

    @Test fun thresholdIsInclusive() {
        val policy = AlertPolicy()
        policy.onResult(result("secrecy", 0.80f))
        assertEquals("secrecy", policy.onMessageEnd()?.type)
    }

    @Test fun fakeClassifierNeverAlerts() {
        val policy = AlertPolicy()
        policy.onResult(result("Threatening", 1f, model = AlertPolicy.FAKE_MODEL))
        assertNull(policy.onMessageEnd())
    }

    @Test fun resetDropsTheMessage() {
        val policy = AlertPolicy()
        policy.onResult(result("Harassment", 0.99f))
        policy.reset()
        assertNull(policy.onMessageEnd())
    }

    @Test fun ageBands() {
        assertEquals("5-8", com.himatech.keyboard.ChildSettings.ageBandOf(8))
        assertEquals("9-11", com.himatech.keyboard.ChildSettings.ageBandOf(9))
        assertEquals("9-11", com.himatech.keyboard.ChildSettings.ageBandOf(11))
        assertEquals("12-15", com.himatech.keyboard.ChildSettings.ageBandOf(12))
    }
}
