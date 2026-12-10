package de.pr.camp

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Einstellungen der App: Sprache und Design. */
object AppSettings {
    private const val PREFS = "camp_app_settings"

    fun language(context: Context): String =
        prefs(context).getString("lang", "de") ?: "de"

    fun setLanguage(context: Context, lang: String) {
        prefs(context).edit().putString("lang", lang).apply()
    }

    /** "system", "light" oder "dark" */
    fun themeMode(context: Context): String =
        prefs(context).getString("theme", "system") ?: "system"

    fun setThemeMode(context: Context, mode: String) {
        prefs(context).edit().putString("theme", mode).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Aktuelle Sprache der Oberfläche: "de" oder "en". */
val LocalAppLang = staticCompositionLocalOf { "de" }

/** Gibt den Text in der aktuellen Sprache zurück. Nur in Composable-Funktionen verwenden. */
@Composable
fun tr(de: String, en: String): String = if (LocalAppLang.current == "en") en else de
