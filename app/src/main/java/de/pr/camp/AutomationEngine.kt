package de.pr.camp

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker.Result as WorkResult
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

object AutomationEngine {
    private const val PREFS = "camp_engine"
    private const val WINDOW_MINUTES = 30

    fun inDateRange(rule: Rule, date: LocalDate): Boolean {
        val from = rule.startDate.trim().takeIf { it.isNotEmpty() }
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val to = rule.endDate.trim().takeIf { it.isNotEmpty() }
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (from != null && date.isBefore(from)) return false
        if (to != null && date.isAfter(to)) return false
        return true
    }

    fun isDue(
        rule: Rule,
        now: ZonedDateTime,
        lastFired: LocalDate?,
        lat: Double = 52.42,
        lon: Double = 13.82
    ): Boolean {
        if (!rule.enabled) return false
        if (now.dayOfWeek !in rule.days) return false
        if (!AutomationEngine.inDateRange(rule, now.toLocalDate())) return false
        if (lastFired == now.toLocalDate()) return false

        val startMin = scheduledMinuteOfDay(rule, now, lat, lon) ?: return false
        val nowMin = now.hour * 60 + now.minute
        return nowMin in startMin until (startMin + WINDOW_MINUTES)
    }

    fun isEndDue(rule: Rule, now: ZonedDateTime, lastEnded: LocalDate?): Boolean {
        val eh = rule.endHour ?: return false
        val em = rule.endMinute ?: return false
        if (!rule.enabled || rule.deviceActions.isEmpty()) return false
        if (now.dayOfWeek !in rule.days) return false
        if (!AutomationEngine.inDateRange(rule, now.toLocalDate())) return false
        if (lastEnded == now.toLocalDate()) return false

        val endMin = eh * 60 + em
        val nowMin = now.hour * 60 + now.minute
        return nowMin in endMin until (endMin + WINDOW_MINUTES)
    }

    fun scheduledMinuteOfDay(
        rule: Rule,
        now: ZonedDateTime,
        lat: Double,
        lon: Double
    ): Int? {
        val base = when (rule.trigger) {
            TriggerType.TIME -> rule.hour * 60 + rule.minute
            TriggerType.SUNRISE -> SunCalc.minuteOfDay(now, lat, lon, sunrise = true) ?: return null
            TriggerType.SUNSET -> SunCalc.minuteOfDay(now, lat, lon, sunrise = false) ?: return null
            TriggerType.GEOFENCE_ENTER, TriggerType.GEOFENCE_EXIT -> return null
        }
        val offset = if (rule.trigger == TriggerType.TIME) 0 else rule.sunOffsetMinutes
        return (base + offset).coerceIn(0, 23 * 60 + 59)
    }

    suspend fun checkTimeRules(context: Context) {
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val home = HomeFence.load(context)
        val lat = home?.first ?: 52.42
        val lon = home?.second ?: 13.82

        for (rule in RuleStore.load(context)) {
            val last = prefs.getString("last_${rule.id}", null)?.let { LocalDate.parse(it) }
            if (isDue(rule, now, last, lat, lon)) {
                val failReason = checkRuleConditions(context, rule, now, lat, lon)
                if (failReason != null) {
                    AppLog.add(context, "Regel", "${rule.name}: Bedingung ($failReason) nicht erfüllt – übersprungen", ok = true)
                    continue
                }
                val ok = fire(context, rule)
                if (ok) {
                    prefs.edit { putString("last_${rule.id}", now.toLocalDate().toString()) }
                }
            }
            val lastEnd = prefs.getString("end_${rule.id}", null)?.let { LocalDate.parse(it) }
            if (isEndDue(rule, now, lastEnd)) {
                prefs.edit { putString("end_${rule.id}", now.toLocalDate().toString()) }
                fireEnd(context, rule)
            }
        }
    }

    suspend fun checkRuleConditions(
        context: Context,
        rule: Rule,
        now: ZonedDateTime,
        lat: Double,
        lon: Double
    ): String? {
        val nowMin = now.hour * 60 + now.minute
        val sunriseMin = SunCalc.minuteOfDay(now, lat, lon, sunrise = true) ?: (6 * 60)
        val sunsetMin = SunCalc.minuteOfDay(now, lat, lon, sunrise = false) ?: (18 * 60)

        if (rule.conditionSunset && !rule.conditionSunrise) {
            val effSunset = (sunsetMin + rule.sunOffsetMinutes).coerceIn(0, 23 * 60 + 59)
            if (!(nowMin >= effSunset || nowMin < sunriseMin)) {
                return "Sonnenstand (vor Sonnenuntergang)"
            }
        } else if (rule.conditionSunrise && !rule.conditionSunset) {
            val effSunrise = (sunriseMin + rule.sunOffsetMinutes).coerceIn(0, 23 * 60 + 59)
            if (nowMin !in effSunrise until sunsetMin) {
                return "Sonnenstand (nicht tagsüber)"
            }
        }

        if (rule.conditionAtHome) {
            val (mode, _) = CampModeStore.current(context, now)
            if (mode == CampMode.AWAY) {
                return "Nur Zuhause (aktuell Abwesend)"
            }
        }

        if (rule.conditionTempCold) {
            val cfg = CockpitConfigStore.load(context)
            if (cfg.isTemperatureConfigured) {
                val reading = SwitchBotClient.fetchDeviceTemperature(
                    token = cfg.switchBotToken,
                    secret = cfg.switchBotSecret,
                    deviceId = cfg.tempDeviceId,
                    deviceName = cfg.tempDeviceName
                ).getOrNull() ?: CockpitConfigStore.loadCachedTemperature(context, cfg.tempDeviceName)
                if (reading != null && reading.temperatureCelsius >= 15.0) {
                    return "Temperatur (${String.format(java.util.Locale.GERMANY, "%.1f °C", reading.temperatureCelsius)} >= 15,0 °C)"
                }
            }
        }
        return null
    }

    suspend fun onGeofence(context: Context, enter: Boolean) {
        context.getSharedPreferences("camp_home", Context.MODE_PRIVATE).edit { putBoolean("last_inside", enter) }
        AppLog.add(context, "Geofence", if (enter) "Zuhause betreten (Ankunft)" else "Zuhause verlassen (Abfahrt)", ok = true)
        CampModeStore.setAtHome(context, enter)
        val wanted = if (enter) TriggerType.GEOFENCE_ENTER else TriggerType.GEOFENCE_EXIT
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val home = HomeFence.load(context)
        val lat = home?.first ?: 52.42
        val lon = home?.second ?: 13.82

        for (rule in RuleStore.load(context)) {
            if (!rule.enabled || rule.trigger != wanted) continue
            if (wanted == TriggerType.GEOFENCE_EXIT && rule.exitDistanceMeters != null) continue
            if (now.dayOfWeek !in rule.days || !AutomationEngine.inDateRange(rule, now.toLocalDate())) continue

            val failReason = checkRuleConditions(context, rule, now, lat, lon)
            if (failReason != null) {
                AppLog.add(context, "Regel", "${rule.name}: Bedingung ($failReason) nicht erfüllt – übersprungen", ok = true)
                continue
            }
            fire(context, rule)
        }
    }
    suspend fun fire(context: Context, rule: Rule): Boolean {
        if (rule.actions.isEmpty() && rule.deviceActions.isEmpty()) return true
        val cfg = CockpitConfigStore.load(context)
        val results = mutableListOf<Pair<String, Result<String>>>()

        rule.actions.forEach { slot ->
            results += slot.titleDe to ActionRunner.run(context, slot)
        }

        rule.deviceActions.forEach { dev ->
            val lang = AppSettings.language(context); val st = if (dev.turnOn) translateText(lang,"eingeschaltet","turned on","a\u00e7\u0131ld\u0131","\u0432\u043a\u043b\u044e\u0447\u0435\u043d\u043e") else translateText(lang,"ausgeschaltet","turned off","kapat\u0131ld\u0131","\u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u043e"); val label = "${dev.deviceName} $st"
            val res = if (!cfg.isTuyaConfigured) {
                Result.failure(IllegalStateException("Tuya Cloud fehlt"))
            } else {
                TuyaCloudClient.switchDevice(
                    region = cfg.tuyaRegion,
                    clientId = cfg.tuyaClientId,
                    secret = cfg.tuyaClientSecret,
                    deviceId = dev.deviceId,
                    code = dev.switchCode,
                    on = dev.turnOn
                )
            }
            results += label to res
        }

        val text = results.joinToString(" \u00b7 ") { (label, r) ->
            r.fold(
                onSuccess = { label },
                onFailure = { "$label: ${it.message}" }
            )
        }
        val ok = results.all { it.second.isSuccess }
        AppLog.add(context, "Regel: ${rule.name}", text, ok)
        AppNotifier.show(context, rule.name, text)
        return ok
    }

    suspend fun fireEnd(context: Context, rule: Rule) {
        val cfg = CockpitConfigStore.load(context)
        if (!cfg.isTuyaConfigured || rule.deviceActions.isEmpty()) return
        val results = rule.deviceActions.map { dev ->
            val targetOn = !dev.turnOn
            val lang = AppSettings.language(context); val st = if (targetOn) translateText(lang,"eingeschaltet","turned on","a\u00e7\u0131ld\u0131","\u0432\u043a\u043b\u044e\u0447\u0435\u043d\u043e") else translateText(lang,"ausgeschaltet","turned off","kapat\u0131ld\u0131","\u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u043e"); val label = "${dev.deviceName} $st"
            val res = TuyaCloudClient.switchDevice(
                region = cfg.tuyaRegion,
                clientId = cfg.tuyaClientId,
                secret = cfg.tuyaClientSecret,
                deviceId = dev.deviceId,
                code = dev.switchCode,
                on = targetOn
            )
            label to res
        }
        val text = results.joinToString(" \u00b7 ") { (label, r) ->
            r.fold(onSuccess = { label }, onFailure = { "$label: ${it.message}" })
        }
        AppLog.add(context, "Ende: ${rule.name}", text, results.all { it.second.isSuccess })
        AppNotifier.show(context, "${rule.name} (Ende)", text)
    }

    fun scheduleTimeChecks(context: Context) {
        val request = PeriodicWorkRequestBuilder<AutomationWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "automation_time_rules",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}

object SunCalc {
    fun minuteOfDay(now: ZonedDateTime, lat: Double, lon: Double, sunrise: Boolean): Int? {
        val day = now.dayOfYear.toDouble()
        val lngHour = lon / 15.0
        val t = day + ((if (sunrise) 6.0 else 18.0) - lngHour) / 24.0
        val m = 0.9856 * t - 3.289
        var l = m + 1.916 * sin(Math.toRadians(m)) + 0.020 * sin(Math.toRadians(2 * m)) + 282.634
        l = ((l % 360.0) + 360.0) % 360.0

        var ra = Math.toDegrees(kotlin.math.atan(0.91764 * tan(Math.toRadians(l))))
        ra = ((ra % 360.0) + 360.0) % 360.0
        val lQuad = floor(l / 90.0) * 90.0
        val raQuad = floor(ra / 90.0) * 90.0
        ra = (ra + (lQuad - raQuad)) / 15.0

        val sinDec = 0.39782 * sin(Math.toRadians(l))
        val cosDec = cos(kotlin.math.asin(sinDec))
        val cosH = (cos(Math.toRadians(90.833)) - sinDec * sin(Math.toRadians(lat))) /
                (cosDec * cos(Math.toRadians(lat)))
        if (cosH !in -1.0..1.0) return null

        val hDeg = Math.toDegrees(acos(cosH))
        val h = (if (sunrise) 360.0 - hDeg else hDeg) / 15.0
        val localT = h + ra - 0.06571 * t - 6.622
        val utcHours = ((localT - lngHour) % 24.0 + 24.0) % 24.0
        val offsetHours = now.offset.totalSeconds / 3600.0
        val localHours = ((utcHours + offsetHours) % 24.0 + 24.0) % 24.0
        return (localHours * 60.0).toInt().coerceIn(0, 23 * 60 + 59)
    }
}

class AutomationWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): WorkResult {
        AutomationEngine.checkTimeRules(applicationContext)
        checkPowerMeterAlert(applicationContext)
        checkCookplateIdleProtection(applicationContext)
        return WorkResult.success()
    }
}

object HomeFence {
    private const val PREFS = "camp_home"
    const val REQUEST_ID = "home"

    fun save(context: Context, lat: Double, lon: Double, radiusMeters: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString("lat", lat.toString())
            putString("lon", lon.toString())
            putFloat("radius", radiusMeters)
        }
    }

    fun load(context: Context): Triple<Double, Double, Float>? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lat = prefs.getString("lat", null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString("lon", null)?.toDoubleOrNull() ?: return null
        return Triple(lat, lon, prefs.getFloat("radius", 200f))
    }
    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
    @SuppressLint("MissingPermission")
    fun register(context: Context): Boolean {
        if (!hasLocationPermission(context)) return false
        val (lat, lon, radius) = load(context) ?: return false
        val maxRuleExit = RuleStore.load(context)
            .asSequence()
            .filter { it.enabled && it.trigger == TriggerType.GEOFENCE_EXIT }
            .mapNotNull { it.exitDistanceMeters?.toFloat() }
            .maxOrNull() ?: 0f
        val effectiveRadius = maxOf(radius, maxRuleExit).coerceIn(50f, 10000f)
        val geofence = Geofence.Builder()
            .setRequestId(REQUEST_ID)
            .setCircularRegion(lat, lon, effectiveRadius)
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

    @SuppressLint("MissingPermission")
    suspend fun verifyByCurrentLocation(context: Context) {
        if (!hasLocationPermission(context)) return
        val (lat, lon, radius) = load(context) ?: return
        val loc = kotlinx.coroutines.suspendCancellableCoroutine<android.location.Location?> { cont ->
            LocationServices.getFusedLocationProviderClient(context).lastLocation
                .addOnSuccessListener { cont.resume(it) {} }
                .addOnFailureListener { cont.resume(null) {} }
        } ?: return
        val results = FloatArray(1)
        android.location.Location.distanceBetween(loc.latitude, loc.longitude, lat, lon, results)
        val dist = results[0]
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val hasLast = prefs.contains("last_inside")
        val wasInside = prefs.getBoolean("last_inside", true)
        val isInside = dist <= (radius + 35f)
        val exitPrefs = context.getSharedPreferences("camp_exit_dist_fired", Context.MODE_PRIVATE)
        for (rule in RuleStore.load(context)) {
            val targetMeters = rule.exitDistanceMeters ?: continue
            if (!rule.enabled || rule.trigger != TriggerType.GEOFENCE_EXIT) continue
            val key = "fired_${rule.id}"
            val alreadyFired = exitPrefs.getBoolean(key, false)
            val resetMeters = (targetMeters - 25f).coerceAtLeast(10f)
            if (dist < resetMeters) {
                if (alreadyFired) exitPrefs.edit { putBoolean(key, false) }
            } else if (dist >= targetMeters && !alreadyFired) {
                val now = ZonedDateTime.now(ZoneId.systemDefault())
                if (now.dayOfWeek in rule.days && AutomationEngine.inDateRange(rule, now.toLocalDate())) {
                    exitPrefs.edit { putBoolean(key, true) }
                    AppLog.add(context, "Geofence", "Distanz ${dist.toInt()}m >= ${targetMeters}m (${rule.name})")
                    AutomationEngine.fire(context, rule)
                }
            }
        }

        if (!hasLast) {
            prefs.edit { putBoolean("last_inside", isInside) }
        } else if (isInside != wasInside) {
            AutomationEngine.onGeofence(context, isInside)
        }
    }
}
suspend fun checkCookplateIdleProtection(context: Context) {
    val config = CockpitConfigStore.load(context)
    if (!config.isTuyaConfigured) return
    val cookDev = MyDeviceStore.load(context).firstOrNull { it.name.equals("Cookplate", ignoreCase = true) }
    val devId = cookDev?.id ?: "bfe8d50fb74c9563627sos"
    val switchCode = cookDev?.switchCode ?: "switch_1"

    val statusMap = TuyaCloudClient.deviceStatus(
        region = config.tuyaRegion,
        clientId = config.tuyaClientId,
        secret = config.tuyaClientSecret,
        deviceId = devId
    ).getOrNull() ?: return

    val isOn = (statusMap[switchCode] as? Boolean) ?: false
    val prefs = context.getSharedPreferences("camp_cookplate_guard", Context.MODE_PRIVATE)
    if (!isOn) {
        if (prefs.contains("idle_since")) prefs.edit { remove("idle_since") }
        return
    }

    val powerEntry = statusMap.entries.firstOrNull { (k, v) ->
        v is Number && (k.contains("power", ignoreCase = true) || k.equals("va_power", ignoreCase = true))
    }
    var powerW: Double? = (powerEntry?.value as? Number)?.toDouble()
    if (powerW != null && powerEntry != null) {
        val specs = TuyaCloudClient.deviceSpecs(
            region = config.tuyaRegion,
            clientId = config.tuyaClientId,
            secret = config.tuyaClientSecret,
            deviceId = devId
        ).getOrNull().orEmpty()
        val scale = (specs[powerEntry.key] as? Number)?.toInt() ?: 1
        repeat(scale) { powerW = powerW!! / 10.0 }
        if (scale == 0 && powerW!! > 5000.0) powerW = powerW!! / 10.0
    }

    val now = System.currentTimeMillis()
    val isIdle = (powerW == null) || (powerW!! < 25.0)
    if (isIdle) {
        val idleSince = prefs.getLong("idle_since", 0L)
        if (idleSince == 0L) {
            prefs.edit { putLong("idle_since", now) }
            val wInfo = if (powerW != null) "${powerW!!.toInt()} W" else "kein Verbrauch"
            AppLog.add(context, "Kochplatte", "Cookplate · Leerlauf erkannt ($wInfo) – Auto-Aus in 10 Min.", ok = true)
        } else if (now - idleSince >= 10 * 60 * 1000L) {
            val res = TuyaCloudClient.switchDevice(
                region = config.tuyaRegion,
                clientId = config.tuyaClientId,
                secret = config.tuyaClientSecret,
                deviceId = devId,
                code = switchCode,
                on = false
            )
            if (res.isSuccess) {
                prefs.edit { remove("idle_since") }
                val wInfo = if (powerW != null) "${powerW!!.toInt()} W < 25 W" else "10 Min. Timer"
                val msg = "Cookplate · über 10 Min. Leerlauf ($wInfo) → Automatisch ausgeschaltet"
                AppLog.add(context, "Kochplatte", msg, ok = true)
                AppNotifier.show(context, "Kochplatten-Schutz", msg)
            }
        }
    } else {
        if (prefs.contains("idle_since")) prefs.edit { remove("idle_since") }
    }
}
private suspend fun checkPowerMeterAlert(context: Context) {
    val meterId = PowerMeterStore.load(context).trim()
    if (meterId.isBlank()) return
    val config = CockpitConfigStore.load(context)
    if (!config.isTuyaConfigured) return
    val statusMap = TuyaCloudClient.deviceStatus(
        region = config.tuyaRegion,
        clientId = config.tuyaClientId,
        secret = config.tuyaClientSecret,
        deviceId = meterId
    ).getOrNull() ?: return
    val specs = TuyaCloudClient.deviceSpecs(
        region = config.tuyaRegion,
        clientId = config.tuyaClientId,
        secret = config.tuyaClientSecret,
        deviceId = meterId
    ).getOrNull() ?: emptyMap()
    fun readWatts(keys: List<String>): Double? {
        val entry = keys.firstNotNullOfOrNull { k ->
            statusMap.entries.firstOrNull { it.key.equals(k, ignoreCase = true) }
        } ?: statusMap.entries.firstOrNull { e ->
            keys.any { k -> e.key.contains(k, ignoreCase = true) }
        } ?: return null
        val num = entry.value.toDoubleOrNull() ?: return null
        return if ("warn" in entry.key.lowercase()) {
            num
        } else {
            val scale = specs[entry.key]?.scale ?: 1
            num / 10.0.pow(scale)
        }
    }
    readWatts(listOf("totalenergy1", "total_energy1", "total_forward_energy", "add_ele"))?.let { EnergyHistoryStore.record(context, it) }; val powerW = readWatts(listOf("cur_power", "power", "active_power")) ?: return
    val warnW = PowerMeterStore.loadCustomWarnWatts(context) ?: readWatts(listOf("warn_power", "warnpower", "alarm_power")) ?: 500.0
    val prefs = context.getSharedPreferences("camp_power_alert_bg", Context.MODE_PRIVATE)
    val alreadySent = prefs.getBoolean("sent", false)
    if (powerW > warnW && !alreadySent) {
        prefs.edit { putBoolean("sent", true) }
        val plugs = inspectActivePlugs(context, config); val extra = if (plugs.isNotBlank()) " | $plugs" else ""; val msg = "WLAN-Stromzähler: ${powerW.toInt()} W > Limit ${warnW.toInt()} W$extra"
        AppLog.add(context, "Stromzähler", msg, ok = false)
        AppNotifier.show(context, "Stromwarnung", msg)
    } else if (powerW < (warnW - 20.0).coerceAtLeast(0.0) && alreadySent) {
        prefs.edit { putBoolean("sent", false) }
    }
}
