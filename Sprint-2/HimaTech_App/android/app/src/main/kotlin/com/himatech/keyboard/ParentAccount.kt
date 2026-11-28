package com.himatech.keyboard

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The parent account on THIS phone (this term only, no backend).
 * Sign-up saves it; login accepts only the same email and password. One account per phone:
 * a new sign-up replaces the old one. Next term the same calls go to Firebase Auth.
 *
 * The password is never stored: only a PBKDF2 hash with a random salt.
 */
object ParentAccount {
    private const val FILE = "himatech_parent_account"
    private const val ITERATIONS = 10_000

    fun create(context: Context, name: String, email: String, phone: String, password: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("name", name.trim())
            .putString("email", normalize(email))
            .putString("phone", phone.trim())
            .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("hash", hash(password, salt))
            .apply()
    }

    fun login(context: Context, email: String, password: String): Boolean {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val savedEmail = p.getString("email", null) ?: return false
        val salt = p.getString("salt", null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return false
        val savedHash = p.getString("hash", null) ?: return false
        if (savedEmail != normalize(email)) return false
        return MessageDigest.isEqual(savedHash.toByteArray(), hash(password, salt).toByteArray())
    }

    private fun normalize(email: String) = email.trim().lowercase()

    private fun hash(password: String, salt: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}
