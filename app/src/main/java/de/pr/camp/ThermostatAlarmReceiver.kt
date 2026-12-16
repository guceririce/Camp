package de.pr.camp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

class ThermostatAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val enabled = CockpitConfigStore.load(context).thermostat.enabled
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED || intent?.action == "android.intent.action.QUICKBOOT_POWERON") {
            if (enabled) {
                ThermostatScheduler.schedule(context)
                AutomationEngine.scheduleTimeChecks(context)
            HomeFence.register(context)
            }
            return
        }
        val wm = WorkManager.getInstance(context)
        val immediate = OneTimeWorkRequestBuilder<ThermostatWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        wm.enqueueUniqueWork("thermostat_immediate_tick", ExistingWorkPolicy.REPLACE, immediate)
        if (enabled) {
            ThermostatScheduler.schedule(context)
        }
    }
}