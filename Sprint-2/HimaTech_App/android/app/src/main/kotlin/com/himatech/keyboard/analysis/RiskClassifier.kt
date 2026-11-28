package com.himatech.keyboard.analysis

/** NONE: the model gives neither role (training Role "Normal"). UNCLEAR: no model decision (FakeClassifier). */
enum class Role(val wire: String) { VICTIM("victim"), AGGRESSOR("aggressor"), NONE("none"), UNCLEAR("unclear") }

data class RiskResult(
    /** The model's label as written in config.json id2label, e.g. "Threatening", "secrecy", "Normal". */
    val type: String,
    val role: Role,
    val confidence: Float,
    val modelVersion: String,
    /** Higher of the two Role outputs, ignoring the threshold: the risk-score track. Null when unknown (fake). */
    val track: Role? = null,
) {
    val info: TypeInfo get() = TypeInfo.of(type)
    val isRisk: Boolean get() = info.category != TypeInfo.NORMAL
}

/**
 * The hook the on-device model plugs into.
 *
 * [message] is what the child just typed. [context] is the child's earlier messages
 * in the same app, oldest first. Both are only in memory and are dropped after the call.
 * Called on a background thread, never on the main thread.
 */
interface RiskClassifier {
    fun classify(message: String, context: List<String>): RiskResult
    fun close() {}
}
