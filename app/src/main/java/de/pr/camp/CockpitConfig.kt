package de.pr.camp

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject

enum class ActionSlot(
    val key: String,
    val titleDe: String,
    val defaultCommand: String
) {
    HEIDENFELD_ON("heidenfeld_on", "Heidenfeld on", "turnOn"),
    HEIDENFELD_OFF("heidenfeld_off", "Heidenfeld off", "turnOff"),
    INNER_LIGHT_ON("inner_light_on", "Inner Light EIN", "turnOn"),
    INNER_LIGHT_OFF("inner_light_off", "Inner Light AUS", "turnOff"),
    OUTER_LIGHT_ON("outer_light_on", "Outer Light EIN", "turnOn"),
    OUTER_LIGHT_OFF("outer_light_off", "Outer Light AUS", "turnOff")
}

enum class ActionTargetType(val labelDe: String) {
    NONE("Nicht belegt"),
    SMARTLIFE_CLOUD_SCENE("Smart Life Szene (Cloud)"),
    SMARTLIFE_DEVICE("Smart-Life-Gerät (Schalter)"),
    WEBHOOK("Webhook URL"),
    SWITCHBOT_DEVICE("SwitchBot Gerät"),
    SWITCHBOT_IR("SwitchBot IR"),
    SWITCHBOT_SCENE("SwitchBot Szene"),
    LAUNCH_APP("App öffnen")
}

data class ActionBinding(
    val type: ActionTargetType = ActionTargetType.NONE,
    val target: String = "",
    val commandOrMethod: String = "",
    val label: String = ""
) {
    val isConfigured: Boolean
        get() = type != ActionTargetType.NONE && target.isNotBlank()
}

data class ThermostatConfig(
    val enabled: Boolean = true,
    val minTempCelsius: Double = 15.0,
    val maxTempCelsius: Double = 18.0
)

data class CockpitConfig(
    val switchBotToken: String = "",
    val switchBotSecret: String = "",
    val tempDeviceId: String = "",
    val tempDeviceName: String = "",
    val tuyaRegion: TuyaRegion = TuyaRegion.CENTRAL_EUROPE,
    val tuyaClientId: String = "",
    val tuyaClientSecret: String = "",
    val tuyaUserOrDeviceId: String = "",
    val tuyaHomeId: String = "",
    val actions: Map<ActionSlot, ActionBinding> = defaultActionBindings(),
    val thermostat: ThermostatConfig = ThermostatConfig()
) {
    val isSwitchBotConfigured: Boolean
        get() = switchBotToken.isNotBlank() && switchBotSecret.isNotBlank()

    val isTemperatureConfigured: Boolean
        get() = isSwitchBotConfigured && tempDeviceId.isNotBlank()

    val isTuyaConfigured: Boolean
        get() = tuyaClientId.isNotBlank() && tuyaClientSecret.isNotBlank()

    companion object {
        fun defaultBindingFor(slot: ActionSlot): ActionBinding = when (slot) {
            ActionSlot.HEIDENFELD_ON -> ActionBinding(
                type = ActionTargetType.SMARTLIFE_CLOUD_SCENE,
                label = "Smart Life Szene: Heidenfeld on"
            )
            ActionSlot.HEIDENFELD_OFF -> ActionBinding(
                type = ActionTargetType.SMARTLIFE_CLOUD_SCENE,
                label = "Smart Life Szene: Heidenfeld off"
            )
            else -> ActionBinding()
        }

        fun defaultActionBindings(): Map<ActionSlot, ActionBinding> =
            ActionSlot.entries.associateWith { defaultBindingFor(it) }
    }
}

object CockpitConfigStore {
    private const val PREFS_NAME = "camp_cockpit_prefs"
    private const val KEY_TOKEN = "sb_token"
    private const val KEY_SECRET = "sb_secret"
    private const val KEY_TEMP_DEVICE_ID = "sb_temp_device_id"
    private const val KEY_TEMP_DEVICE_NAME = "sb_temp_device_name"
    private const val KEY_TUYA_REGION = "tuya_region"
    private const val KEY_TUYA_CLIENT_ID = "tuya_client_id"
    private const val KEY_TUYA_CLIENT_SECRET = "tuya_client_secret"
    private const val KEY_TUYA_USER_OR_DEV = "tuya_user_or_dev"
    private const val KEY_TUYA_HOME_ID = "tuya_home_id"
    private const val KEY_ACTIONS_JSON = "actions_json"
    private const val KEY_THERMO_ENABLED = "thermo_enabled"
    private const val KEY_THERMO_MIN_TEMP = "thermo_min_temp"
    private const val KEY_THERMO_MAX_TEMP = "thermo_max_temp"
    private const val KEY_CACHED_TEMP = "cached_temp"
    private const val KEY_CACHED_HUMIDITY = "cached_humidity"
    private const val KEY_CACHED_UPDATED = "cached_updated"

    fun load(context: Context): CockpitConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasSavedActions = prefs.contains(KEY_ACTIONS_JSON)
        val actionsJson = runCatching {
            JSONObject(prefs.getString(KEY_ACTIONS_JSON, "{}") ?: "{}")
        }.getOrDefault(JSONObject())

        val actions = ActionSlot.entries.associateWith { slot ->
            val obj = actionsJson.optJSONObject(slot.key)
            if (obj == null) {
                if (hasSavedActions) ActionBinding() else CockpitConfig.defaultBindingFor(slot)
            } else {
                val rawType = obj.optString("type", ActionTargetType.NONE.name)
                if (rawType == "SMARTLIFE_IR") {
                    CockpitConfig.defaultBindingFor(slot)
                } else {
                    val type = runCatching {
                        ActionTargetType.valueOf(rawType)
                    }.getOrDefault(ActionTargetType.NONE)
                    ActionBinding(
                        type = type,
                        target = obj.optString("target", ""),
                        commandOrMethod = obj.optString("commandOrMethod", ""),
                        label = obj.optString("label", "")
                    )
                }
            }
        }

        val minTemp = prefs.getFloat(KEY_THERMO_MIN_TEMP, 15.0f).toDouble()
        val maxTemp = prefs.getFloat(KEY_THERMO_MAX_TEMP, 18.0f).toDouble()
            .coerceAtLeast(minTemp + 0.5)

        val region = runCatching {
            TuyaRegion.valueOf(prefs.getString(KEY_TUYA_REGION, TuyaRegion.CENTRAL_EUROPE.name) ?: TuyaRegion.CENTRAL_EUROPE.name)
        }.getOrDefault(TuyaRegion.CENTRAL_EUROPE)

        return CockpitConfig(
            switchBotToken = prefs.getString(KEY_TOKEN, "") ?: "",
            switchBotSecret = prefs.getString(KEY_SECRET, "") ?: "",
            tempDeviceId = prefs.getString(KEY_TEMP_DEVICE_ID, "") ?: "",
            tempDeviceName = prefs.getString(KEY_TEMP_DEVICE_NAME, "") ?: "",
            tuyaRegion = region,
            tuyaClientId = prefs.getString(KEY_TUYA_CLIENT_ID, "") ?: "",
            tuyaClientSecret = prefs.getString(KEY_TUYA_CLIENT_SECRET, "") ?: "",
            tuyaUserOrDeviceId = prefs.getString(KEY_TUYA_USER_OR_DEV, "") ?: "",
            tuyaHomeId = prefs.getString(KEY_TUYA_HOME_ID, "") ?: "",
            actions = actions,
            thermostat = ThermostatConfig(
                enabled = prefs.getBoolean(KEY_THERMO_ENABLED, true),
                minTempCelsius = minTemp,
                maxTempCelsius = maxTemp
            )
        )
    }

    fun save(context: Context, config: CockpitConfig) {
        val actionsJson = JSONObject()
        config.actions.forEach { (slot, binding) ->
            val obj = JSONObject().apply {
                put("type", binding.type.name)
                put("target", binding.target)
                put("commandOrMethod", binding.commandOrMethod)
                put("label", binding.label)
            }
            actionsJson.put(slot.key, obj)
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_TOKEN, config.switchBotToken.trim())
            putString(KEY_SECRET, config.switchBotSecret.trim())
            putString(KEY_TEMP_DEVICE_ID, config.tempDeviceId.trim())
            putString(KEY_TEMP_DEVICE_NAME, config.tempDeviceName.trim())
            putString(KEY_TUYA_REGION, config.tuyaRegion.name)
            putString(KEY_TUYA_CLIENT_ID, config.tuyaClientId.trim())
            putString(KEY_TUYA_CLIENT_SECRET, config.tuyaClientSecret.trim())
            putString(KEY_TUYA_USER_OR_DEV, config.tuyaUserOrDeviceId.trim())
            putString(KEY_TUYA_HOME_ID, config.tuyaHomeId.trim())
            putString(KEY_ACTIONS_JSON, actionsJson.toString())
            putBoolean(KEY_THERMO_ENABLED, config.thermostat.enabled)
            putFloat(KEY_THERMO_MIN_TEMP, config.thermostat.minTempCelsius.toFloat())
            putFloat(KEY_THERMO_MAX_TEMP, config.thermostat.maxTempCelsius.toFloat())
        }
    }

    fun saveCachedTemperature(context: Context, reading: SwitchBotTemperatureReading) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putFloat(KEY_CACHED_TEMP, reading.temperatureCelsius.toFloat())
            putInt(KEY_CACHED_HUMIDITY, reading.humidity ?: -1)
            putLong(KEY_CACHED_UPDATED, reading.updatedAtMillis)
        }
    }

    fun loadCachedTemperature(context: Context, deviceName: String): SwitchBotTemperatureReading? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_CACHED_TEMP)) return null
        val temp = prefs.getFloat(KEY_CACHED_TEMP, 0f).toDouble()
        val humidity = prefs.getInt(KEY_CACHED_HUMIDITY, -1).takeIf { it >= 0 }
        val updated = prefs.getLong(KEY_CACHED_UPDATED, 0L)
        return SwitchBotTemperatureReading(
            temperatureCelsius = temp,
            humidity = humidity,
            deviceName = deviceName,
            updatedAtMillis = updated
        )
    }
}
