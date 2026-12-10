package de.pr.camp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek

enum class TriggerType { TIME, GEOFENCE_ENTER, GEOFENCE_EXIT }

/** Eine Regel: wann (Trigger) und welche Aktionen. */
data class Rule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val trigger: TriggerType = TriggerType.TIME,
    val hour: Int = 18,
    val minute: Int = 0,
    val days: Set<DayOfWeek> = DayOfWeek.values().toSet(),
    val actions: List<ActionSlot> = emptyList()
)

object RuleStore {
    private const val PREFS = "camp_rules"
    private const val KEY = "rules"

    fun load(context: Context): List<Rule> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString(KEY, "[]") ?: "[]") }.getOrDefault(JSONArray())
        return (0 until arr.length()).mapNotNull { i ->
            runCatching { fromJson(arr.getJSONObject(i)) }.getOrNull()
        }
    }

    fun save(context: Context, rules: List<Rule>) {
        val arr = JSONArray()
        rules.forEach { arr.put(toJson(it)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, arr.toString())
            .apply()
    }

    private fun toJson(r: Rule): JSONObject = JSONObject()
        .put("id", r.id)
        .put("name", r.name)
        .put("enabled", r.enabled)
        .put("trigger", r.trigger.name)
        .put("hour", r.hour)
        .put("minute", r.minute)
        .put("days", JSONArray(r.days.map { it.name }))
        .put("actions", JSONArray(r.actions.map { it.name }))

    private fun fromJson(o: JSONObject): Rule {
        val daysArr = o.optJSONArray("days") ?: JSONArray()
        val actionsArr = o.optJSONArray("actions") ?: JSONArray()
        return Rule(
            id = o.getString("id"),
            name = o.optString("name", "Regel"),
            enabled = o.optBoolean("enabled", true),
            trigger = TriggerType.valueOf(o.optString("trigger", TriggerType.TIME.name)),
            hour = o.optInt("hour", 18),
            minute = o.optInt("minute", 0),
            days = (0 until daysArr.length()).map { DayOfWeek.valueOf(daysArr.getString(it)) }.toSet(),
            actions = (0 until actionsArr.length()).map { ActionSlot.valueOf(actionsArr.getString(it)) }
        )
    }
}