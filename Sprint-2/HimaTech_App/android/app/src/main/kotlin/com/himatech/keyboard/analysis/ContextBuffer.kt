package com.himatech.keyboard.analysis

/**
 * The last few messages the child sent, per app, in memory only.
 * Gives the model context ("أنت غبي 😂" after a joke reads differently).
 * Never written to disk. Old messages expire, and [clear] wipes everything.
 */
class ContextBuffer(
    private val maxMessages: Int = 5,
    private val ttlMillis: Long = 10 * 60 * 1000L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private class Entry(val text: String, val at: Long)

    private val byApp = HashMap<String, ArrayDeque<Entry>>()

    @Synchronized
    fun add(app: String, message: String) {
        val q = byApp.getOrPut(app) { ArrayDeque() }
        q.addLast(Entry(message, clock()))
        while (q.size > maxMessages) q.removeFirst()
    }

    /** Oldest first, expired messages removed. */
    @Synchronized
    fun recent(app: String): List<String> {
        val q = byApp[app] ?: return emptyList()
        val cutoff = clock() - ttlMillis
        while (q.isNotEmpty() && q.first().at < cutoff) q.removeFirst()
        if (q.isEmpty()) byApp.remove(app)
        return q.map { it.text }
    }

    @Synchronized
    fun clear() = byApp.clear()
}
