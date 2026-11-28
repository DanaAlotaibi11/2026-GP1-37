package com.himatech.keyboard.analysis

/**
 * Category and research weight for each Type the model predicts.
 * Category comes from the Master dataset (Type -> Category is one-to-one there).
 * Weight % comes from HimaTech_Risk_Score_v3.xlsx (sheet "Type Weights"), the same TYPE_WEIGHTS as
 * HimaTech_MARBERTv2_RiskScore1.ipynb section 18 (weighted severity sum / 33, meeting_escalation floored at 0.75).
 */
data class TypeInfo(val category: String, val weightPercent: Double) {

    /**
     * Provisional 1-3 level from the Type weight only, until the age-adjusted risk score exists.
     * Cut points (below 40 low, 40 to below 60 medium, 60+ critical) are a placeholder for the team to replace.
     */
    val severity: Int
        get() = when {
            category == NORMAL -> 0
            weightPercent >= 60 -> 3
            weightPercent >= 40 -> 2
            else -> 1
        }

    companion object {
        const val NORMAL = "normal"
        const val CYBERBULLYING = "cyberbullying"
        const val GROOMING = "grooming"
        const val UNKNOWN = "unknown"

        /** Keys are normalized: lowercase, spaces as underscores ("Personal disclosure" -> "personal_disclosure"). */
        private val TABLE = mapOf(
            "normal" to TypeInfo(NORMAL, 0.0),
            // Cyberbullying
            "insulting_flaming" to TypeInfo(CYBERBULLYING, 8 / 33.0 * 100),
            "harassment" to TypeInfo(CYBERBULLYING, 18 / 33.0 * 100),
            "threatening" to TypeInfo(CYBERBULLYING, 16 / 33.0 * 100),
            "denigration_humiliation" to TypeInfo(CYBERBULLYING, 15 / 33.0 * 100),
            "impersonation" to TypeInfo(CYBERBULLYING, 11 / 33.0 * 100),
            "exclusion" to TypeInfo(CYBERBULLYING, 10 / 33.0 * 100),
            // Grooming
            "trust_building" to TypeInfo(GROOMING, 8 / 33.0 * 100),
            "secrecy" to TypeInfo(GROOMING, 16 / 33.0 * 100),
            "emotional_dependency" to TypeInfo(GROOMING, 16 / 33.0 * 100),
            "personal_disclosure" to TypeInfo(GROOMING, 11 / 33.0 * 100),
            "sexualization" to TypeInfo(GROOMING, 25 / 33.0 * 100),
            "meeting_escalation" to TypeInfo(GROOMING, 75.0), // critical floor
        )

        fun normalize(type: String) = type.trim().lowercase().replace(' ', '_')

        /** Unknown labels are treated as risky with weight 0, so a renamed label is noticed rather than silently dropped. */
        fun of(type: String): TypeInfo = TABLE[normalize(type)] ?: TypeInfo(UNKNOWN, 0.0)
    }
}
