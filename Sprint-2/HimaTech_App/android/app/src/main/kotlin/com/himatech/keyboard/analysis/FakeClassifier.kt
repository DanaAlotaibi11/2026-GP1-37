package com.himatech.keyboard.analysis

/**
 * Placeholder for the walking skeleton: no AI.
 * Everything is Normal, except test tags that push a fake event end to end:
 * "#test_" followed by a Type name, e.g. "#test_threatening", "#test_secrecy".
 * The older tags "#test_bullying" and "#test_grooming" still work.
 */
class FakeClassifier : RiskClassifier {
    override fun classify(message: String, context: List<String>): RiskResult {
        val tag = Regex("#test_([A-Za-z_]+)").find(message)?.groupValues?.get(1)?.lowercase()
        val type = when (tag) {
            null -> "Normal"
            "bullying" -> "Insulting_Flaming"
            "grooming" -> "Trust_Building"
            else -> tag
        }
        return RiskResult(type = type, role = Role.UNCLEAR, confidence = 1f, modelVersion = "fake-v0")
    }
}
