package de.pr.camp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Empfängt Ankunft und Abfahrt vom Zuhause-Bereich. */
class GeofenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return

        val enter = event.geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER
        val exit = event.geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT
        if (!enter && !exit) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AutomationEngine.onGeofence(context.applicationContext, enter)
            } finally {
                pending.finish()
            }
        }
    }
}