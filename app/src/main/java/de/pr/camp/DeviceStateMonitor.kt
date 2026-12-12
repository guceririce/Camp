package de.pr.camp

import android.content.Context
import androidx.core.content.edit

object DeviceStateMonitor {
    private const val PREFS = "camp_device_states"

    suspend fun checkAllDevices(context: Context, config: CockpitConfig) {
        if (!config.isTuyaConfigured) return
        val devices = MyDeviceStore.load(context)
        if (devices.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        for (dev in devices) {
            val statusRes = TuyaCloudClient.deviceStatus(
                region = config.tuyaRegion,
                clientId = config.tuyaClientId,
                secret = config.tuyaClientSecret,
                deviceId = dev.id
            ).getOrNull() ?: continue

            val isOn = statusRes[dev.switchCode]?.equals("true", ignoreCase = true) == true
            val key = "state_${dev.id}"
            val lastAppReason = prefs.getString("reason_${dev.id}", null)
            val lastAppTs = prefs.getLong("reason_ts_${dev.id}", 0L)

            if (prefs.contains(key)) {
                val prevOn = prefs.getBoolean(key, isOn)
                if (prevOn != isOn) {
                    val reason = if (lastAppReason != null && System.currentTimeMillis() - lastAppTs < 20L * 60L * 1000L) {
                        lastAppReason
                    } else {
                        TuyaCloudClient.fetchLastTriggerReason(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id)
                    }
                    val stateText = if (isOn) "Eingeschaltet (AUS -> AN) | Grund: $reason" else "Ausgeschaltet (AN -> AUS) | Grund: $reason"
                    AppLog.add(context, dev.name, stateText, ok = isOn)
                }
            } else {
                val initText = if (isOn) "Überwachung aktiv: AN" else "Überwachung aktiv: AUS"
                AppLog.add(context, dev.name, initText, ok = isOn)
            }
            if (!isOn && dev.name.contains("Hama", ignoreCase = true)) {
                val reOn = TuyaCloudClient.switchDevice(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id, dev.switchCode, true).isSuccess
                if (reOn) {
                    AppLog.add(context, dev.name, "Auto-Wiederherstellung: Sofort wieder eingeschaltet | Grund: Heizungs-Stromschutz", ok = true); GeminiRuleClient.analyzeHamaAndLogs(context).getOrNull()?.let { AppLog.add(context, "Gemini Diagnose", it, ok = true) }
                    prefs.edit { putBoolean(key, true) }
                    continue
                }
            }
            prefs.edit { putBoolean(key, isOn) }
        }
    }

    fun recordManualSwitch(context: Context, deviceId: String, deviceName: String, newStateOn: Boolean, reason: String = "Camp-App manuell") {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putBoolean("state_$deviceId", newStateOn)
            putString("reason_$deviceId", reason)
            putLong("reason_ts_$deviceId", System.currentTimeMillis())
        }
        val stateText = if (newStateOn) "Eingeschaltet (AN) | Grund: $reason" else "Ausgeschaltet (AUS) | Grund: $reason"
        AppLog.add(context, deviceName, stateText, ok = newStateOn)
    }
}