package com.himatech.keyboard.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageTrackerTest {
    private val got = mutableListOf<MessageTracker.Pending>()
    private val tracker = MessageTracker { got += it }

    @Test fun typingAloneAnalyzesNothing() {
        assertTrue(tracker.onText("ه"))
        assertTrue(tracker.onText("هلا"))
        assertEquals(0, got.size)
    }

    @Test fun fieldClearedCountsAsSent() {
        tracker.onText("هلا والله ")
        tracker.onText("")
        assertEquals(listOf(MessageTracker.Pending("هلا والله", isFinal = true, alreadyAnalyzed = false)), got)
    }

    @Test fun idleThenSentIsClassifiedOnce() {
        tracker.onText("أنت غبي 😂")
        tracker.onIdle()
        tracker.onIdle()            // no change since last idle: nothing new
        tracker.onText("")
        assertEquals(2, got.size)
        assertFalse(got[0].isFinal)
        assertTrue(got[1].isFinal)
        assertTrue(got[1].alreadyAnalyzed)
    }

    @Test fun editAfterIdleIsAnalyzedAgain() {
        tracker.onText("تعال")
        tracker.onIdle()
        tracker.onText("تعال بيتي")
        tracker.onSend()
        assertFalse(got[1].alreadyAnalyzed)
    }

    @Test fun leavingFieldFinishesDraft() {
        tracker.onText("مسودة")
        tracker.onFieldClosed()
        tracker.onFieldClosed()
        assertEquals(1, got.size)
        assertTrue(got[0].isFinal)
    }

    @Test fun emptyFieldNeverAnalyzed() {
        tracker.onText("   ")
        tracker.onIdle()
        tracker.onSend()
        tracker.onFieldClosed()
        assertEquals(0, got.size)
    }
}
