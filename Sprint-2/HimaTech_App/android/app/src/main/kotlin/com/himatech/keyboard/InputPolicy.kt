package com.himatech.keyboard

import android.text.InputType
import android.view.inputmethod.EditorInfo

/** Security requirement from the plan: password fields are never read or analyzed. */
object InputPolicy {
    fun mayAnalyze(info: EditorInfo?): Boolean {
        if (info == null) return false
        return mayAnalyze(info.inputType, info.imeOptions)
    }

    fun mayAnalyze(type: Int, imeOptions: Int): Boolean {
        if (imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0) return false
        val cls = type and InputType.TYPE_MASK_CLASS
        val variation = type and InputType.TYPE_MASK_VARIATION
        if (cls == InputType.TYPE_CLASS_TEXT && variation in TEXT_PASSWORDS) return false
        if (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) return false
        // Numbers, phone numbers and dates carry no message text.
        if (cls != InputType.TYPE_CLASS_TEXT) return false
        if (variation in SENSITIVE_TEXT) return false
        return true
    }

    /** Word suggestions: any text field except passwords (the strip never reads beyond the current word). */
    fun maySuggest(info: EditorInfo?): Boolean {
        if (info == null) return false
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        return cls == InputType.TYPE_CLASS_TEXT && variation !in TEXT_PASSWORDS
    }

    private val TEXT_PASSWORDS = setOf(
        InputType.TYPE_TEXT_VARIATION_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
    )
    private val SENSITIVE_TEXT = setOf(
        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_URI,
        InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_PERSON_NAME,
    )
}
