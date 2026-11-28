package com.himatech.keyboard

/** Debounced word/sentence boundaries, with idle/send/field-close as fallbacks. */
object TextBoundary {
    fun isBoundary(text: String): Boolean = text.lastOrNull()?.let {
        it.isWhitespace() || it in ".!?\u061f\u060c\u061b:"
    } ?: false

    /** Arabic messages only. Digits, emoji, punctuation and English alone do not qualify. */
    fun containsArabic(text: String): Boolean = text.codePoints().anyMatch {
        Character.isLetter(it) && Character.UnicodeScript.of(it) == Character.UnicodeScript.ARABIC
    }
}
