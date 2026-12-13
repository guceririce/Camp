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
        val wm = WorkManager.getInstance(context)
        val immediate = OneTimeWorkRequestBuilder<ThermostatWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        wm.enqueueUniqueWork("thermostat_immediate_tick", ExistingWorkPolicy.REPLACE, immediate)
        if (CockpitConfigStore.load(context).thermostat.enabled) {
            ThermostatScheduler.schedule(context)
        }
    }
}