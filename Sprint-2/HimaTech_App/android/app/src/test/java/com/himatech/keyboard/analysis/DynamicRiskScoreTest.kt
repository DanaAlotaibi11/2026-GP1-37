package com.himatech.keyboard.analysis

import org.junit.Assert.*
import org.junit.Test

/** Expected values from the Python reference of the notebook formula with the Age-Adaptive Risk Matrix. */
class DynamicRiskScoreTest {
    companion object {
        /** Quick-reference grid: S1 Victim, S1 Aggressor, S2 Victim, S2 Aggressor, S3 Victim, S3 Aggressor. */
        val GRID = mapOf(
        "Denigration_Humiliation" to doubleArrayOf(1.3, 0.8, 1.5, 1.2, 1.7, 1.4),
        "Exclusion" to doubleArrayOf(1.2, 0.8, 1.5, 1.2, 1.5, 1.1),
        "Harassment" to doubleArrayOf(1.3, 0.9, 1.5, 1.3, 1.6, 1.5),
        "Impersonation" to doubleArrayOf(1.4, 0.8, 1.4, 1.3, 1.5, 1.5),
        "Insulting_Flaming" to doubleArrayOf(1.1, 0.8, 1.2, 1.0, 1.1, 1.1),
        "Personal disclosure" to doubleArrayOf(1.6, 0.9, 1.6, 1.2, 1.7, 1.4),
        "Sexualization" to doubleArrayOf(2.0, 1.8, 1.9, 1.5, 1.8, 1.5),
        "Threatening" to doubleArrayOf(1.4, 0.8, 1.5, 1.2, 1.6, 1.6),
        "Trust_Building" to doubleArrayOf(1.7, 0.8, 1.7, 1.1, 1.8, 1.3),
        "emotional_dependency" to doubleArrayOf(1.5, 0.8, 1.7, 1.1, 1.9, 1.4),
        "meeting_escalation" to doubleArrayOf(1.5, 0.9, 1.7, 1.2, 1.9, 1.5),
        "secrecy" to doubleArrayOf(2.0, 0.9, 1.9, 1.2, 1.8, 1.3),
        )
        val WEIGHTS = mapOf(
        "Trust_Building" to 8 / 33.0,
        "secrecy" to 16 / 33.0,
        "emotional_dependency" to 16 / 33.0,
        "Personal disclosure" to 11 / 33.0,
        "Sexualization" to 25 / 33.0,
        "meeting_escalation" to 0.75,
        "Insulting_Flaming" to 8 / 33.0,
        "Harassment" to 18 / 33.0,
        "Threatening" to 16 / 33.0,
        "Denigration_Humiliation" to 15 / 33.0,
        "Impersonation" to 11 / 33.0,
        "Exclusion" to 10 / 33.0,
        )
        val GROOMING = setOf("Trust_Building", "secrecy", "emotional_dependency", "Personal disclosure",
            "Sexualization", "meeting_escalation")

        fun matrix(): Map<String, Map<Role, Map<String, Double>>> =
            listOf("5-8", "9-11", "12-15").withIndex().associate { (s, band) ->
                band to mapOf(
                    Role.VICTIM to GRID.mapValues { it.value[2 * s] },
                    Role.AGGRESSOR to GRID.mapValues { it.value[2 * s + 1] },
                )
            }

        fun params(multipliers: Map<String, Map<Role, Map<String, Double>>> = matrix(), tau: Double = 0.1) = DrsParams(
            tau = tau, halfLifeDays = 7.0, kappa = 1.5, gamma = 0.1, stageWindowDays = 14.0,
            criticalWeight = 0.75, criticalP = 0.8, criticalHoldDays = 7.0,
            mediumThreshold = 30.0, highThreshold = 60.0,
            typeWeights = WEIGHTS, groomingTypes = GROOMING, multipliers = multipliers,
        )
    }

    data class Case(val band: String, val name: String, val events: List<ScoreEvent>, val day: Double,
                    val track: Role, val drs: Double, val level: String)

    private val score = DynamicRiskScore(params())
    private val grooming = listOf(ScoreEvent(0.0, "Trust_Building", Role.VICTIM, 0.8), ScoreEvent(2.0, "Trust_Building", Role.VICTIM, 0.75), ScoreEvent(4.0, "secrecy", Role.VICTIM, 0.8), ScoreEvent(6.0, "emotional_dependency", Role.VICTIM, 0.8), ScoreEvent(8.0, "Personal disclosure", Role.VICTIM, 0.85), ScoreEvent(10.0, "meeting_escalation", Role.VICTIM, 0.9))
    private val meeting = listOf(ScoreEvent(0.0, "meeting_escalation", Role.VICTIM, 0.9))

    @Test fun matchesPythonReferenceForEveryAgeBand() {
        val cases = listOf(
        Case("5-8", "Grooming progression", listOf(ScoreEvent(0.0, "Trust_Building", Role.VICTIM, 0.8), ScoreEvent(2.0, "Trust_Building", Role.VICTIM, 0.75), ScoreEvent(4.0, "secrecy", Role.VICTIM, 0.8), ScoreEvent(6.0, "emotional_dependency", Role.VICTIM, 0.8), ScoreEvent(8.0, "Personal disclosure", Role.VICTIM, 0.85), ScoreEvent(10.0, "meeting_escalation", Role.VICTIM, 0.9)), 10.0, Role.VICTIM, 89.996031, "High"),
        Case("5-8", "Grooming progression", listOf(ScoreEvent(0.0, "Trust_Building", Role.VICTIM, 0.8), ScoreEvent(2.0, "Trust_Building", Role.VICTIM, 0.75), ScoreEvent(4.0, "secrecy", Role.VICTIM, 0.8), ScoreEvent(6.0, "emotional_dependency", Role.VICTIM, 0.8), ScoreEvent(8.0, "Personal disclosure", Role.VICTIM, 0.85), ScoreEvent(10.0, "meeting_escalation", Role.VICTIM, 0.9)), 6.0, Role.VICTIM, 72.378282, "High"),
        Case("5-8", "Daily harassment", listOf(ScoreEvent(0.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(1.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(2.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(3.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(4.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(5.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(6.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(7.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(8.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(9.0, "Harassment", Role.VICTIM, 0.8)), 3.0, Role.VICTIM, 73.070126, "High"),
        Case("5-8", "Single meeting request", listOf(ScoreEvent(0.0, "meeting_escalation", Role.VICTIM, 0.9)), 0.0, Role.VICTIM, 49.084358, "High"),
        Case("5-8", "Single meeting request", listOf(ScoreEvent(0.0, "meeting_escalation", Role.VICTIM, 0.9)), 3.0, Role.VICTIM, 39.439243, "Medium"),
        Case("5-8", "Daily harassment (child as aggressor)", listOf(ScoreEvent(0.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(1.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(2.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(3.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(4.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(5.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(6.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(7.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(8.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(9.0, "Harassment", Role.AGGRESSOR, 0.8)), 3.0, Role.AGGRESSOR, 59.677557, "Medium"),
        Case("9-11", "Grooming progression", listOf(ScoreEvent(0.0, "Trust_Building", Role.VICTIM, 0.8), ScoreEvent(2.0, "Trust_Building", Role.VICTIM, 0.75), ScoreEvent(4.0, "secrecy", Role.VICTIM, 0.8), ScoreEvent(6.0, "emotional_dependency", Role.VICTIM, 0.8), ScoreEvent(8.0, "Personal disclosure", Role.VICTIM, 0.85), ScoreEvent(10.0, "meeting_escalation", Role.VICTIM, 0.9)), 10.0, Role.VICTIM, 91.430214, "High"),
        Case("9-11", "Grooming progression", listOf(ScoreEvent(0.0, "Trust_Building", Role.VICTIM, 0.8), ScoreEvent(2.0, "Trust_Building", Role.VICTIM, 0.75), ScoreEvent(4.0, "secrecy", Role.VICTIM, 0.8), ScoreEvent(6.0, "emotional_dependency", Role.VICTIM, 0.8), ScoreEvent(8.0, "Personal disclosure", Role.VICTIM, 0.85), ScoreEvent(10.0, "meeting_escalation", Role.VICTIM, 0.9)), 6.0, Role.VICTIM, 73.371102, "High"),
        Case("9-11", "Daily harassment", listOf(ScoreEvent(0.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(1.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(2.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(3.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(4.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(5.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(6.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(7.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(8.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(9.0, "Harassment", Role.VICTIM, 0.8)), 3.0, Role.VICTIM, 77.992128, "High"),
        Case("9-11", "Single meeting request", listOf(ScoreEvent(0.0, "meeting_escalation", Role.VICTIM, 0.9)), 0.0, Role.VICTIM, 53.466607, "High"),
        Case("9-11", "Single meeting request", listOf(ScoreEvent(0.0, "meeting_escalation", Role.VICTIM, 0.9)), 3.0, Role.VICTIM, 43.356493, "Medium"),
        Case("9-11", "Daily harassment (child as aggressor)", listOf(ScoreEvent(0.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(1.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(2.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(3.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(4.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(5.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(6.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(7.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(8.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(9.0, "Harassment", Role.AGGRESSOR, 0.8)), 3.0, Role.AGGRESSOR, 73.070126, "High"),
        Case("12-15", "Grooming progression", listOf(ScoreEvent(0.0, "Trust_Building", Role.VICTIM, 0.8), ScoreEvent(2.0, "Trust_Building", Role.VICTIM, 0.75), ScoreEvent(4.0, "secrecy", Role.VICTIM, 0.8), ScoreEvent(6.0, "emotional_dependency", Role.VICTIM, 0.8), ScoreEvent(8.0, "Personal disclosure", Role.VICTIM, 0.85), ScoreEvent(10.0, "meeting_escalation", Role.VICTIM, 0.9)), 10.0, Role.VICTIM, 92.919101, "High"),
        Case("12-15", "Grooming progression", listOf(ScoreEvent(0.0, "Trust_Building", Role.VICTIM, 0.8), ScoreEvent(2.0, "Trust_Building", Role.VICTIM, 0.75), ScoreEvent(4.0, "secrecy", Role.VICTIM, 0.8), ScoreEvent(6.0, "emotional_dependency", Role.VICTIM, 0.8), ScoreEvent(8.0, "Personal disclosure", Role.VICTIM, 0.85), ScoreEvent(10.0, "meeting_escalation", Role.VICTIM, 0.9)), 6.0, Role.VICTIM, 74.795105, "High"),
        Case("12-15", "Daily harassment", listOf(ScoreEvent(0.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(1.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(2.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(3.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(4.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(5.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(6.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(7.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(8.0, "Harassment", Role.VICTIM, 0.8), ScoreEvent(9.0, "Harassment", Role.VICTIM, 0.8)), 3.0, Role.VICTIM, 80.104726, "High"),
        Case("12-15", "Single meeting request", listOf(ScoreEvent(0.0, "meeting_escalation", Role.VICTIM, 0.9)), 0.0, Role.VICTIM, 57.471681, "High"),
        Case("12-15", "Single meeting request", listOf(ScoreEvent(0.0, "meeting_escalation", Role.VICTIM, 0.9)), 3.0, Role.VICTIM, 47.020363, "Medium"),
        Case("12-15", "Daily harassment (child as aggressor)", listOf(ScoreEvent(0.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(1.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(2.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(3.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(4.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(5.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(6.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(7.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(8.0, "Harassment", Role.AGGRESSOR, 0.8), ScoreEvent(9.0, "Harassment", Role.AGGRESSOR, 0.8)), 3.0, Role.AGGRESSOR, 77.992128, "High"),
        )
        for (c in cases) {
            val r = score.compute(c.events, c.day, c.band, c.track)
            assertEquals("${c.band} ${c.name} day ${c.day}", c.drs, r.drs, 1e-6)
            assertEquals("${c.band} ${c.name} day ${c.day}", c.level, r.level)
        }
    }

    @Test fun multiplierOneEverywhereGivesTheWorkbookV3Values() {
        val flat = mapOf("x" to mapOf(Role.VICTIM to WEIGHTS.mapValues { 1.0 }, Role.AGGRESSOR to WEIGHTS.mapValues { 1.0 }))
        val s = DynamicRiskScore(params(flat))
        val harassment = (0 until 10).map { ScoreEvent(it.toDouble(), "Harassment", Role.VICTIM, 0.8) }
        assertEquals(76.2, s.compute(grooming, 10.0, "x", Role.VICTIM).drs, 0.05)
        assertEquals(52.7, s.compute(grooming, 6.0, "x", Role.VICTIM).drs, 0.05)
        assertEquals(63.5, s.compute(harassment, 3.0, "x", Role.VICTIM).drs, 0.05)
        assertEquals(36.2, s.compute(meeting, 0.0, "x", Role.VICTIM).drs, 0.05)
        assertEquals("High", s.compute(meeting, 0.0, "x", Role.VICTIM).level)    // critical event in 24 h
        assertEquals(28.4, s.compute(meeting, 3.0, "x", Role.VICTIM).drs, 0.05)
        assertEquals("Medium", s.compute(meeting, 3.0, "x", Role.VICTIM).level)  // critical event in 7 days
    }

    @Test fun tracksAreSeparateAndUseTheirOwnMultiplier() {
        val e = listOf(ScoreEvent(0.0, "Threatening", Role.AGGRESSOR, 0.9))
        assertEquals(0.0, score.compute(e, 0.0, "9-11", Role.VICTIM).drs, 0.0)
        val expectedS = 16 / 33.0 * 0.9 * 1.2  // S2 Aggressor Threatening = 1.2
        assertEquals(expectedS, score.compute(e, 0.0, "9-11", Role.AGGRESSOR).s, 1e-12)
        assertEquals(16 / 33.0 * 0.9 * 0.8, score.compute(e, 0.0, "5-8", Role.AGGRESSOR).s, 1e-12)
    }

    @Test fun normalFutureAndBelowTauAreIgnored() {
        val s = DynamicRiskScore(params(tau = 0.5))
        val events = listOf(
            ScoreEvent(0.0, "Normal", Role.VICTIM, 0.99),
            ScoreEvent(5.0, "Harassment", Role.VICTIM, 0.9),   // after the evaluation day
            ScoreEvent(0.0, "Harassment", Role.VICTIM, 0.4),   // below tau
        )
        assertEquals(0.0, s.compute(events, 1.0, "9-11", Role.VICTIM).s, 0.0)
        assertFalse(s.counts("Normal", 0.99))
        assertTrue(s.counts("Harassment", 0.5))
    }

    @Test fun incompleteMatrixIsRejected() {
        val m = matrix().toMutableMap()
        m["9-11"] = mapOf(Role.VICTIM to GRID.mapValues { 1.0 })
        assertThrows(IllegalArgumentException::class.java) { params(m) }
        assertThrows(IllegalArgumentException::class.java) { score.compute(emptyList(), 0.0, "10-12", Role.VICTIM) }
    }

    @Test fun demoHistoryStartsMediumAndLow() {
        val memory = RiskMemory(score, "9-11", DemoRiskHistory.seed(1000.0))
        val s = memory.snapshot(1000.0)
        assertEquals(49.059528, s.victim.drs, 1e-6)
        assertEquals("Medium", s.victim.level)
        assertEquals(18.676201, s.aggressor.drs, 1e-6)
        assertEquals("Low", s.aggressor.level)
        assertEquals(5, s.historySize)
    }

    @Test fun aMessageCountsOnceNoMatterHowOftenItIsReanalyzed() {
        val memory = RiskMemory(score, "9-11")
        val r = { p: Float -> RiskResult("Threatening", Role.AGGRESSOR, p, "m", track = Role.AGGRESSOR) }
        memory.onResult(r(0.6f), 0.0)          // first word boundary
        val last = memory.onResult(r(0.9485f), 0.0) // later boundary of the same message
        assertEquals(16 / 33.0 * 0.9485 * 1.2, last.aggressor.s, 1e-6)
        assertEquals(0, last.historySize)      // still a draft
        assertTrue(memory.onMessageEnd(0.0))
        assertFalse(memory.onMessageEnd(0.0))  // nothing left to add
        assertEquals(1, memory.historySize())
        assertEquals(16 / 33.0 * 0.9485 * 1.2, memory.snapshot(0.0).aggressor.s, 1e-6)
    }

    @Test fun normalOrTracklessResultsReplaceTheDraftWithNothing() {
        val memory = RiskMemory(score, "9-11")
        memory.onResult(RiskResult("Threatening", Role.AGGRESSOR, 0.9f, "m", track = Role.AGGRESSOR), 0.0)
        val s = memory.onResult(RiskResult("Normal", Role.NONE, 0.99f, "m", track = Role.VICTIM), 0.0)  // child edited it
        assertNull(s.draft)
        assertFalse(memory.onMessageEnd(0.0))
        memory.onResult(RiskResult("Threatening", Role.UNCLEAR, 1f, "fake-v0"), 0.0)                      // no track
        assertFalse(memory.onMessageEnd(0.0))
    }

    @Test fun oldEventsArePrunedWhenAMessageEnds() {
        val memory = RiskMemory(score, "9-11", listOf(ScoreEvent(0.0, "Harassment", Role.VICTIM, 0.9)), keepDays = 30.0)
        memory.onResult(RiskResult("Harassment", Role.VICTIM, 0.9f, "m", track = Role.VICTIM), 31.0)
        memory.onMessageEnd(31.0)
        assertEquals(1, memory.historySize())
    }
}
