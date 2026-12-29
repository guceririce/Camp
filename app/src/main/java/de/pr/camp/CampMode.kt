package de.pr.camp

import android.content.Context
import androidx.core.content.edit
import java.time.ZonedDateTime

enum class CampMode(val labelDe: String, val labelEn: String, val labelTr: String, val labelRu: String) {
    HOME("Zuhause", "Home", "Evde", "Дома"),
    AWAY("Abwesend", "Away", "Dışarıda", "Нет дома"),
    NIGHT("Nacht", "Night", "Gece", "Ночь");

    fun labelFor(lang: String): String = when (lang) {
        "en" -> labelEn
        "tr" -> labelTr
        "ru" -> labelRu
        else -> labelDe
    }

    fun next(): CampMode = when (this) {
        HOME -> AWAY
        AWAY -> NIGHT
        NIGHT -> HOME
    }
}

data class NightWindow(
    val startHour: Int = 22,
    val startMinute: Int = 0,
    val endHour: Int = 6,
    val endMinute: Int = 0
) {
    fun contains(hour: Int, minute: Int): Boolean {
        val now = hour * 60 + minute
        val start = startHour * 60 + startMinute
        val end = endHour * 60 + endMinute
        return when {
            start == end -> true
            start < end -> now in start until end
            else -> now >= start || now < end
        }
    }
}

object CampModeStore {
    private const val PREFS = "camp_mode"
    private const val KEY_AT_HOME = "at_home"
    private const val KEY_MANUAL = "manual_mode"
    private const val KEY_MANUAL_UNTIL = "manual_until_ms"
    private const val MANUAL_TIMEOUT_MS = 6L * 60L * 60L * 1000L
    private const val KEY_START_H = "night_start_h"
    private const val KEY_START_M = "night_start_m"
    private const val KEY_END_H = "night_end_h"
    private const val KEY_END_M = "night_end_m"

    fun setAtHome(context: Context, atHome: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_AT_HOME, atHome)
            remove(KEY_MANUAL)
            remove(KEY_MANUAL_UNTIL)
        }
    }

    fun setManual(context: Context, mode: CampMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY_MANUAL, mode.name)
            putLong(KEY_MANUAL_UNTIL, System.currentTimeMillis() + MANUAL_TIMEOUT_MS)
        }
    }

    fun clearManual(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            remove(KEY_MANUAL)
            remove(KEY_MANUAL_UNTIL)
        }
    }

    fun loadNightWindow(context: Context): NightWindow {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return NightWindow(
            startHour = prefs.getInt(KEY_START_H, 22).coerceIn(0, 23),
            startMinute = prefs.getInt(KEY_START_M, 0).coerceIn(0, 59),
            endHour = prefs.getInt(KEY_END_H, 6).coerceIn(0, 23),
            endMinute = prefs.getInt(KEY_END_M, 0).coerceIn(0, 59)
        )
    }

    fun saveNightWindow(context: Context, window: NightWindow) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putInt(KEY_START_H, window.startHour.coerceIn(0, 23))
            putInt(KEY_START_M, window.startMinute.coerceIn(0, 59))
            putInt(KEY_END_H, window.endHour.coerceIn(0, 23))
            putInt(KEY_END_M, window.endMinute.coerceIn(0, 59))
        }
    }

    fun current(
        context: Context,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Pair<CampMode, Boolean> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val manualName = prefs.getString(KEY_MANUAL, null)
        if (manualName != null) {
            val manual = runCatching { CampMode.valueOf(manualName) }.getOrNull()
            if (manual != null) return manual to true
        }
        val atHome = prefs.getBoolean(KEY_AT_HOME, true)
        val window = loadNightWindow(context)
        val auto = when {
            !atHome -> CampMode.AWAY
            window.contains(now.hour, now.minute) -> CampMode.NIGHT
            else -> CampMode.HOME
        }
        return auto to false
    }
}
