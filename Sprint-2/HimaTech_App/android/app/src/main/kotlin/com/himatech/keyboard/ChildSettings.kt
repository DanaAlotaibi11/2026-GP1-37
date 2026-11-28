package com.himatech.keyboard

import android.content.Context
import java.security.MessageDigest

/**
 * The child profile on this phone, written by the Flutter app when the phone is paired
 * (see com.himatech.app.MainActivity) and read by the keyboard.
 *
 * Holds no text. The keyboard and the app run in the same process, so plain SharedPreferences are enough.
 */
data class ChildSettings(
    val paired: Boolean,
    val childId: String,
    val childName: String,
    val age: Int,
) {
    /** Age band of the Age-Adaptive Risk Matrix: S1 5-8, S2 9-11, S3 12-15. */
    val ageBand: String get() = ageBandOf(age)

    companion object {
        private const val FILE = "himatech_child"
        const val DEFAULT_AGE = 10 // S2 "9-11", the band the keyboard used before pairing existed

        fun ageBandOf(age: Int): String = when {
            age <= 8 -> "5-8"
            age <= 11 -> "9-11"
            else -> "12-15"
        }

        fun load(context: Context): ChildSettings {
            val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            return ChildSettings(
                paired = p.getBoolean("paired", false),
                childId = p.getString("child_id", null) ?: "c_unpaired",
                childName = p.getString("child_name", null) ?: "",
                age = p.getInt("age", DEFAULT_AGE),
            )
        }

        fun save(context: Context, settings: ChildSettings) {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putBoolean("paired", settings.paired)
                .putString("child_id", settings.childId)
                .putString("child_name", settings.childName)
                .putInt("age", settings.age)
                .apply()
        }

        /** Parent PIN that unlocks the parent area on the child's phone. Only a salted SHA-256 is kept. */
        fun setParentPin(context: Context, pin: String) {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putString("pin_hash", hash(context, pin)).apply()
        }

        fun checkParentPin(context: Context, pin: String): Boolean {
            val stored = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("pin_hash", null)
                ?: return false
            return MessageDigest.isEqual(stored.toByteArray(), hash(context, pin).toByteArray())
        }

        private fun hash(context: Context, pin: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest("himatech:${context.packageName}:$pin".toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun clear(context: Context) {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().clear().apply()
        }
    }
}
