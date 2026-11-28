package com.himatech.keyboard.analysis

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow

/** One counted message for the risk score. No text: only what the model decided and when. */
data class ScoreEvent(
    /** Days since the epoch, fractional (System.currentTimeMillis() / 86_400_000.0). */
    val day: Double,
    val type: String,
    /** VICTIM or AGGRESSOR: the higher of the two Role outputs. */
    val track: Role,
    /** Calibrated Type probability. */
    val p: Double,
)

/** Values from himatech_risk_config.json ("type_weights", "grooming_types", "drs_parameters"). */
data class DrsParams(
    val tau: Double,
    val halfLifeDays: Double,
    val kappa: Double,
    val gamma: Double,
    val stageWindowDays: Double,
    val criticalWeight: Double,
    val criticalP: Double,
    val criticalHoldDays: Double,
    val mediumThreshold: Double,
    val highThreshold: Double,
    val typeWeights: Map<String, Double>,
    val groomingTypes: Set<String>,
    /** Age band ("5-8", "9-11", "12-15") -> track -> Type -> multiplier (Age-Adaptive Risk Matrix). */
    val multipliers: Map<String, Map<Role, Map<String, Double>>>,
) {
    init {
        require(typeWeights.isNotEmpty() && typeWeights.values.all { it.isFinite() && it > 0 }) { "Bad type weights" }
        require(groomingTypes.all { it in typeWeights }) { "Grooming type without a weight" }
        require(kappa > 0 && halfLifeDays > 0 && tau in 0.0..1.0) { "Bad DRS parameters" }
        require(multipliers.isNotEmpty()) { "No age bands" }
        for ((band, tracks) in multipliers) {
            for (track in TRACKS) {
                val table = requireNotNull(tracks[track]) { "Age band $band has no $track multipliers" }
                require(typeWeights.keys.all { table[it]?.let { m -> m.isFinite() && m > 0 } == true }) {
                    "Age band $band $track is missing a Type multiplier"
                }
            }
        }
    }

    companion object {
        val TRACKS = listOf(Role.VICTIM, Role.AGGRESSOR)
    }
}

data class DrsResult(val s: Double, val stages: Int, val g: Double, val drs: Double, val level: String)

/**
 * Dynamic Risk Score, HimaTech_MARBERTv2_RiskScore1.ipynb section 18, with the age-adaptive
 * multiplier of the Age-Adaptive Risk Matrix (8 Nov 2026): A depends on the Type, the age band and the track.
 *
 *   e_i  = W(Type_i) * p_i * A(Type_i, age band, track)
 *   S(t) = sum_i e_i * 2^(-(t - t_i) / h)
 *   G    = 1 + gamma * max(grooming Types in the last 14 days - 1, 0)
 *   DRS  = 100 * (1 - exp(-S * G / kappa))
 * High: DRS >= 60 or a critical event (W >= 0.75 and p >= 0.8) in the last 24 h.
 * Medium: DRS >= 30 or a critical event in the last 7 days.
 */
class DynamicRiskScore(val params: DrsParams) {

    fun hasAgeBand(ageBand: String) = ageBand in params.multipliers

    /** A message enters the score if its Type is harmful (has a weight) and p reaches tau. */
    fun counts(type: String, p: Double) = type in params.typeWeights && p >= params.tau

    fun compute(events: List<ScoreEvent>, day: Double, ageBand: String, track: Role): DrsResult {
        val table = params.multipliers[ageBand]?.get(track)
            ?: throw IllegalArgumentException("No multipliers for age band $ageBand, track $track")
        var accumulated = 0.0
        val stages = HashSet<String>()
        var criticalNow = false
        var criticalHold = false
        for (event in events) {
            if (event.track != track || event.day > day || !counts(event.type, event.p)) continue
            val weight = params.typeWeights.getValue(event.type)
            val elapsed = day - event.day
            accumulated += weight * event.p * table.getValue(event.type) * 2.0.pow(-elapsed / params.halfLifeDays)
            if (event.type in params.groomingTypes && elapsed < params.stageWindowDays) stages += event.type
            if (weight >= params.criticalWeight && event.p >= params.criticalP) {
                criticalNow = criticalNow || elapsed < 1
                criticalHold = criticalHold || elapsed < params.criticalHoldDays
            }
        }
        val g = 1 + params.gamma * max(stages.size - 1, 0)
        val score = 100 * (1 - exp(-accumulated * g / params.kappa))
        val level = when {
            score >= params.highThreshold || criticalNow -> "High"
            score >= params.mediumThreshold || criticalHold -> "Medium"
            else -> "Low"
        }
        return DrsResult(accumulated, stages.size, g, score, level)
    }
}

/**
 * The child's counted messages, kept on the device only, without text.
 *
 * The keyboard re-analyzes a message at every word boundary while it is typed, so each result only replaces
 * a draft event; the draft joins the history once, when the message ends (sent or field left).
 * Thread-safe: results arrive on the analysis worker.
 */
class RiskMemory(
    private val score: DynamicRiskScore,
    val ageBand: String,
    seed: List<ScoreEvent> = emptyList(),
    private val keepDays: Double = 30.0,
) {
    data class Snapshot(
        val victim: DrsResult,
        val aggressor: DrsResult,
        /** The message just analyzed, or null if it does not count (Normal, below tau, or no track). */
        val draft: ScoreEvent?,
        val historySize: Int,
    )

    private val history = ArrayList(seed)
    private var draft: ScoreEvent? = null

    init {
        require(score.hasAgeBand(ageBand)) { "Unknown age band $ageBand" }
    }

    /** Latest analysis of the message being typed. Returns the scores as if it were sent now. */
    @Synchronized
    fun onResult(result: RiskResult, day: Double): Snapshot {
        val track = result.track
        val p = result.confidence.toDouble()
        draft = if (track in DrsParams.TRACKS && score.counts(result.type, p)) ScoreEvent(day, result.type, track!!, p) else null
        return snapshot(day)
    }

    /** The message was sent or the field was left: its last analysis joins the history. */
    @Synchronized
    fun onMessageEnd(day: Double): Boolean {
        val event = draft ?: return false
        draft = null
        history += event
        history.removeAll { day - it.day > keepDays }
        return true
    }

    @Synchronized
    fun snapshot(day: Double): Snapshot {
        val events = draft?.let { history + it } ?: history
        return Snapshot(
            victim = score.compute(events, day, ageBand, Role.VICTIM),
            aggressor = score.compute(events, day, ageBand, Role.AGGRESSOR),
            draft = draft,
            historySize = history.size,
        )
    }

    @Synchronized
    fun historySize() = history.size
}

/**
 * ASSUMED demo history so the score has a past to work with before real messages accumulate.
 * These are invented values, not data from any child. Turned on by DEMO_RISK_HISTORY in HimaKeyboardService.
 * With age band 9-11 they start at Victim DRS ~49.1 (Medium) and Aggressor DRS ~18.7 (Low).
 */
object DemoRiskHistory {
    fun seed(nowDay: Double): List<ScoreEvent> = listOf(
        ScoreEvent(nowDay - 10, "Trust_Building", Role.VICTIM, 0.90),
        ScoreEvent(nowDay - 6, "Trust_Building", Role.VICTIM, 0.88),
        ScoreEvent(nowDay - 3, "secrecy", Role.VICTIM, 0.85),
        ScoreEvent(nowDay - 6, "Insulting_Flaming", Role.AGGRESSOR, 0.95),
        ScoreEvent(nowDay - 2, "Insulting_Flaming", Role.AGGRESSOR, 0.92),
    )
}
