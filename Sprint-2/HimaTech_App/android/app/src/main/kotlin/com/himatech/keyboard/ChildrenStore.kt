package com.himatech.keyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Locale

/**
 * The parent's children, saved on THIS phone (no database this term).
 * Each child gets a 6-digit pairing code; the child flow on the same phone looks the code up.
 * Next term this moves to the database and the screens stay the same.
 */
object ChildrenStore {
    private const val FILE = "himatech_children"
    private const val KEY = "children"
    private val random = SecureRandom()

    @Synchronized
    fun all(context: Context): List<Map<String, Any>> {
        val list = read(context)
        return (0 until list.length()).map { toMap(list.getJSONObject(it)) }
    }

    @Synchronized
    fun add(context: Context, name: String, age: Int): Map<String, Any> {
        val list = read(context)
        val used = (0 until list.length()).map { toWesternDigits(list.getJSONObject(it).optString("code")) }.toSet()
        var code: String
        // Locale.US: an Arabic phone would otherwise write the code in Arabic-Indic digits (٤٨٢٧١٩),
        // which the child's pairing field (Western digits only) can never match.
        do { code = String.format(Locale.US, "%06d", random.nextInt(1_000_000)) } while (code in used)
        val child = JSONObject()
            .put("id", "c_${System.currentTimeMillis()}")
            .put("name", name)
            .put("age", age.coerceIn(5, 15))
            .put("code", code)
        list.put(child)
        write(context, list)
        return toMap(child)
    }

    @Synchronized
    fun findByCode(context: Context, code: String): Map<String, Any>? {
        val list = read(context)
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            if (toWesternDigits(o.optString("code")) == toWesternDigits(code)) return toMap(o)
        }
        return null
    }

    /** Deletes the child with this id from this phone. */
    @Synchronized
    fun remove(context: Context, id: String) {
        val list = read(context)
        val kept = JSONArray()
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            if (o.optString("id") != id) kept.put(o)
        }
        write(context, kept)
    }

    private fun read(context: Context): JSONArray = try {
        JSONArray(context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "[]"))
    } catch (e: Exception) {
        JSONArray()
    }

    private fun write(context: Context, list: JSONArray) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, list.toString()).apply()
    }

    private fun toMap(o: JSONObject): Map<String, Any> {
        val map = HashMap<String, Any>()
        for (key in o.keys()) map[key] = o.get(key)
        // Children saved before the Locale.US fix may have an Arabic-digit code; show it in Western digits.
        (map["code"] as? String)?.let { map["code"] = toWesternDigits(it) }
        return map
    }

    /** Arabic-Indic (٠-٩) and Extended/Persian (۰-۹) digits to 0-9; everything else unchanged. */
    private fun toWesternDigits(s: String): String = buildString(s.length) {
        for (ch in s) append(when (ch) {
            in '٠'..'٩' -> '0' + (ch - '٠')
            in '۰'..'۹' -> '0' + (ch - '۰')
            else -> ch
        })
    }
}
