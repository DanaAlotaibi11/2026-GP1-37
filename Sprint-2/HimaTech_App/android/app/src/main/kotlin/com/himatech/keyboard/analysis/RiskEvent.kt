package com.himatech.keyboard.analysis

import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * What leaves the phone. It has no text, no app name and no exact time on purpose.
 */
data class RiskEvent(
    val childId: String,
    /** Rounded down to the hour, e.g. 2026-10-12T21:00 */
    val timeBucket: String,
    /** cyberbullying | grooming */
    val category: String,
    /** The model's Type, e.g. Threatening, secrecy */
    val type: String,
    val role: String,
    /** Provisional 1 low, 2 medium, 3 critical (see TypeInfo.severity) */
    val severity: Int,
    /** Research weight of the Type in %, from HimaTech_Risk_Score_v3.xlsx (see TypeInfo) */
    val typeWeight: Double,
    /** Calibrated probability of the Type (temperature-scaled softmax over the 13 Types) */
    val confidence: Float,
    val ageBand: String,
    val modelVersion: String,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "child_id" to childId,
        "time_bucket" to timeBucket,
        "category" to category,
        "type" to type,
        "role" to role,
        "severity" to severity,
        "type_weight" to typeWeight,
        "confidence" to confidence,
        "age_band" to ageBand,
        "model_version" to modelVersion,
    )

    companion object {
        fun from(result: RiskResult, profile: ChildProfile, now: Instant): RiskEvent {
            val info = result.info
            return RiskEvent(
                childId = profile.childId,
                timeBucket = now.truncatedTo(ChronoUnit.HOURS).toString().removeSuffix(":00Z"),
                category = info.category,
                type = result.type,
                role = result.role.wire,
                severity = info.severity,
                typeWeight = info.weightPercent,
                confidence = result.confidence,
                ageBand = profile.ageBand,
                modelVersion = result.modelVersion,
            )
        }
    }
}

/** Set when the parent pairs the child's phone (track D). Placeholder until pairing exists. */
data class ChildProfile(val childId: String, val ageBand: String)

/** Where events go. Track D replaces the log sink with a Firestore one. */
fun interface EventSink {
    fun send(event: RiskEvent)
}
