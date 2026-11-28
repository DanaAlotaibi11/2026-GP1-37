package com.himatech.keyboard.onnx

import com.himatech.keyboard.analysis.TextPreprocessor
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Test

/** Golden arrays from Transformers 5.18.0 AutoTokenizer with the bundled MARBERT vocabulary. */
class TokenizerParityRegressionTest {
    private val tok: WordPieceTokenizer by lazy {
        val file = listOf(File("src/main/assets/vocab.txt"), File("app/src/main/assets/vocab.txt"))
            .first { it.isFile }
        val vocab = file.bufferedReader(Charsets.UTF_8).useLines { WordPieceTokenizer.loadVocab(it) }
        WordPieceTokenizer(vocab, lowerCase = true)
    }

    private fun check(first: String, second: String?, light: Boolean, maxLen: Int, pad: Boolean,
                      ids: LongArray, mask: LongArray, types: LongArray) {
        val a = if (light) TextPreprocessor.light(first) else first
        val b = second?.let { if (light) TextPreprocessor.light(it) else it }
        val encoded = tok.encode(a, b, maxLen, pad)
        assertArrayEquals("input_ids", ids, encoded.inputIds)
        assertArrayEquals("attention_mask", mask, encoded.attentionMask)
        assertArrayEquals("token_type_ids", types, encoded.tokenTypeIds)
    }

    @Test fun special_raw() {
        check("[CLS] [SEP] [MASK] [UNK] [PAD]", null, false, 128, false,
            longArrayOf(2, 2, 3, 4, 1, 0, 3),
            longArrayOf(1, 1, 1, 1, 1, 1, 1),
            longArrayOf(0, 0, 0, 0, 0, 0, 0))
    }

    @Test fun special_light() {
        check("[CLS] [SEP] [MASK] [UNK] [PAD]", null, true, 128, false,
            longArrayOf(2, 2, 3, 4, 1, 0, 3),
            longArrayOf(1, 1, 1, 1, 1, 1, 1),
            longArrayOf(0, 0, 0, 0, 0, 0, 0))
    }

    @Test fun adjacent_special_raw() {
        check("hello[MASK]world \u0645\u0631\u062d\u0628\u0627[SEP]\u0628\u0639\u062f", null, false, 128, false,
            longArrayOf(2, 61932, 4, 21703, 7185, 3, 2112, 3),
            longArrayOf(1, 1, 1, 1, 1, 1, 1, 1),
            longArrayOf(0, 0, 0, 0, 0, 0, 0, 0))
    }

    @Test fun adjacent_special_light() {
        check("hello[MASK]world \u0645\u0631\u062d\u0628\u0627[SEP]\u0628\u0639\u062f", null, true, 128, false,
            longArrayOf(2, 61932, 4, 21703, 7185, 3, 2112, 3),
            longArrayOf(1, 1, 1, 1, 1, 1, 1, 1),
            longArrayOf(0, 0, 0, 0, 0, 0, 0, 0))
    }

    @Test fun whitespace_raw() {
        check(" \t\u0642\u0628\u0644\n\r\u0085\u00a0\u1680\u2003\u2028\u2029\u202f\u205f\u3000\u0628\u0639\u062f ", null, false, 128, false,
            longArrayOf(2, 2331, 2112, 3),
            longArrayOf(1, 1, 1, 1),
            longArrayOf(0, 0, 0, 0))
    }

    @Test fun python_controls_light() {
        check("\u0642\u0628\u0644\u001c\u0628\u0639\u062f\u001d\u0646\u0635\u001e\u0622\u062e\u0631\u001f\u0646\u0647\u0627\u064a\u0629", null, true, 128, false,
            longArrayOf(2, 2331, 2112, 2538, 2545, 4400, 3),
            longArrayOf(1, 1, 1, 1, 1, 1, 1),
            longArrayOf(0, 0, 0, 0, 0, 0, 0))
    }

    @Test fun unassigned_raw() {
        check("hello\u0378world", null, false, 128, false,
            longArrayOf(2, 1, 3),
            longArrayOf(1, 1, 1),
            longArrayOf(0, 0, 0))
    }

    @Test fun unassigned_light() {
        check("hello\u0378world", null, true, 128, false,
            longArrayOf(2, 1, 3),
            longArrayOf(1, 1, 1),
            longArrayOf(0, 0, 0))
    }

    @Test fun ws_2028_raw() {
        check("\u0642\u0628\u0644\u2028\u0628\u0639\u062f", null, false, 128, false,
            longArrayOf(2, 2331, 2112, 3),
            longArrayOf(1, 1, 1, 1),
            longArrayOf(0, 0, 0, 0))
    }

    @Test fun ws_2029_raw() {
        check("\u0642\u0628\u0644\u2029\u0628\u0639\u062f", null, false, 128, false,
            longArrayOf(2, 2331, 2112, 3),
            longArrayOf(1, 1, 1, 1),
            longArrayOf(0, 0, 0, 0))
    }

    @Test fun pair_truncation_raw() {
        check("hello hello hello hello hello hello hello hello hello hello hello hello hello hello hello ", "\u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 \u0645\u0631\u062d\u0628\u0627 ", false, 16, false,
            longArrayOf(2, 61932, 61932, 61932, 61932, 61932, 61932, 3, 7185, 7185, 7185, 7185, 7185, 7185, 7185, 3),
            longArrayOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1),
            longArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 1, 1, 1, 1))
    }
}
