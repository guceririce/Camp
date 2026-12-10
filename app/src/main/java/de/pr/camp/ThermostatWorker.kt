package de.pr.camp

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.ListenableWorker.Result as WorkResult
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Läuft alle 15 Minuten im Hintergrund, auch wenn die App geschlossen ist.
 * Unter dem Minimum wird "an" ausgelöst, ab dem Maximum "aus".
 * Jede ausgelöste Aktion wird protokolliert und als Benachrichtigung gemeldet.
 */
class ThermostatWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): WorkResult {
        val ctx = applicationContext
        val config = CockpitConfigStore.load(ctx)

        if (!config.thermostat.enabled) return WorkResult.success()
        if (!config.isTemperatureConfigured) return WorkResult.success()

        val messung = SwitchBotClient.fetchDeviceTemperature(
            token = config.switchBotToken,
            secret = config.switchBotSecret,
            deviceId = config.tempDeviceId,
            deviceName = config.tempDeviceName
        )
        if (messung.isFailure) {
            AppLog.add(ctx, "Automatik", "Temperatur nicht lesbar: ${messung.exceptionOrNull()?.message}", ok = false)
            return WorkResult.retry()
        }

        val reading = messung.getOrThrow()
        CockpitConfigStore.saveCachedTemperature(ctx, reading)

        val temp = reading.temperatureCelsius
        val slot = when {
            temp < config.thermostat.minTempCelsius -> ActionSlot.HEIDENFELD_ON
            temp >= config.thermostat.maxTempCelsius -> ActionSlot.HEIDENFELD_OFF
            else -> return WorkResult.success()
        }

        val binding = config.actions[slot] ?: return WorkResult.success()
        if (!binding.isConfigured) return WorkResult.success()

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
            else -> return WorkResult.success()
        }

        val tempText = String.format(Locale.GERMANY, "%.1f °C", temp)
        val meldung = ergebnis.fold(
            onSuccess = { "${slot.titleDe} bei $tempText: $it" },
            onFailure = { "${slot.titleDe} bei $tempText fehlgeschlagen: ${it.message}" }
        )
        AppLog.add(ctx, "Automatik", meldung, ok = ergebnis.isSuccess)
        AppNotifier.show(ctx, "Cockpit Automatik", meldung)

        return if (ergebnis.isSuccess) WorkResult.success() else WorkResult.retry()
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
