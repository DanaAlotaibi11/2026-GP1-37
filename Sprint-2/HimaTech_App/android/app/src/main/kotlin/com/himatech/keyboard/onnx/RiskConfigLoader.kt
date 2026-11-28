package com.himatech.keyboard.onnx

import android.content.Context
import com.himatech.keyboard.analysis.DrsParams
import com.himatech.keyboard.analysis.Role
import org.json.JSONObject

/** Reads the Dynamic Risk Score settings from himatech_risk_config.json in the assets. */
object RiskConfigLoader {
    /** Null with a reason when the file is missing or still has the old single age multiplier. */
    fun load(context: Context): Pair<DrsParams?, String> {
        val text = try {
            context.assets.open(OnnxClassifier.RISK_CONFIG_ASSET).bufferedReader().use { it.readText() }
        } catch (e: java.io.IOException) {
            return null to "${OnnxClassifier.RISK_CONFIG_ASSET} missing"
        }
        val root = JSONObject(text)
        val drs = root.getJSONObject("drs_parameters")
        if (!drs.has("age_role_multiplier")) {
            return null to "risk config has the old age_multiplier; replace it with the Age-Adaptive Risk Matrix version"
        }
        val weightsJson = root.getJSONObject("type_weights")
        val weights = weightsJson.keys().asSequence().associateWith { weightsJson.getDouble(it) }
        val grooming = root.getJSONArray("grooming_types").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
        val matrix = drs.getJSONObject("age_role_multiplier")
        val multipliers = matrix.keys().asSequence().associateWith { band ->
            val tracks = matrix.getJSONObject(band)
            mapOf(Role.VICTIM to "Victim", Role.AGGRESSOR to "Aggressor").mapValues { (_, name) ->
                val table = tracks.getJSONObject(name)
                table.keys().asSequence().associateWith { table.getDouble(it) }
            }
        }
        val params = DrsParams(
            tau = drs.getDouble("tau"),
            halfLifeDays = drs.getDouble("half_life_days"),
            kappa = drs.getDouble("kappa"),
            gamma = drs.getDouble("gamma"),
            stageWindowDays = drs.getDouble("stage_window_days"),
            criticalWeight = drs.getDouble("critical_weight"),
            criticalP = drs.getDouble("critical_p"),
            criticalHoldDays = drs.getDouble("critical_hold_days"),
            mediumThreshold = drs.getDouble("medium_threshold"),
            highThreshold = drs.getDouble("high_threshold"),
            typeWeights = weights,
            groomingTypes = grooming,
            multipliers = multipliers,
        )
        return params to "bands=${multipliers.keys.sorted()} tau=${params.tau} kappa=${params.kappa}"
    }
}
