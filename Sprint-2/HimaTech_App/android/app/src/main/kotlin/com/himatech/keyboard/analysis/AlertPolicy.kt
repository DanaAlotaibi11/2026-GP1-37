package com.himatech.keyboard.analysis

/**
 * Decides which messages raise a parent alert.
 *
 * The keyboard re-analyzes the message after every word, so a message has many results. Only the
 * LAST result of a message counts, and only once the message ends (sent, or field left). That gives
 * one alert per message instead of one per word.
 *
 * A message raises an alert when its last result is a harmful Type with calibrated p >= [minConfidence].
 * FakeClassifier results (model failed to load) never raise alerts.
 *
 * All calls come from the analysis worker thread; synchronized anyway in case that changes.
 */
class AlertPolicy(val minConfidence: Float = DEFAULT_MIN_CONFIDENCE) {
    private var last: RiskResult? = null

    @Synchronized
    fun onResult(result: RiskResult) {
        last = result
    }

    /** Last result of the current message (before [onMessageEnd] forgets it). */
    @Synchronized
    fun lastResult(): RiskResult? = last

    /** The message ended. Returns the result to alert on, or null. Always forgets the message. */
    @Synchronized
    fun onMessageEnd(): RiskResult? {
        val result = last ?: return null
        last = null
        return result.takeIf { it.modelVersion != FAKE_MODEL && it.isRisk && it.confidence >= minConfidence }
    }

    @Synchronized
    fun reset() {
        last = null
    }

    companion object {
        /** Restored from Sprint 1. p is now temperature-calibrated, so the team may revisit the value. */
        const val DEFAULT_MIN_CONFIDENCE = 0.80f
        const val FAKE_MODEL = "fake-v0"
    }
}
