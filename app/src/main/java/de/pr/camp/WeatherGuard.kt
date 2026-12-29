package de.pr.camp

import android.content.Context
import androidx.core.content.edit

object WeatherGuard {
    private const val PREFS = "camp_weather_guard"
    private const val KEY_MAX_OUTDOOR = "max_outdoor_c"

    fun loadMaxOutdoorC(context: Context): Double? {
        val v = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat(KEY_MAX_OUTDOOR, -999f)
        return if (v <= -900f) null else v.toDouble()
    }

    fun saveMaxOutdoorC(context: Context, maxC: Double?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putFloat(KEY_MAX_OUTDOOR, maxC?.toFloat() ?: -999f)
        }
    }

    fun loadCachedOutdoorC(context: Context): Double? =
        CockpitConfigStore.loadCachedTemperature(context, "Hub 2")?.temperatureCelsius

    suspend fun fetchOutdoorTempC(context: Context, config: CockpitConfig): Double? =
        loadCachedOutdoorC(context)

    suspend fun isHeatingBlockedByWeather(context: Context, config: CockpitConfig): Pair<Boolean, String> {
        val limit = loadMaxOutdoorC(context) ?: return false to ""
        val sbTemp = loadCachedOutdoorC(context) ?: return false to ""
        return if (sbTemp >= limit) {
            true to "SwitchBot ${String.format("%.1f", sbTemp)} °C >= Sperr-Limit ${limit.toInt()} °C"
        } else {
            false to ""
        }
    }
}