package com.himatech.keyboard.onnx

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class WordPieceTokenizerTest {
    private val vocab = listOf(
        "[PAD]", "[UNK]", "[CLS]", "[SEP]", "تعال", "نلعب", "بكرة", "غبي", "##ين", "والله", "انك", "!", "😂",
    ).withIndex().associate { it.value to it.index }
    private val tok = WordPieceTokenizer(vocab, lowerCase = false)

    @Test fun splitsWordsPiecesAndPunctuation() {
        // "غبيين" -> غبي ##ين, "!" split off, unknown word -> [UNK]
        assertEquals(listOf(7, 8, 11, 1), tok.tokenize("غبيين! مجهول"))
    }

    @Test fun pairEncodingWithPadding() {
        val e = tok.encode("تعال نلعب", "والله", maxLen = 8)
        assertArrayEquals(longArrayOf(2, 4, 5, 3, 9, 3, 0, 0), e.inputIds)
        assertArrayEquals(longArrayOf(1, 1, 1, 1, 1, 1, 0, 0), e.attentionMask)
        assertArrayEquals(longArrayOf(0, 0, 0, 0, 1, 1, 0, 0), e.tokenTypeIds)
    }

    @Test fun truncatesLongerSideFirst() {
        val e = tok.encode("تعال", "والله انك غبي بكرة", maxLen = 6)
        // [CLS] تعال [SEP] والله انك [SEP]
        assertArrayEquals(longArrayOf(2, 4, 3, 9, 10, 3), e.inputIds)
    }
}
