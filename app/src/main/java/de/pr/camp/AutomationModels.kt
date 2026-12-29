package de.pr.camp

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek

enum class TriggerType {
    TIME,
    SUNRISE,
    SUNSET,
    GEOFENCE_ENTER,
    GEOFENCE_EXIT
}

data class DeviceRuleAction(
    val deviceId: String,
    val deviceName: String,
    val switchCode: String,
    val turnOn: Boolean
)

data class Rule(
    val id: String,
    val name: String,
    val enabled: Boolean,
    val trigger: TriggerType,
    val hour: Int,
    val minute: Int,
    val days: Set<DayOfWeek>,
    val actions: List<ActionSlot>,
    val sunOffsetMinutes: Int = 0,
    val deviceActions: List<DeviceRuleAction> = emptyList(),
    val endHour: Int? = null,
    val endMinute: Int? = null,
    val geofenceRadiusMeters: Int = 100,
    val conditionSunrise: Boolean = false,
    val conditionSunset: Boolean = false,
    val conditionAtHome: Boolean = false,
    val conditionTempCold: Boolean = false,
    val startDate: String = "",
    val endDate: String = "",
    val exitDistanceMeters: Int? = null
)

object RuleStore {
    private const val PREFS = "camp_rules"
    private const val KEY = "list"

    fun load(context: Context): List<Rule> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val trigger = runCatching {
                    TriggerType.valueOf(o.optString("trigger", "TIME"))
                }.getOrDefault(TriggerType.TIME)

                val daysArr = o.optJSONArray("days") ?: JSONArray()
                val days = buildSet {
                    for (d in 0 until daysArr.length()) {
                        runCatching { DayOfWeek.of(daysArr.getInt(d)) }.getOrNull()?.let(::add)
                    }
                }.ifEmpty { DayOfWeek.entries.toSet() }

                val actionsArr = o.optJSONArray("actions") ?: JSONArray()
                val actions = buildList {
                    for (a in 0 until actionsArr.length()) {
                        runCatching { ActionSlot.valueOf(actionsArr.getString(a)) }
                            .getOrNull()?.let(::add)
                    }
                }

                val devArr = o.optJSONArray("deviceActions") ?: JSONArray()
                val devActions = buildList {
                    for (d in 0 until devArr.length()) {
                        val item = devArr.optJSONObject(d) ?: continue
                        val id = item.optString("deviceId")
                        if (id.isBlank()) continue
                        add(
                            DeviceRuleAction(
                                deviceId = id,
                                deviceName = item.optString("deviceName", "Gerät"),
                                switchCode = item.optString("switchCode", "switch_1"),
                                turnOn = item.optBoolean("turnOn", true)
                            )
                        )
                    }
                }

                val endHour = if (o.has("endHour") && !o.isNull("endHour")) o.optInt("endHour") else null
                val endMinute = if (o.has("endMinute") && !o.isNull("endMinute")) o.optInt("endMinute") else null
                val exitDistanceMeters = if (o.has("exitDistanceMeters") && !o.isNull("exitDistanceMeters")) o.optInt("exitDistanceMeters") else null

                add(
                    Rule(
                        id = o.optString("id"),
                        name = o.optString("name", "Regel"),
                        enabled = o.optBoolean("enabled", true),
                        trigger = trigger,
                        hour = o.optInt("hour", 18),
                        minute = o.optInt("minute", 0),
                        days = days,
                        actions = actions,
                        sunOffsetMinutes = o.optInt("sunOffsetMinutes", 0),
                        conditionSunrise = o.optBoolean("conditionSunrise", false),
                        conditionSunset = o.optBoolean("conditionSunset", false),
                        conditionAtHome = o.optBoolean("conditionAtHome", false),
                        conditionTempCold = o.optBoolean("conditionTempCold", false),
                        geofenceRadiusMeters = o.optInt("geofenceRadiusMeters", 100),
                        deviceActions = devActions,
                        endHour = endHour,
                        endMinute = endMinute,
                        startDate = o.optString("startDate", ""),
                        endDate = o.optString("endDate", ""),
                        exitDistanceMeters = exitDistanceMeters
                    )
                )
            }
        }
    }

    fun save(context: Context, list: List<Rule>) {
        val arr = JSONArray()
        list.forEach { r ->
            val daysArr = JSONArray().apply {
                r.days.sortedBy { it.value }.forEach { put(it.value) }
            }
            val actionsArr = JSONArray().apply {
                r.actions.forEach { put(it.name) }
            }
            val devArr = JSONArray().apply {
                r.deviceActions.forEach { d ->
                    put(
                        JSONObject()
                            .put("deviceId", d.deviceId)
                            .put("deviceName", d.deviceName)
                            .put("switchCode", d.switchCode)
                            .put("turnOn", d.turnOn)
                    )
                }
            }
            val obj = JSONObject()
                .put("id", r.id)
                .put("name", r.name)
                .put("enabled", r.enabled)
                .put("trigger", r.trigger.name)
                .put("hour", r.hour)
                .put("minute", r.minute)
                .put("days", daysArr)
                .put("actions", actionsArr)
                .put("sunOffsetMinutes", r.sunOffsetMinutes)
                .put("conditionSunrise", r.conditionSunrise)
                .put("conditionSunset", r.conditionSunset)
                .put("conditionAtHome", r.conditionAtHome)
                .put("conditionTempCold", r.conditionTempCold)
                .put("geofenceRadiusMeters", r.geofenceRadiusMeters)
                .put("deviceActions", devArr)
                .put("startDate", r.startDate)
                .put("endDate", r.endDate)
                if (r.exitDistanceMeters != null) obj.put("exitDistanceMeters", r.exitDistanceMeters)
            if (r.endHour != null && r.endMinute != null) {
                obj.put("endHour", r.endHour).put("endMinute", r.endMinute)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY, arr.toString())
        }
    }
}
