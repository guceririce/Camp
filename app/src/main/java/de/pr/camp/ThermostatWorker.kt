package de.pr.camp

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import java.util.Calendar
import androidx.work.ListenableWorker.Result as WorkResult
import androidx.work.NetworkType
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.Locale
import java.util.concurrent.TimeUnit

class ThermostatWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): WorkResult {
        val ctx = applicationContext
        val config = CockpitConfigStore.load(ctx)

        if (!config.thermostat.enabled) return WorkResult.success()

        HomeFence.verifyByCurrentLocation(ctx)
        checkCookplateIdleProtection(ctx)
        val (mode, isManual) = CampModeStore.current(ctx)
        val modeBase = when (mode.name) { "HOME" -> "Zuhause"; "NIGHT" -> "Nacht"; else -> "Abwesend" }; val modeLabel = "$modeBase (${if (isManual) "Manuell" else "Auto"})" + " • " + (if (isManual) "Manuell" else "Auto")
        val lastSent = ThermostatStateStore.lastSentSlot(ctx)

        if (mode != CampMode.NIGHT) {
            if (lastSent == ActionSlot.HEIDENFELD_ON) {
                return sendSlot(
                    ctx = ctx,
                    config = config,
                    slot = ActionSlot.HEIDENFELD_OFF,
                    header = "Modus $modeLabel (nicht Night)"
                )
            }
            AppLog.add(ctx, "Thermostat", "Modus $modeLabel -> gesperrt, nichts gesendet", ok = true)
            return WorkResult.success()
        }

        if (!config.isTemperatureConfigured) return WorkResult.success()

        var messung = SwitchBotClient.fetchDeviceTemperature(
            token = config.switchBotToken,
            secret = config.switchBotSecret,
            deviceId = config.tempDeviceId,
            deviceName = config.tempDeviceName
        )
        var attempt = 1
        while (messung.isFailure && attempt < 3) {
            kotlinx.coroutines.delay(3500L)
            attempt++
            messung = SwitchBotClient.fetchDeviceTemperature(
                token = config.switchBotToken,
                secret = config.switchBotSecret,
                deviceId = config.tempDeviceId,
                deviceName = config.tempDeviceName
            )
        }
        if (messung.isFailure) {
            AppLog.add(
                ctx,
                "Thermostat",
                "$modeLabel · Messung fehlgeschlagen (kein DNS/Internet): ${messung.exceptionOrNull()?.message}",
                ok = false
            )
            return WorkResult.success()
        }

        val reading = messung.getOrThrow()
        CockpitConfigStore.saveCachedTemperature(ctx, reading)
        CampStatusWidget.updateAll(ctx)

        val temp = reading.temperatureCelsius
        val minT = config.thermostat.minTempCelsius
        val maxT = config.thermostat.maxTempCelsius
        val tempText = String.format(Locale.GERMANY, "%.1f °C", temp)
        val bandText = String.format(Locale.GERMANY, "%.1f–%.1f °C", minT, maxT)

        val slot = when {
            temp < minT -> ActionSlot.HEIDENFELD_ON
            temp >= maxT -> ActionSlot.HEIDENFELD_OFF
            else -> {
                AppLog.add(
                    ctx,
                    "Thermostat",
                    "$modeLabel · $tempText · Zielbereich $bandText – keine Aktion",
                    ok = true
                )
                return WorkResult.success()
            }
        }

        val stPrefs = ctx.getSharedPreferences("camp_thermostat_guard", android.content.Context.MODE_PRIVATE)
        val prevTemp = stPrefs.getFloat("prev_temp", Float.NaN)
        stPrefs.edit().putFloat("prev_temp", temp.toFloat()).apply()

        val hamaDev = MyDeviceStore.load(ctx).firstOrNull { it.name.contains("Hama", ignoreCase = true) }
        val hamaInitialStatus = if (hamaDev != null && config.isTuyaConfigured) {
            TuyaCloudClient.deviceStatus(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, hamaDev.id).getOrNull()
        } else null
        val hamaIsOff = hamaInitialStatus?.get(hamaDev?.switchCode ?: "switch_1")?.equals("false", ignoreCase = true) == true
        if (hamaDev != null && hamaIsOff && config.isTuyaConfigured) {
            val recover = TuyaCloudClient.switchDevice(
                region = config.tuyaRegion,
                clientId = config.tuyaClientId,
                secret = config.tuyaClientSecret,
                deviceId = hamaDev.id,
                code = hamaDev.switchCode,
                on = true
            )
            val recMsg = if (recover.isSuccess) "${hamaDev.name} war aus -> automatisch wieder eingeschaltet" else "${hamaDev.name} war aus -> Wiedereinschalten fehlgeschlagen"
            AppLog.add(ctx, "Thermostat", recMsg, ok = recover.isSuccess)
            AppNotifier.show(ctx, "Hama Plug Schutz", recMsg)
        }
        val hamaStatus = if (hamaDev != null && config.isTuyaConfigured) {
            TuyaCloudClient.deviceStatus(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, hamaDev.id).getOrNull()
        } else null
        val rawW = hamaStatus?.get("cur_power")?.toDoubleOrNull()
            ?: hamaStatus?.get("power")?.toDoubleOrNull()
            ?: hamaStatus?.get("active_power")?.toDoubleOrNull()
        val hamaWatts = rawW?.let { if (it > 3500.0) it / 10.0 else it }

        val tempNotFalling = !prevTemp.isNaN() && temp >= (prevTemp - 0.1)

        if (slot == ActionSlot.HEIDENFELD_ON) {
            val alreadyHeating = if (hamaWatts != null) (hamaWatts > 300.0) else (lastSent == ActionSlot.HEIDENFELD_ON && tempNotFalling)
            if (alreadyHeating) {
                val info = if (hamaWatts != null && hamaWatts > 300.0) "${hamaWatts.toInt()} W aktiv" else "$tempText stabil/steigend"
                AppLog.add(ctx, "Thermostat", "$modeLabel · Heizung läuft bereits ($info) – kein Schaltbefehl", ok = true)
                return WorkResult.success()
            }
        }

        if (slot == ActionSlot.HEIDENFELD_OFF) {
            val alreadyOff = (hamaWatts != null && hamaWatts < 200.0) || (hamaWatts == null && lastSent == ActionSlot.HEIDENFELD_OFF && temp < maxT + 0.5)
            if (alreadyOff) {
                val info = if (hamaWatts != null) "${hamaWatts.toInt()} W" else "$tempText"
                AppLog.add(ctx, "Thermostat", "$modeLabel · Heizung ist bereits aus ($info)", ok = true)
                return WorkResult.success()
            }
        }

        val headerText = if (slot == ActionSlot.HEIDENFELD_ON) "$modeLabel · $tempText · Zielbereich $bandText → Heizung eingeschaltet" else "$modeLabel · $tempText · Zielbereich $bandText → Heizung ausgeschaltet"
        return sendSlot(
            ctx = ctx,
            config = config,
            slot = slot,
            header = headerText
        )
    }

    private suspend fun sendSlot(
        ctx: Context,
        config: CockpitConfig,
        slot: ActionSlot,
        header: String
    ): WorkResult {
        val binding = config.actions[slot]
        if (binding == null || !binding.isConfigured) {
            AppLog.add(ctx, "Thermostat", "$header -> ${slot.name} nicht belegt", ok = false)
            return WorkResult.success()
        }

        val ergebnis: kotlin.Result<String> = when (binding.type) {
            ActionTargetType.SMARTLIFE_CLOUD_SCENE -> TuyaCloudClient.triggerScene(
                region = config.tuyaRegion,
                clientId = config.tuyaClientId,
                secret = config.tuyaClientSecret,
                homeId = config.tuyaHomeId,
                sceneId = binding.target,
                isV2Rule = binding.commandOrMethod == "v2"
            )
            ActionTargetType.SWITCHBOT_IR,
            ActionTargetType.SWITCHBOT_DEVICE -> SwitchBotClient.sendDeviceCommand(
                token = config.switchBotToken,
                secret = config.switchBotSecret,
                deviceId = binding.target,
                command = binding.commandOrMethod.ifBlank { slot.defaultCommand },
                commandType = "command"
            )
            else -> {
                AppLog.add(ctx, "Thermostat", "$header -> Typ ${binding.type.name} übersprungen", ok = false)
                return WorkResult.success()
            }
        }

        val ziel = binding.label.ifBlank { binding.target }
        val meldung = ergebnis.fold(
            onSuccess = {
                ThermostatStateStore.saveLastSentSlot(ctx, slot)
                "$header"
            },
            onFailure = {
                "$header · Fehler: ${it.message}"
            }
        )
        AppLog.add(ctx, "Thermostat", meldung, ok = ergebnis.isSuccess)
        AppNotifier.show(ctx, "Thermostat", meldung)

        return if (ergebnis.isSuccess) WorkResult.success() else WorkResult.retry()
    }
}

object ThermostatStateStore {
    private const val PREFS = "camp_thermostat_state"
    private const val KEY_LAST_SLOT = "last_slot"

    fun lastSentSlot(context: Context): ActionSlot? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_SLOT, null) ?: return null
        return runCatching { ActionSlot.valueOf(raw) }.getOrNull()
    }

    fun saveLastSentSlot(context: Context, slot: ActionSlot) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY_LAST_SLOT, slot.name)
        }
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            remove(KEY_LAST_SLOT)
        }
    }
}

object ThermostatScheduler {
    private const val JOB_NAME = "thermostat_background_exact"
    private const val REQ_CODE = 4415

    fun nextQuarterHourMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val min = cal.get(Calendar.MINUTE)
        val nextQuarterMin = ((min / 15) + 1) * 15
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (nextQuarterMin >= 60) {
            cal.add(Calendar.HOUR_OF_DAY, 1)
            cal.set(Calendar.MINUTE, 0)
        } else {
            cal.set(Calendar.MINUTE, nextQuarterMin)
        }
        return cal.timeInMillis
    }

    fun millisUntilNextQuarterHour(nowMillis: Long = System.currentTimeMillis()): Long =
        (nextQuarterHourMillis(nowMillis) - nowMillis).coerceAtLeast(5_000L)

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ThermostatAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork("thermostat_background")
        val triggerAt = nextQuarterHourMillis()
        val delayMs = (triggerAt - System.currentTimeMillis()).coerceAtLeast(5_000L)

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }

        val anfrage = OneTimeWorkRequestBuilder<ThermostatWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        wm.enqueueUniqueWork(JOB_NAME, ExistingWorkPolicy.REPLACE, anfrage)
    }

    fun cancel(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork("thermostat_background")
        wm.cancelUniqueWork(JOB_NAME)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(context))
    }
}