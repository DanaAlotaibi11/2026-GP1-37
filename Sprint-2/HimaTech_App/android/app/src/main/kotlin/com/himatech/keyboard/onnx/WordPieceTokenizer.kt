package com.himatech.keyboard.onnx

import java.text.Normalizer

/**
 * BERT WordPiece tokenizer, written to give the same ids as Hugging Face's BertTokenizer
 * for the vocab.txt saved by the spike notebook (out/marbertv2_tokenizer/vocab.txt).
 * Set [lowerCase] to the do_lower_case value in that folder's tokenizer_config.json.
 * Check: the ids for the notebook's SAMPLE must equal the `val ids = ...` line it prints.
 */
class WordPieceTokenizer(
    private val vocab: Map<String, Int>,
    private val lowerCase: Boolean,
    /** HF strip_accents: null means "same as lowerCase" (the BERT default). */
    stripAccents: Boolean? = null,
    private val maxCharsPerWord: Int = 100,
) {
    private val stripAccents = stripAccents ?: lowerCase

    val clsId = id("[CLS]")
    val sepId = id("[SEP]")
    val padId = id("[PAD]")
    private val unkId = id("[UNK]")
    // Match literal special tokens before normalization, even inside an ordinary word.
    // Lowercase spellings are ordinary text, as in the saved HF tokenizer.
    private val specialTokens = Regex(
        listOf("[PAD]", "[UNK]", "[CLS]", "[SEP]", "[MASK]")
            .filter { it in vocab }.joinToString("|") { Regex.escape(it) }
    )

    private fun id(token: String) = vocab[token] ?: error("vocab has no $token")

    class Encoded(val inputIds: LongArray, val attentionMask: LongArray, val tokenTypeIds: LongArray)

    /**
     * [CLS] first [SEP] second [SEP], padded to [maxLen].
     * Like HF's "longest_first" truncation: drops tokens from the end of the longer side.
     * With [pad] false the arrays are only as long as the real tokens (like dynamic padding in training).
     */
    fun encode(first: String, second: String?, maxLen: Int, pad: Boolean = true): Encoded {
        val a = tokenize(first).toMutableList()
        val b = second?.let { tokenize(it).toMutableList() }
        val special = if (b == null) 2 else 3
        while (a.size + (b?.size ?: 0) + special > maxLen) {
            // The HF fast tokenizer removes from the first sequence on equal-length ties.
            if (b != null && b.size > a.size) b.removeAt(b.lastIndex) else a.removeAt(a.lastIndex)
        }
        val ids = ArrayList<Long>(maxLen)
        val types = ArrayList<Long>(maxLen)
        ids += clsId.toLong(); a.forEach { ids += it.toLong() }; ids += sepId.toLong()
        repeat(ids.size) { types += 0L }
        if (b != null) {
            b.forEach { ids += it.toLong() }; ids += sepId.toLong()
            repeat(b.size + 1) { types += 1L }
        }
        val len = if (pad) maxLen else ids.size
        val mask = LongArray(len) { if (it < ids.size) 1L else 0L }
        val idArr = LongArray(len) { if (it < ids.size) ids[it] else padId.toLong() }
        val typeArr = LongArray(len) { if (it < types.size) types[it] else 0L }
        return Encoded(idArr, mask, typeArr)
    }

    fun tokenize(text: String): List<Int> {
        val out = ArrayList<Int>()
        var start = 0
        for (match in specialTokens.findAll(text)) {
            out += basicTokenize(text.substring(start, match.range.first)).flatMap(::wordPiece)
            out += id(match.value)
            start = match.range.last + 1
        }
        out += basicTokenize(text.substring(start)).flatMap(::wordPiece)
        return out
    }

    private fun wordPiece(word: String): List<Int> {
        if (word.codePointCount(0, word.length) > maxCharsPerWord) return listOf(unkId)
        val out = ArrayList<Int>()
        var start = 0
        while (start < word.length) {
            var end = word.length
            var found: Int? = null
            while (start < end) {
                val piece = (if (start > 0) "##" else "") + word.substring(start, end)
                val id = vocab[piece]
                if (id != null) { found = id; break }
                end = word.offsetByCodePoints(end, -1)
            }
            if (found == null) return listOf(unkId)
            out += found
            start = end
        }
        return out
    }

    // ---- BasicTokenizer ----

    private fun basicTokenize(text: String): List<String> {
        val cleaned = StringBuilder()
        text.codePoints().forEach { cp ->
            when {
                cp == 0 || cp == 0xFFFD || isControl(cp) -> {}
                isWhitespace(cp) -> cleaned.append(' ')
                isChinese(cp) -> cleaned.append(' ').appendCodePoint(cp).append(' ')
                else -> cleaned.appendCodePoint(cp)
            }
        }
        val out = ArrayList<String>()
        for (raw in Normalizer.normalize(cleaned, Normalizer.Form.NFC).split(' ')) {
            if (raw.isEmpty()) continue
            var tok = raw
            if (lowerCase) tok = tok.lowercase()
            if (stripAccents) tok = removeAccents(tok)
            splitOnPunctuation(tok, out)
        }
        return out
    }

    private fun splitOnPunctuation(token: String, out: MutableList<String>) {
        val cur = StringBuilder()
        token.codePoints().forEach { cp ->
            if (isPunctuation(cp)) {
                if (cur.isNotEmpty()) { out += cur.toString(); cur.setLength(0) }
                out += String(Character.toChars(cp))
            } else cur.appendCodePoint(cp)
        }
        if (cur.isNotEmpty()) out += cur.toString()
    }

    private fun removeAccents(s: String): String {
        val nfd = Normalizer.normalize(s, Normalizer.Form.NFD)
        val sb = StringBuilder()
        nfd.codePoints().forEach { if (Character.getType(it) != Character.NON_SPACING_MARK.toInt()) sb.appendCodePoint(it) }
        return sb.toString()
    }

    private fun isWhitespace(cp: Int) =
        cp == ' '.code || cp == '\t'.code || cp == '\n'.code || cp == '\r'.code ||
            Character.getType(cp) == Character.SPACE_SEPARATOR.toInt() ||
            Character.getType(cp) == Character.LINE_SEPARATOR.toInt() ||
            Character.getType(cp) == Character.PARAGRAPH_SEPARATOR.toInt()

    private fun isControl(cp: Int): Boolean {
        if (cp == '\t'.code || cp == '\n'.code || cp == '\r'.code) return false
        val t = Character.getType(cp)
        return t == Character.CONTROL.toInt() || t == Character.FORMAT.toInt() ||
            t == Character.PRIVATE_USE.toInt() || t == Character.SURROGATE.toInt()
    }

    private fun isPunctuation(cp: Int): Boolean {
        if (cp in 33..47 || cp in 58..64 || cp in 91..96 || cp in 123..126) return true
        return when (Character.getType(cp).toByte()) {
            Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION,
            Character.END_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION,
            Character.FINAL_QUOTE_PUNCTUATION, Character.OTHER_PUNCTUATION -> true
            else -> false
        }
    }

    private fun isChinese(cp: Int) =
        cp in 0x4E00..0x9FFF || cp in 0x3400..0x4DBF || cp in 0x20000..0x2A6DF ||
            cp in 0x2A700..0x2B73F || cp in 0x2B740..0x2B81F || cp in 0x2B820..0x2CEAF ||
            cp in 0xF900..0xFAFF || cp in 0x2F800..0x2FA1F

    companion object {
        fun loadVocab(lines: Sequence<String>): Map<String, Int> {
            val map = HashMap<String, Int>()
            lines.forEachIndexed { i, line -> map[line.trimEnd('\n', '\r')] = i }
            return map
        }
    }
}
