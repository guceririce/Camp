package de.pr.camp

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.ListenableWorker.Result as WorkResult
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Prüft Zeitregeln und führt Geofence-Regeln aus. */
object AutomationEngine {
    private const val PREFS = "camp_engine"
    private const val WINDOW_MINUTES = 30

    /** Zeitregel fällig? Nur einmal pro Tag, innerhalb eines 30-Minuten-Fensters. */
    fun isDue(rule: Rule, now: ZonedDateTime, lastFired: LocalDate?): Boolean {
        if (!rule.enabled || rule.trigger != TriggerType.TIME) return false
        if (now.dayOfWeek !in rule.days) return false
        if (lastFired == now.toLocalDate()) return false
        val nowMin = now.hour * 60 + now.minute
        val startMin = rule.hour * 60 + rule.minute
        return nowMin in startMin until (startMin + WINDOW_MINUTES)
    }

    suspend fun checkTimeRules(context: Context) {
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        for (rule in RuleStore.load(context)) {
            val last = prefs.getString("last_${rule.id}", null)?.let { LocalDate.parse(it) }
            if (isDue(rule, now, last)) {
                prefs.edit().putString("last_${rule.id}", now.toLocalDate().toString()).apply()
                fire(context, rule)
            }
        }
    }

    /** Wird vom GeofenceReceiver aufgerufen, enter = true bei Ankunft. */
    suspend fun onGeofence(context: Context, enter: Boolean) {
        val wanted = if (enter) TriggerType.GEOFENCE_ENTER else TriggerType.GEOFENCE_EXIT
        val today = ZonedDateTime.now(ZoneId.systemDefault()).dayOfWeek
        for (rule in RuleStore.load(context)) {
            if (rule.enabled && rule.trigger == wanted && today in rule.days) {
                fire(context, rule)
            }
        }
    }

    suspend fun fire(context: Context, rule: Rule) {
        if (rule.actions.isEmpty()) return
        val ergebnisse = rule.actions.map { slot -> slot to ActionRunner.run(context, slot) }
        val text = ergebnisse.joinToString("; ") { (slot, r) ->
            r.fold(
                onSuccess = { "${slot.titleDe} ok" },
                onFailure = { "${slot.titleDe}: ${it.message}" }
            )
        }
        val ok = ergebnisse.all { it.second.isSuccess }
        AppLog.add(context, "Regel: ${rule.name}", text, ok)
        AppNotifier.show(context, rule.name, text)
    }

    /** Startet die Zeitprüfung alle 15 Minuten, auch wenn die App geschlossen ist. */
    fun scheduleTimeChecks(context: Context) {
        val anfrage = PeriodicWorkRequestBuilder<AutomationWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "automation_time_rules",
            ExistingPeriodicWorkPolicy.UPDATE,
            anfrage
        )
    }
}

class AutomationWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): WorkResult {
        AutomationEngine.checkTimeRules(applicationContext)
        return WorkResult.success()
    }
}

/** Zuhause-Bereich als Geofence (Radius z. B. 100 m). */
object HomeFence {
    private const val PREFS = "camp_home"
    const val REQUEST_ID = "home"

    fun save(context: Context, lat: Double, lon: Double, radiusMeters: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("lat", lat.toString())
            .putString("lon", lon.toString())
            .putFloat("radius", radiusMeters)
            .apply()
    }

    fun load(context: Context): Triple<Double, Double, Float>? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lat = prefs.getString("lat", null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString("lon", null)?.toDoubleOrNull() ?: return null
        return Triple(lat, lon, prefs.getFloat("radius", 100f))
    }

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

    /** Registriert den Geofence. Gibt false zurück, wenn Erlaubnis oder Koordinaten fehlen. */
    @SuppressLint("MissingPermission")
    fun register(context: Context): Boolean {
        if (!hasLocationPermission(context)) return false
        val (lat, lon, radius) = load(context) ?: return false

        val geofence = Geofence.Builder()
            .setRequestId(REQUEST_ID)
            .setCircularRegion(lat, lon, radius)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT)
            .build()

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(0)
            .addGeofence(geofence)
            .build()

        val intent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, GeofenceReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        LocationServices.getGeofencingClient(context).addGeofences(request, intent)
        return true
    }
}