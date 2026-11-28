package com.himatech.keyboard.analysis

import java.text.Normalizer

/**
 * Same "light preprocessing" the model was trained with: light_preprocess in
 * HimaTech_MARBERTv2_RiskScore1.ipynb, section 4. Keep the two in sync: if the notebook changes, change this too.
 *
 * Links become the plain token URL and mentions become USER. Unlike the earlier notebook, the placeholders
 * are not wrapped in <...>, so the HTML-tag step no longer deletes them. <url> / <user> already in the text
 * map to the same tokens.
 */
object TextPreprocessor {
    // Unicode White_Space plus Python's four extra whitespace controls, without (?U).
    private const val WHITESPACE = "\\u0009-\\u000D\\u001C-\\u0020\\u0085\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000"
    private val URL = Regex("https?://[^$WHITESPACE]+|www\\.[^$WHITESPACE]+|<url>", RegexOption.IGNORE_CASE)
    // Python's str \w is exactly letters (L*), numbers (N*) and "_". Spelled out so the JVM and
    // Android's ICU engine agree; a bare \w is ASCII-only on the JVM. Combining marks end a mention, as in Python.
    private val MENTION = Regex("@[\\p{L}\\p{N}_]+|<user>", RegexOption.IGNORE_CASE)
    private val HTML_TAG = Regex("<[^>]+>")
    private val LINE_BREAKS = Regex("[\\n\\r\\t]+")
    private val SPACES = Regex("[$WHITESPACE]+")

    fun light(text: String): String {
        var t = Normalizer.normalize(text, Normalizer.Form.NFC)
        t = URL.replace(t, " URL ")
        t = MENTION.replace(t, " USER ")
        t = HTML_TAG.replace(t, " ")
        t = LINE_BREAKS.replace(t, " ")
        t = SPACES.replace(t, " ")
        return t.trim()
    }
}
