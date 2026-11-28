package com.himatech.keyboard.onnx

import com.himatech.keyboard.analysis.Role
import org.junit.Assert.*
import org.junit.Test

class MarbertOutputDecoderTest {
    /** Deployment values from himatech_inference_config.json / himatech_risk_config.json. */
    private val decoder = MarbertOutputDecoder(MarbertOutputDecoder.EXPECTED_LABELS, 0.4f, 0.9660898364760444)
    private fun row() = FloatArray(15) { -10f }
    private fun rejects(block: () -> Unit) {
        assertThrows(IllegalArgumentException::class.java) { block() }
    }

    @Test fun rolesNeverCompeteWithTypes() {
        val logits = row().apply { this[8] = 2f }
        val before = decoder.decode(logits, "test")
        logits[13] = 100f
        val after = decoder.decode(logits, "test")
        assertEquals("Threatening", after.type)
        assertEquals(before.confidence, after.confidence, 0f)
        assertEquals(Role.AGGRESSOR, after.role)
        assertEquals("test", after.modelVersion)
        logits[14] = 200f
        assertEquals("Threatening", decoder.decode(logits, "test").type)
    }

    @Test fun everyTypeIncludingNormalCanBeSelected() {
        for (i in 0 until 13) {
            val logits = row().apply { this[i] = 2f; this[13] = 100f }
            assertEquals(MarbertOutputDecoder.EXPECTED_LABELS[i], decoder.decode(logits, "test").type)
        }
    }

    @Test fun roleIsHigherRoleIfItReachesThreshold() {
        val logits = row()
        assertEquals(Role.NONE, decoder.decode(logits, "test").role)
        logits[13] = 1f
        assertEquals(Role.AGGRESSOR, decoder.decode(logits, "test").role)
        logits[14] = 2f                       // both above 0.4: the higher one wins, never UNCLEAR
        assertEquals(Role.VICTIM, decoder.decode(logits, "test").role)
        logits[13] = 2f                       // tie goes to Aggressor, as numpy argmax does
        assertEquals(Role.AGGRESSOR, decoder.decode(logits, "test").role)
        logits[13] = -1f; logits[14] = -0.5f  // sigmoid 0.27 / 0.38: below 0.4
        assertEquals(Role.NONE, decoder.decode(logits, "test").role)
    }

    @Test fun roleThresholdIsInclusive() {
        val half = MarbertOutputDecoder(MarbertOutputDecoder.EXPECTED_LABELS, 0.5f, 1.0)
        val logits = row().apply { this[14] = 0f } // sigmoid exactly 0.5
        assertEquals(Role.VICTIM, half.decode(logits, "test").role)
        val higher = MarbertOutputDecoder(MarbertOutputDecoder.EXPECTED_LABELS, 0.75f, 1.0)
        assertEquals(Role.NONE, higher.decode(logits, "test").role)
    }

    @Test fun confidenceIsTemperatureScaledSoftmaxOverTypes() {
        val typeLogits = floatArrayOf(0.5f, -1.2f, 3.1f, -4f, 0f, 2.9f, -2.5f, 1f, -0.3f, 0.7f, -6f, 2f, -1f)
        val logits = typeLogits + floatArrayOf(5f, -5f)
        val result = decoder.decode(logits, "test")
        assertEquals("Harassment", result.type)
        // Python: softmax_with_temperature(z, 0.9660898364760444)[2] from the notebook
        assertEquals(0.400318533, result.confidence.toDouble(), 1e-6)
        val p = decoder.typeProbabilities(logits)
        assertEquals(13, p.size)
        assertEquals(1.0, p.sum(), 1e-9)
        assertEquals(p.indices.maxBy { p[it] }, 2)
        // Role logits do not enter the Type distribution
        logits[13] = -5f; logits[14] = 50f
        assertArrayEquals(p, decoder.typeProbabilities(logits), 0.0)
    }

    @Test fun temperatureOneIsPlainSoftmaxAndArgmaxNeverChanges() {
        val logits = row().apply { this[0] = 1f; this[1] = 2f }
        val plain = MarbertOutputDecoder(MarbertOutputDecoder.EXPECTED_LABELS, 0.4f, 1.0).typeProbabilities(logits)
        val expected = Math.exp(2.0) / (Math.exp(1.0) + Math.exp(2.0) + 11 * Math.exp(-10.0))
        assertEquals(expected, plain[1], 1e-12)
        for (t in listOf(0.2, 0.9660898364760444, 5.0)) {
            val d = MarbertOutputDecoder(MarbertOutputDecoder.EXPECTED_LABELS, 0.4f, t)
            assertEquals("Exclusion", d.decode(logits, "test").type)
        }
    }

    @Test fun extremeLogitsStayFinite() {
        val logits = row().apply { this[0] = -Float.MAX_VALUE; this[1] = 0f; this[2] = Float.MAX_VALUE }
        val p = decoder.typeProbabilities(logits)
        assertTrue(p.all { it.isFinite() && it in 0.0..1.0 })
        assertEquals(1.0, p[2], 0.0)
        assertEquals("Harassment", decoder.decode(logits, "test").type)
    }

    @Test fun sigmoidIsStableAndIndependent() {
        val logits = row().apply { this[0] = -Float.MAX_VALUE; this[1] = 0f; this[2] = Float.MAX_VALUE }
        val scores = decoder.scores(logits)
        assertEquals(0f, scores[0], 0f)
        assertEquals(0.5f, scores[1], 0f)
        assertEquals(1f, scores[2], 0f)
        assertTrue(scores.all { it.isFinite() && it in 0f..1f })
        logits[3] = -2f
        logits[4] = 2f
        val regular = decoder.scores(logits)
        assertEquals(0.11920292f, regular[3], 0.000001f)
        assertEquals(0.88079708f, regular[4], 0.000001f)
    }

    @Test fun saturationDoesNotChooseLowerTypeLogit() {
        val logits = row().apply { this[0] = 100f; this[8] = 200f }
        assertEquals("Threatening", decoder.decode(logits, "test").type)
    }

    @Test fun invalidDimensionsAndDtypesAreRejected() {
        for (size in listOf(0, 13, 14, 16)) {
            rejects { decoder.scores(FloatArray(size)) }
            rejects { decoder.typeProbabilities(FloatArray(size)) }
            rejects { decoder.logits(arrayOf(FloatArray(size))) }
        }
        rejects { decoder.logits(null) }
        rejects { decoder.logits(row()) }
        rejects { decoder.logits(emptyArray<FloatArray>()) }
        rejects { decoder.logits(arrayOf(row(), row())) }
        rejects { decoder.logits(arrayOf(DoubleArray(15))) }
        assertArrayEquals(row(), decoder.logits(arrayOf(row())), 0f)
    }

    @Test fun nonFiniteLogitsAreRejected() {
        for (bad in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            for (index in listOf(0, 13, 14)) {
                val logits = row().apply { this[index] = bad }
                rejects { decoder.scores(logits) }
                rejects { decoder.typeProbabilities(logits) }
                rejects { decoder.decode(logits, "test") }
                rejects { decoder.logits(arrayOf(logits)) }
            }
        }
    }

    @Test fun invalidLabelMappingsAreRejected() {
        val labels = MarbertOutputDecoder.EXPECTED_LABELS
        rejects { MarbertOutputDecoder(labels.dropLast(1), 0.4f, 1.0) }
        rejects { MarbertOutputDecoder(labels + "extra", 0.4f, 1.0) }
        rejects { MarbertOutputDecoder(labels.toMutableList().apply { this[0] = labels[13]; this[13] = labels[0] }, 0.4f, 1.0) }
        rejects { MarbertOutputDecoder(labels.toMutableList().apply { this[14] = labels[13] }, 0.4f, 1.0) }
    }

    @Test fun invalidThresholdsAndTemperaturesAreRejected() {
        for (threshold in listOf(Float.NaN, Float.POSITIVE_INFINITY, -0.1f, 0f, 1f, 1.1f)) {
            rejects { MarbertOutputDecoder(MarbertOutputDecoder.EXPECTED_LABELS, threshold, 1.0) }
        }
        for (t in listOf(Double.NaN, Double.POSITIVE_INFINITY, 0.0, -1.0)) {
            rejects { MarbertOutputDecoder(MarbertOutputDecoder.EXPECTED_LABELS, 0.4f, t) }
        }
    }
}
