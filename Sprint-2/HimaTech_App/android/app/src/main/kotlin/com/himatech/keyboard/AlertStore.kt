package com.himatech.keyboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.himatech.keyboard.analysis.RiskEvent
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Alerts the keyboard raised on THIS phone, kept so the Flutter app can show them.
 *
 * Phase 1 (no backend): the parent screens read this list, so a one-phone demo works end to end.
 * Phase 2: the same [RiskEvent] map is also written to Firestore and the parent's phone reads it there.
 *
 * Each alert is the text-free [RiskEvent] map plus an id, the Dynamic Risk Score of its track,
 * the app it was typed in (shown to the parent, team decision) and a reviewed flag.
 * No message text; each alert keeps its exact creation time.
 */
object AlertStore {
    private const val FILE = "himatech_alerts"
    private const val KEY = "alerts"
    private const val MAX_ALERTS = 200

    private val main = Handler(Looper.getMainLooper())

    /** Set by the Flutter bridge while the app is open; called on the main thread. */
    @Volatile var listener: ((Map<String, Any>) -> Unit)? = null

    @Synchronized
    fun add(context: Context, event: RiskEvent, drs: Double?, drsLevel: String?,
            appPackage: String = "", appName: String = ""): Map<String, Any> {
        val alert = HashMap<String, Any>(event.toMap())
        alert["id"] = UUID.randomUUID().toString()
        alert["created_at_ms"] = System.currentTimeMillis()
        alert["reviewed"] = false
        alert["app_package"] = appPackage
        alert["app_name"] = appName
        if (drs != null) alert["drs"] = drs
        if (drsLevel != null) alert["drs_level"] = drsLevel

        val list = read(context)
        list.put(JSONObject(alert as Map<*, *>))
        while (list.length() > MAX_ALERTS) list.remove(0)
        write(context, list)

        main.post { listener?.invoke(alert) }
        return alert
    }

    @Synchronized
    fun all(context: Context): List<Map<String, Any>> {
        val list = read(context)
        return (0 until list.length()).map { toMap(list.getJSONObject(it)) }
    }

    @Synchronized
    fun markReviewed(context: Context, id: String) {
        val list = read(context)
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            if (o.optString("id") == id) o.put("reviewed", true)
        }
        write(context, list)
    }

    @Synchronized
    fun clear(context: Context) = write(context, JSONArray())

    /** Deletes only the alerts raised for this child (matched on child_id). */
    @Synchronized
    fun removeForChild(context: Context, childId: String) {
        val list = read(context)
        val kept = JSONArray()
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            if (o.optString("child_id") != childId) kept.put(o)
        }
        write(context, kept)
    }

    /**
     * Deletes alerts whose child no longer exists on this phone (child_id not in [keepChildIds],
     * or empty/missing). Returns how many were removed.
     */
    @Synchronized
    fun removeOrphans(context: Context, keepChildIds: Set<String>): Int {
        val list = read(context)
        val kept = JSONArray()
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            val childId = o.optString("child_id")
            if (childId.isNotEmpty() && childId in keepChildIds) kept.put(o)
        }
        val removed = list.length() - kept.length()
        if (removed > 0) write(context, kept)
        return removed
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
        return map
    }

}
