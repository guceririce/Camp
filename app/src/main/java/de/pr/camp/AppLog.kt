package de.pr.camp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class LogEntry(
    val timeMillis: Long,
    val source: String,
    val message: String,
    val ok: Boolean
)

/** Speichert die letzten Aktionen lokal auf dem Handy (max. 200 Einträge). */
object AppLog {
    private const val PREFS = "camp_log"
    private const val KEY = "entries"
    private const val MAX_ENTRIES = 200

    @Synchronized
    fun add(context: Context, source: String, message: String, ok: Boolean = true) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val alt = runCatching { JSONArray(prefs.getString(KEY, "[]") ?: "[]") }.getOrDefault(JSONArray())
        val neu = JSONArray()
        neu.put(
            JSONObject()
                .put("t", System.currentTimeMillis())
                .put("s", source)
                .put("m", message)
                .put("ok", ok)
        )
        for (i in 0 until minOf(alt.length(), MAX_ENTRIES - 1)) {
            neu.put(alt.getJSONObject(i))
        }
        prefs.edit().putString(KEY, neu.toString()).apply()
    }

    fun all(context: Context): List<LogEntry> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString(KEY, "[]") ?: "[]") }.getOrDefault(JSONArray())
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            LogEntry(
                timeMillis = o.optLong("t"),
                source = o.optString("s"),
                message = o.optString("m"),
                ok = o.optBoolean("ok", true)
            )
        }
    }

    @Synchronized
    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
}
