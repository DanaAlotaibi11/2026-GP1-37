package com.himatech.keyboard.analysis

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Golden outputs from light_preprocess in HimaTech_MARBERTv2_RiskScore1.ipynb (Python 3.13 re).
 * Runs on the JVM regex engine; androidTest/TextPreprocessorTest covers Android's engine.
 */
class TextPreprocessorParityTest {
    private val cases = listOf(
        "  \u0645\u0631\u062d\u0628\u0627\u064b \u0628\u0627\u0644\u0639\u0627\u0644\u0645  " to "\u0645\u0631\u062d\u0628\u0627\u064b \u0628\u0627\u0644\u0639\u0627\u0644\u0645",
        "\u0627\u0654\u0647\u0644\u0627\u064b" to "\u0623\u0647\u0644\u0627\u064b",
        "\u0642\u0628\u0644 HTTPS://example.com/path www.example.com @\u0645\u0633\u062a\u062e\u062f\u0645 \u0628\u0639\u062f" to "\u0642\u0628\u0644 URL URL USER \u0628\u0639\u062f",
        "\u0642\u0628\u0644 <b>\u0646\u0635</b> <URL> <USER> \u0628\u0639\u062f" to "\u0642\u0628\u0644 \u0646\u0635 URL USER \u0628\u0639\u062f",
        "<Url> \u0648 <uSeR>" to "URL \u0648 USER",
        "@user_1 \u0647\u0644\u0627" to "USER \u0647\u0644\u0627",
        "@\u0645\u062d\u0645\u0651\u062f \u0643\u064a\u0641\u0643" to "USER \u0651\u062f \u0643\u064a\u0641\u0643",
        "@\u0661\u0662\u0663 \u0631\u0642\u0645" to "USER \u0631\u0642\u0645",
        "email a@b.com" to "email a USER .com",
        "@ \u0648\u062d\u062f\u0647" to "@ \u0648\u062d\u062f\u0647",
        "@@x" to "@ USER",
        "@\ud83d\ude00 x" to "@\ud83d\ude00 x",
        "\u0634\u0648\u0641 http://t.co/abc@me \u0647\u0646\u0627" to "\u0634\u0648\u0641 URL \u0647\u0646\u0627",
        "\u0642\u0628\u0644\n\r\t\u0628\u0639\u062f" to "\u0642\u0628\u0644 \u0628\u0639\u062f",
        "" to "",
        " \u00a0\u2028\t" to "",
        "\u0642\u0628\u0644\u200b\u0628\u0639\u062f\u200d\ud83d\ude42" to "\u0642\u0628\u0644\u200b\u0628\u0639\u062f\u200d\ud83d\ude42",
        "<p>hi</p>@x<y>" to "hi USER",
        "\u0627\u062a\u0635\u0644 www.site.com/@a ok" to "\u0627\u062a\u0635\u0644 URL ok",
        "@Ahmad,@Sara!" to "USER , USER !",
        "\u0642\u0628\u0644\u001c\u0628\u0639\u062f" to "\u0642\u0628\u0644 \u0628\u0639\u062f",
        "@abc\u0301def" to "USER",
    )

    @Test fun matchesNotebook() {
        for ((input, expected) in cases) assertEquals("input <$input>", expected, TextPreprocessor.light(input))
    }
}
