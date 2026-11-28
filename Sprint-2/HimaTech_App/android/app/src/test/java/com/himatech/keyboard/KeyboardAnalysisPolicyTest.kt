package com.himatech.keyboard

import android.text.InputType
import android.view.inputmethod.EditorInfo
import org.junit.Assert.*
import org.junit.Test

class KeyboardAnalysisPolicyTest {
    @Test fun backgroundTrimDoesNotPermanentlyDisableFp32() {
        listOf(5, 20, 40, 60, 80).forEach {
            assertFalse(MemoryPressurePolicy.shouldPause(it, false, 1024L * 1024 * 1024))
        }
        listOf(10, 15).forEach {
            assertTrue(MemoryPressurePolicy.shouldPause(it, false, 1024L * 1024 * 1024))
        }
        assertTrue(MemoryPressurePolicy.shouldPause(40, true, 1024L * 1024 * 1024))
        assertTrue(MemoryPressurePolicy.shouldPause(40, false, 200L * 1024 * 1024))
    }
    @Test fun arabicBoundaries() {
        listOf("مرحبا ", "كيف حالك؟", "مرحبا.", "مرحبا،", "مرحبا\n").forEach {
            assertTrue(it, TextBoundary.isBoundary(it))
        }
        listOf("", "مرحبا").forEach { assertFalse(TextBoundary.isBoundary(it)) }
    }
    @Test fun onlyArabicMessagesQualifyForAnalysis() {
        assertTrue(TextBoundary.containsArabic("مرحبا"))
        assertTrue(TextBoundary.containsArabic("مرحبا 😊 https://example.com"))
        listOf("", "hello world", "123", "١٢٣", "😊", "؟،").forEach {
            assertFalse(TextBoundary.containsArabic(it))
        }
    }
    @Test fun sensitiveFieldsAreExcluded() {
        listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_PERSON_NAME, InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS).forEach {
            assertFalse(InputPolicy.mayAnalyze(InputType.TYPE_CLASS_TEXT or it, 0))
        }
        assertFalse(InputPolicy.mayAnalyze(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD, 0))
        assertFalse(InputPolicy.mayAnalyze(InputType.TYPE_CLASS_PHONE, 0))
        assertFalse(InputPolicy.mayAnalyze(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING))
        assertTrue(InputPolicy.mayAnalyze(InputType.TYPE_CLASS_TEXT, 0))
        assertTrue(InputPolicy.mayAnalyze(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE, 0))
    }
}
