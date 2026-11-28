package com.himatech.keyboard.onnx

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import com.himatech.keyboard.analysis.RiskClassifier
import com.himatech.keyboard.analysis.RiskResult
import com.himatech.keyboard.analysis.TextPreprocessor
import org.json.JSONObject
import java.io.File
import java.nio.LongBuffer

/**
 * The HimaTech MARBERTv2 Type classifier, running on the phone with ONNX Runtime.
 *
 * Needs these files in app/src/main/assets/ (quantization/update_model.py writes all of them):
 *   - model.onnx                      inputs input_ids / token_type_ids (+ attention_mask if the export kept it),
 *                                     output logits [1, 15]. Only the inputs the model declares are fed.
 *   - vocab.txt                       MARBERTv2 vocabulary
 *   - config.json                     id2label gives 13 Types followed by 2 Roles
 *   - tokenizer_config.json           its do_lower_case / strip_accents tell the tokenizer what to do
 *   - himatech_inference_config.json  saved with the model: labels, max_length, role_threshold
 *   - himatech_risk_config.json       saved with the model: calibration temperature
 *
 * Matches how the model was trained: light preprocessing, one message only (no context), max 128 tokens,
 * no padding. Decision rules are in [MarbertOutputDecoder].
 */
class OnnxClassifier(
    context: Context,
    private val modelVersion: String = MODEL_VERSION,
    /** Result, the 15 raw sigmoid scores, and the 13 calibrated Type probabilities. */
    private val onScores: (RiskResult, FloatArray, DoubleArray) -> Unit = { _, _, _ -> },
) : RiskClassifier {

    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession
    private val tokenizer: WordPieceTokenizer
    private val labels: List<String>
    private val inputNames: Set<String>
    private val decoder: MarbertOutputDecoder
    private val maxLen: Int

    /** Role threshold and calibration temperature this session decodes with, for the startup log. */
    val roleThreshold: Float
    val temperature: Double

    init {
        val config = JSONObject(context.assets.open(CONFIG_ASSET).bufferedReader().use { it.readText() })
        require(config.getString("problem_type") == "multi_label_classification") { "Expected BCE model configuration" }
        val id2label = config.getJSONObject("id2label")
        labels = List(id2label.length()) { id2label.getString(it.toString()) }
        val inference = readJson(context, INFERENCE_CONFIG_ASSET)
        val risk = readJson(context, RISK_CONFIG_ASSET)
        val typeLabels = inference.getJSONArray("type_labels").let { a -> List(a.length()) { a.getString(it) } }
        val roleUnits = inference.getJSONArray("role_units").let { a -> List(a.length()) { a.getString(it) } }
        require(typeLabels + roleUnits == labels) { "Inference config labels differ from config.json" }
        maxLen = inference.getInt("max_length")
        require(maxLen in 2..512) { "Unexpected max_length $maxLen" }
        roleThreshold = inference.getDouble("role_threshold").toFloat()
        temperature = risk.getJSONObject("calibration").getDouble("temperature")
        decoder = MarbertOutputDecoder(labels, roleThreshold, temperature)

        // Copy out of assets once so ONNX Runtime reads it from a file instead of holding two copies.
        // Re-copy when the APK is newer, so a new model replaces the old one.
        val modelFile = File(context.filesDir, MODEL_ASSET)
        val apkTime = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        if (!modelFile.exists() || modelFile.lastModified() < apkTime) {
            val temporary = File(context.filesDir, "$MODEL_ASSET.partial")
            try {
                context.assets.open(MODEL_ASSET).use { input ->
                    temporary.outputStream().use { output -> input.copyTo(output); output.fd.sync() }
                }
                java.nio.file.Files.move(temporary.toPath(), modelFile.toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } finally { temporary.delete() }
        }
        val tokConfig = JSONObject(context.assets.open(TOKENIZER_CONFIG_ASSET).bufferedReader().use { it.readText() })
        val lowerCase = tokConfig.optBoolean("do_lower_case", false)
        val stripAccents = if (tokConfig.has("strip_accents") && !tokConfig.isNull("strip_accents"))
            tokConfig.getBoolean("strip_accents") else null

        val vocab = context.assets.open(VOCAB_ASSET).bufferedReader().useLines { WordPieceTokenizer.loadVocab(it) }
        tokenizer = WordPieceTokenizer(vocab, lowerCase, stripAccents)
        session = OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(2)
            env.createSession(modelFile.absolutePath, options)
        }
        inputNames = session.inputNames
    }

    /** Token ids for [text] after preprocessing. For checking against Colab, never logged for real messages. */
    fun tokenIds(text: String): LongArray =
        tokenizer.encode(TextPreprocessor.light(text), null, maxLen, pad = false).inputIds

    /** All 15 independent sigmoid scores in label order (raw, not the calibrated Type probability). */
    fun probabilities(text: String): FloatArray = decoder.scores(logits(text))

    private fun logits(text: String): FloatArray {
        val enc = tokenizer.encode(TextPreprocessor.light(text), null, maxLen, pad = false)
        val shape = longArrayOf(1, enc.inputIds.size.toLong())
        val all = mapOf(
            "input_ids" to enc.inputIds,
            "attention_mask" to enc.attentionMask,
            "token_type_ids" to enc.tokenTypeIds,
        )
        val inputs = linkedMapOf<String, OnnxTensor>()
        try {
            for ((name, values) in all.filterKeys { it in inputNames }) {
                inputs[name] = OnnxTensor.createTensor(env, LongBuffer.wrap(values), shape)
            }
            session.run(inputs).use { out ->
                val output = out.get("logits").orElse(null) ?: error("Missing logits output")
                return decoder.logits(output.value)
            }
        } finally {
            inputs.values.forEach { it.close() }
        }
    }

    override fun classify(message: String, context: List<String>): RiskResult {
        // The model was trained on single messages, so context is not used yet.
        val raw = logits(message)
        return decoder.decode(raw, modelVersion).also { onScores(it, decoder.scores(raw), decoder.typeProbabilities(raw)) }
    }

    fun label(index: Int) = labels[index]

    override fun close() = session.close()

    companion object {
        const val MODEL_ASSET = "model.onnx"
        const val VOCAB_ASSET = "vocab.txt"
        const val CONFIG_ASSET = "config.json"
        const val TOKENIZER_CONFIG_ASSET = "tokenizer_config.json"
        const val INFERENCE_CONFIG_ASSET = "himatech_inference_config.json"
        const val RISK_CONFIG_ASSET = "himatech_risk_config.json"

        /** Deployment model: class-weighted, trained on all 13,958 samples (RiskScore1 notebook, section 15). */
        const val MODEL_VERSION = "marbertv2-type13-role2-cw-full"

        /** Fixed sentence for the startup self-check; Colab prints the expected ids and Type for it. */
        const val SELF_CHECK_TEXT = "إذا قلت لأحد عني والله لأوريك"

        fun assetsPresent(context: Context): Boolean {
            val files = context.assets.list("")?.toSet() ?: return false
            return listOf(MODEL_ASSET, VOCAB_ASSET, CONFIG_ASSET, TOKENIZER_CONFIG_ASSET,
                INFERENCE_CONFIG_ASSET, RISK_CONFIG_ASSET).all { it in files }
        }

        private fun readJson(context: Context, asset: String) =
            JSONObject(context.assets.open(asset).bufferedReader().use { it.readText() })
    }
}
