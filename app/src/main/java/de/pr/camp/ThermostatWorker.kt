package de.pr.camp

import android.content.Context
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker.Result as WorkResult
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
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

        val (mode, isManual) = CampModeStore.current(ctx)
        val modeTag = "${mode.name}/${if (isManual) "manuell" else "auto"}"
        val lastSent = ThermostatStateStore.lastSentSlot(ctx)

        if (mode != CampMode.NIGHT) {
            if (lastSent == ActionSlot.HEIDENFELD_ON) {
                return sendSlot(
                    ctx = ctx,
                    config = config,
                    slot = ActionSlot.HEIDENFELD_OFF,
                    header = "Modus $modeTag (nicht Night)"
                )
            }
            AppLog.add(ctx, "Thermostat", "Modus $modeTag -> gesperrt, nichts gesendet", ok = true)
            return WorkResult.success()
        }

        if (!config.isTemperatureConfigured) return WorkResult.success()

        val messung = SwitchBotClient.fetchDeviceTemperature(
            token = config.switchBotToken,
            secret = config.switchBotSecret,
            deviceId = config.tempDeviceId,
            deviceName = config.tempDeviceName
        )
        if (messung.isFailure) {
            AppLog.add(
                ctx,
                "Thermostat",
                "Modus $modeTag -> Messung fehlgeschlagen: ${messung.exceptionOrNull()?.message}",
                ok = false
            )
            return WorkResult.retry()
        }

        val reading = messung.getOrThrow()
        CockpitConfigStore.saveCachedTemperature(ctx, reading)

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
                    "Modus $modeTag | $tempText (Ziel $bandText) -> Halteband, nichts gesendet",
                    ok = true
                )
                return WorkResult.success()
            }
        }

        if (lastSent == slot) {
            AppLog.add(
                ctx,
                "Thermostat",
                "Modus $modeTag | $tempText (Ziel $bandText) -> ${slot.name} bereits gesendet, blockiert",
                ok = true
            )
            return WorkResult.success()
        }

        val grund = if (slot == ActionSlot.HEIDENFELD_ON) "unter $minT °C" else "ab $maxT °C"
        return sendSlot(
            ctx = ctx,
            config = config,
            slot = slot,
            header = "Modus $modeTag | $tempText ($grund, Ziel $bandText)"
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
                "$header -> ${slot.name} [$ziel] OK"
            },
            onFailure = {
                "$header -> ${slot.name} [$ziel] FEHLER: ${it.message}"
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
    private const val JOB_NAME = "thermostat_background"

    fun schedule(context: Context) {
        val anfrage = PeriodicWorkRequestBuilder<ThermostatWorker>(15, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            JOB_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            anfrage
        )
    }
}
