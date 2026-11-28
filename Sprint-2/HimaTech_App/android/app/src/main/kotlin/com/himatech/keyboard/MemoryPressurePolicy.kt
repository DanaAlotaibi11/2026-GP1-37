package com.himatech.keyboard

/** Background/UI-hidden trim notifications alone do not mean the device is short of RAM. */
object MemoryPressurePolicy {
    fun shouldPause(level: Int, lowMemory: Boolean, availableBytes: Long): Boolean =
        level == 10 || level == 15 || lowMemory || availableBytes < 256L * 1024 * 1024
}
