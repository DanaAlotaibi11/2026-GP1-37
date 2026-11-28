package com.himatech.keyboard

enum class KeyType { CHAR, SHIFT, DELETE, SPACE, ENTER, LANG, SYMBOLS, LETTERS, EMOJI }

/** [alts] show on long press (hamza forms, Arabic digits). */
data class Key(
    val label: String,
    val type: KeyType = KeyType.CHAR,
    val text: String = label,
    val alts: List<String> = emptyList(),
    val weight: Float = 1f,
)

enum class Page { ARABIC, ENGLISH, SYMBOLS, EMOJI }

object Layouts {
    private fun chars(s: String, alts: Map<String, List<String>> = emptyMap()) =
        s.split(" ").map { Key(it, alts = alts[it].orEmpty()) }

    private val arabicAlts = mapOf(
        "ا" to listOf("أ", "إ", "آ"),
        "ء" to listOf("ئ", "أ", "إ"),
        "ي" to listOf("ئ", "ى"),
        "و" to listOf("ؤ"),
        "ه" to listOf("ة"),
        "ل" to listOf("لا"),
    )

    private fun bottomRow(comma: String) = listOf(
        Key("?123", KeyType.SYMBOLS, weight = 1.4f),
        Key("🌐", KeyType.LANG),
        Key("😀", KeyType.EMOJI),
        Key(comma),
        Key(" ", KeyType.SPACE, weight = 4f),
        Key("."),
        Key("⏎", KeyType.ENTER, weight = 1.4f),
    )

    val arabic: List<List<Key>> = listOf(
        chars("ض ص ث ق ف غ ع ه خ ح ج", arabicAlts),
        chars("ش س ي ب ل ا ت ن م ك ط", arabicAlts),
        chars("ذ ء ؤ ر ى ة و ز ظ د", arabicAlts) + Key("⌫", KeyType.DELETE, weight = 1.4f),
        bottomRow("،"),
    )

    val english: List<List<Key>> = listOf(
        chars("q w e r t y u i o p"),
        chars("a s d f g h j k l"),
        listOf(Key("⇧", KeyType.SHIFT, weight = 1.4f)) + chars("z x c v b n m") +
            Key("⌫", KeyType.DELETE, weight = 1.4f),
        bottomRow(","),
    )

    private val arabicDigits = "٠١٢٣٤٥٦٧٨٩"

    val symbols: List<List<Key>> = listOf(
        "1234567890".mapIndexed { i, c ->
            val d = (i + 1) % 10
            Key(c.toString(), alts = listOf(arabicDigits[d].toString()))
        },
        chars("@ # $ % & - + ( ) /"),
        chars("! ؟ ? : ; ' \" * _") + Key("⌫", KeyType.DELETE, weight = 1.4f),
        listOf(
            Key("ABC", KeyType.LETTERS, weight = 1.4f),
            Key("🌐", KeyType.LANG),
            Key("😀", KeyType.EMOJI),
            Key(","),
            Key(" ", KeyType.SPACE, weight = 4f),
            Key("."),
            Key("⏎", KeyType.ENTER, weight = 1.4f),
        ),
    )

    /** The emoji page is built by KeyboardView from [Emojis]; it has no key rows here. */
    fun rows(page: Page) = when (page) {
        Page.ARABIC -> arabic
        Page.ENGLISH -> english
        Page.SYMBOLS -> symbols
        Page.EMOJI -> emptyList()
    }
}
