package com.himatech.keyboard.analysis

/**
 * Decides WHEN to analyze. Not on every key: only when the child
 *  - sends (the app clears the field, or the keyboard's send key is pressed),
 *  - stops typing for a while (idle), or
 *  - leaves the field.
 *
 * It only ever holds the current field's text. The service feeds it snapshots and
 * schedules [onIdle].
 * Not thread-safe: call from the main thread.
 */
class MessageTracker(
    private val analyze: (Pending) -> Unit,
) {
    /**
     * [isFinal]: the message was sent (or the field was left), not just paused.
     * [alreadyAnalyzed]: the same text was classified at idle, so only record it as context.
     */
    data class Pending(val message: String, val isFinal: Boolean, val alreadyAnalyzed: Boolean)

    private var draft: String = ""
    private var lastAnalyzed: String? = null

    /** Field content after any change. Returns true if an idle check should be scheduled. */
    fun onText(text: String): Boolean {
        if (text.isBlank()) {
            // Field went from text to empty: in chat apps this is what sending looks like.
            if (draft.isNotBlank()) finish()
            return false
        }
        if (text == draft) return false
        draft = text
        return true
    }

    /** Keyboard's own send/enter action was used on the field. */
    fun onSend() {
        if (draft.isNotBlank()) finish()
    }

    /** Child paused typing. Analyze the draft so far, but it isn't a sent message yet. */
    fun onIdle() {
        if (draft.isBlank() || draft == lastAnalyzed) return
        lastAnalyzed = draft
        analyze(Pending(draft, isFinal = false, alreadyAnalyzed = false))
    }

    /** Field lost focus or the keyboard closed. */
    fun onFieldClosed() {
        if (draft.isNotBlank()) finish()
        reset()
    }

    fun reset() {
        draft = ""
        lastAnalyzed = null
    }

    private fun finish() {
        analyze(Pending(draft.trim(), isFinal = true, alreadyAnalyzed = draft == lastAnalyzed))
        reset()
    }
}
