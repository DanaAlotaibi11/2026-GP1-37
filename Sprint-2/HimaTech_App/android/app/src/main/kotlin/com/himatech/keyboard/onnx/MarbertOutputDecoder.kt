package com.himatech.keyboard.onnx

import com.himatech.keyboard.analysis.RiskResult
import com.himatech.keyboard.analysis.Role
import kotlin.math.exp

/**
 * Decision rules of the deployment model (HimaTech_MARBERTv2_RiskScore1.ipynb, sections 10, 16 and 17):
 *  - Type: argmax over the 13 Type logits, no threshold.
 *  - Confidence: probability of that Type from a softmax over the 13 Type logits divided by [temperature]
 *    (temperature scaling, fitted on out-of-fold predictions). This is the calibrated p the risk score uses.
 *  - Role: the higher of the two Role sigmoids if it reaches [roleThreshold], otherwise [Role.NONE].
 * Both values come from himatech_inference_config.json / himatech_risk_config.json next to the model.
 */
class MarbertOutputDecoder(
    labels: List<String>,
    private val roleThreshold: Float,
    private val temperature: Double,
) {
    init {
        require(labels == EXPECTED_LABELS) { "Unexpected MARBERT label ordering" }
        require(roleThreshold.isFinite() && roleThreshold > 0f && roleThreshold < 1f) {
            "Role threshold must be finite and between 0 and 1"
        }
        require(temperature.isFinite() && temperature > 0.0) { "Temperature must be finite and positive" }
    }

    /** Require a single FLOAT logits row, [1, 15], as returned by ONNX Runtime. */
    fun logits(output: Any?): FloatArray {
        require(output is Array<*> && output.size == 1) { "Expected logits shape [1, 15]" }
        val row = output[0]
        require(row is FloatArray) { "Expected FLOAT logits" }
        validate(row)
        return row
    }

    /** Independent sigmoid of all 15 logits (raw scores; the Role decision uses indices 13 and 14). */
    fun scores(logits: FloatArray): FloatArray {
        validate(logits)
        return FloatArray(logits.size) { i -> sigmoid(logits[i].toDouble()).toFloat() }
    }

    /** Calibrated distribution over the 13 Types: softmax(logits[0..12] / temperature). Sums to 1. */
    fun typeProbabilities(logits: FloatArray): DoubleArray {
        validate(logits)
        val z = DoubleArray(TYPES) { logits[it] / temperature }
        val max = z.max()
        val e = DoubleArray(TYPES) { exp(z[it] - max) }
        val sum = e.sum()
        return DoubleArray(TYPES) { e[it] / sum }
    }

    fun decode(logits: FloatArray, modelVersion: String): RiskResult {
        val probabilities = typeProbabilities(logits)
        val best = (0 until TYPES).maxBy { logits[it] }
        val scores = scores(logits)
        val roleIndex = if (scores[AGGRESSOR] >= scores[VICTIM]) AGGRESSOR else VICTIM
        val role = when {
            scores[roleIndex] < roleThreshold -> Role.NONE
            roleIndex == AGGRESSOR -> Role.AGGRESSOR
            else -> Role.VICTIM
        }
        return RiskResult(
            type = EXPECTED_LABELS[best],
            role = role,
            confidence = probabilities[best].toFloat(),
            modelVersion = modelVersion,
            track = if (roleIndex == AGGRESSOR) Role.AGGRESSOR else Role.VICTIM,
        )
    }

    private fun validate(logits: FloatArray) {
        require(logits.size == 15) { "Expected 15 logits" }
        require(logits.all { it.isFinite() }) { "Logits must be finite" }
    }

    private fun sigmoid(x: Double) = if (x >= 0.0) 1.0 / (1.0 + exp(-x)) else exp(x).let { it / (1.0 + it) }

    companion object {
        const val TYPES = 13
        private const val AGGRESSOR = 13
        private const val VICTIM = 14

        val EXPECTED_LABELS = listOf(
            "Denigration_Humiliation", "Exclusion", "Harassment", "Impersonation",
            "Insulting_Flaming", "Normal", "Personal disclosure", "Sexualization",
            "Threatening", "Trust_Building", "emotional_dependency", "meeting_escalation",
            "secrecy", "Is_Aggressor", "Is_Victim",
        )
    }
}
