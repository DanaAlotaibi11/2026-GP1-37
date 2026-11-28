package com.himatech.keyboard.onnx

import com.himatech.keyboard.analysis.FakeClassifier
import com.himatech.keyboard.analysis.RiskClassifier
import com.himatech.keyboard.analysis.RiskResult

/** All session operations belong to the pipeline worker; setEnabled never closes native resources. */
class ExperimentalClassifier(
    private val load: () -> RiskClassifier,
    private val resourcesAvailable: (loading: Boolean) -> Boolean,
    private val onStatus: (String) -> Unit = {},
) : RiskClassifier {
    @Volatile var enabled = false
        private set
    private var real: RiskClassifier? = null
    private val fake = FakeClassifier()

    fun setEnabled(value: Boolean) { enabled = value }

    fun releaseIfDisabled() { if (!enabled) close() }

    /** Transient memory pressure releases the session without cancelling the user's FP32 mode. */
    fun pauseForMemory() { close(); onStatus("FP32 paused for memory; next Arabic boundary will recheck resources") }

    override fun classify(message: String, context: List<String>): RiskResult {
        if (!enabled) {
            releaseIfDisabled()
            return fake.classify(message, emptyList())
        }
        var stage = "resource_check"
        try {
            if (!resourcesAvailable(real == null)) {
                pauseForMemory()
                return fake.classify(message, emptyList())
            }
            stage = "model_loading"
            val classifier = real ?: run {
                onStatus("FP32 session initializing")
                load().also { real = it; onStatus("FP32 session loaded") }
            }
            if (!enabled) { close(); return fake.classify(message, emptyList()) }
            stage = "inference"
            onStatus("FP32 Arabic inference started")
            return classifier.classify(message, emptyList())
        } catch (failure: Throwable) {
            enabled = false // No automatic retry after load, inference, or memory failure.
            close()
            onStatus("FP32 disabled: stage=$stage error=${failure.javaClass.simpleName}")
            return fake.classify(message, emptyList())
        }
    }

    override fun close() {
        val old = real
        real = null
        old?.close()
    }
}
