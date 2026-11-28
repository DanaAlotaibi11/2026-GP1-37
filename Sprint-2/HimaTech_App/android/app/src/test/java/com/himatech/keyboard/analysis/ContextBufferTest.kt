package com.himatech.keyboard.analysis

import org.junit.Assert.assertEquals
import org.junit.Test

class ContextBufferTest {
    private var now = 0L
    private val buf = ContextBuffer(maxMessages = 3, ttlMillis = 1000, clock = { now })

    @Test fun keepsOnlyTheLastFew() {
        listOf("1", "2", "3", "4").forEach { buf.add("a", it) }
        assertEquals(listOf("2", "3", "4"), buf.recent("a"))
    }

    @Test fun oldMessagesExpire() {
        buf.add("a", "old"); now = 600
        buf.add("a", "new"); now = 1300
        assertEquals(listOf("new"), buf.recent("a"))
        now = 5000
        assertEquals(emptyList<String>(), buf.recent("a"))
    }

    @Test fun clearWipesEverything() {
        buf.add("a", "x"); buf.add("b", "y")
        buf.clear()
        assertEquals(emptyList<String>(), buf.recent("a") + buf.recent("b"))
    }
}
