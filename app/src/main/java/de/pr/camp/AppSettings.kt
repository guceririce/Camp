package de.pr.camp

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

object AppSettings {
    private const val PREFS = "camp_app_settings"
    fun language(context: Context): String = prefs(context).getString("lang", "de") ?: "de"
    fun setLanguage(context: Context, lang: String) { prefs(context).edit().putString("lang", lang).apply() }
    fun themeMode(context: Context): String = prefs(context).getString("theme", "system") ?: "system"
    fun setThemeMode(context: Context, mode: String) { prefs(context).edit().putString("theme", mode).apply() }
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

val LocalAppLang = staticCompositionLocalOf { "de" }

private val dictTr: Map<String, String> = mapOf(
    "Zur\u00fcck" to "Geri", "Einstellungen" to "Ayarlar", "Sprache" to "Dil", "Design" to "Tema",
    "System" to "Sistem", "Hell" to "A\u00e7\u0131k", "Dunkel" to "Koyu", "Wohnwagen" to "Karavan",
    "Start" to "Ana Sayfa", "Ger\u00e4te" to "Cihazlar", "Routinen" to "Rutinler", "Men\u00fc" to "Men\u00fc",
    "Favoriten" to "Favoriler", "Wohnraum & Klima" to "Ya\u015fam Alan\u0131 ve \u0130klim",
    "Kameras & WiseMirror" to "Kameralar ve WiseMirror", "Smart-Home-Apps" to "Ak\u0131ll\u0131 Ev Uygulamalar\u0131",
    "Einrichten" to "Kurulum", "An" to "A\u00e7\u0131k", "Aus" to "Kapal\u0131", "Manuell" to "Manuel",
    "Regeln" to "Kurallar", "Verlauf" to "Ge\u00e7mi\u015f", "Zeit & Ort" to "Zaman ve Konum",
    "Protokoll \u00f6ffnen" to "Kayd\u0131 a\u00e7", "Heizung & Zeitfenster" to "Is\u0131tma ve Zaman Aral\u0131\u011f\u0131",
    "Temperatur-Automatik" to "S\u0131cakl\u0131k Otomati\u011fi", "Zielbereich " to "Hedef aral\u0131k ",
    "EIN unter" to "A\u00c7IK alt\u0131", "AUS ab" to "KAPALI \u00fcst\u00fc",
    "Nacht ab" to "Gece ba\u015flang\u0131\u00e7", "Nacht bis" to "Gece biti\u015f",
    "Regeln & Protokoll" to "Kurallar ve Ge\u00e7mi\u015f",
    "Platz-Projekte & Einkauf" to "Kamp Projeleri ve Al\u0131\u015fveri\u015f",
    "Aufgaben, Ma\u00dfe & Baumarkt-Liste f\u00fcr deinen Platz" to "Kamp yeriniz i\u00e7in g\u00f6revler, \u00f6l\u00e7\u00fcler ve liste",
    "SwitchBot & Tuya Cloud" to "SwitchBot ve Tuya Bulut",
    "API-Keys, Sensor-ID und Schalter-Aktionen verwalten" to "API anahtarlar\u0131n\u0131 ve eylemleri y\u00f6netin",
    "Stromz\u00e4hler" to "Elektrik Sayac\u0131", "Garten & Caravan" to "Bah\u00e7e ve Karavan",
    "Tippen zum Einrichten" to "Kurulum i\u00e7in dokunun", "Tuya Cloud fehlt" to "Tuya Bulut eksik",
    "Leistung" to "G\u00fc\u00e7", "Gesamt" to "Toplam", "Warnung (Tippen)" to "Uyar\u0131 (Dokun)",
    "Werte ausblenden" to "De\u011ferleri gizle", "Z\u00e4hler-ID" to "Saya\u00e7 Kimli\u011fi",
    "Aktualisieren" to "Yenile", "Stromz\u00e4hler-ID" to "Elektrik Sayac\u0131 Kimli\u011fi",
    "Tuya Ger\u00e4te-ID" to "Tuya Cihaz Kimli\u011fi", "Steckdosen & Schalter" to "Prizler ve Anahtarlar",
    "Hinzuf\u00fcgen" to "Ekle", "Smart-Life-Ger\u00e4te" to "Smart Life Cihazlar\u0131",
    "Keine weiteren Ger\u00e4te gefunden." to "Ba\u015fka cihaz bulunamad\u0131.", "Neu laden" to "Yeniden y\u00fckle",
    "Tippe auf +, um Smart-Life-Ger\u00e4te zu \u00fcbernehmen" to "Cihaz eklemek i\u00e7in + d\u00fc\u011fmesine dokunun",
    "Tuya Cloud unter Men\u00fc einrichten" to "Men\u00fcden Tuya Bulut'u ayarlay\u0131n",
    "Netzwerk & Router-Status" to "A\u011f ve Y\u00f6nlendirici Durumu", "TP-Link AC & Pixel Hotspot getrennt" to "TP-Link AC ve Pixel Hotspot ayr\u0131", "Pixel Hotspot (Direkt)" to "Pixel Hotspot (Do\u011frudan)", "Aufgaben, Ma\u00dfe & Baumarkt-Liste f\u00fcr deinen Platz" to "Kamp yeriniz i\u00e7in g\u00f6revler, \u00f6l\u00e7\u00fcler ve liste", "API-Keys, Sensor-ID und Schalter-Aktionen verwalten" to "API anahtarlar\u0131n\u0131, sens\u00f6r kimli\u011fini ve eylemleri y\u00f6netin"
)
private val dictRu: Map<String, String> = mapOf(
    "Zur\u00fcck" to "\u041d\u0430\u0437\u0430\u0434", "Einstellungen" to "\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438",
    "Sprache" to "\u042f\u0437\u044b\u043a", "Design" to "\u0422\u0435\u043c\u0430",
    "System" to "\u0421\u0438\u0441\u0442\u0435\u043c\u0430", "Hell" to "\u0421\u0432\u0435\u0442\u043b\u0430\u044f",
    "Dunkel" to "\u0422\u0451\u043c\u043d\u0430\u044f", "Wohnwagen" to "\u041a\u0430\u0440\u0430\u0432\u0430\u043d",
    "Start" to "\u0413\u043b\u0430\u0432\u043d\u0430\u044f", "Ger\u00e4te" to "\u0423\u0441\u0442\u0440\u043e\u0439\u0441\u0442\u0432\u0430",
    "Routinen" to "\u0421\u0446\u0435\u043d\u0430\u0440\u0438\u0438", "Men\u00fc" to "\u041c\u0435\u043d\u044e",
    "Favoriten" to "\u0418\u0437\u0431\u0440\u0430\u043d\u043d\u043e\u0435",
    "Wohnraum & Klima" to "\u0421\u0430\u043b\u043e\u043d \u0438 \u043a\u043b\u0438\u043c\u0430\u0442",
    "Kameras & WiseMirror" to "\u041a\u0430\u043c\u0435\u0440\u044b \u0438 WiseMirror",
    "Smart-Home-Apps" to "\u041f\u0440\u0438\u043b\u043e\u0436\u0435\u043d\u0438\u044f \u0443\u043c\u043d\u043e\u0433\u043e \u0434\u043e\u043c\u0430",
    "Einrichten" to "\u041d\u0430\u0441\u0442\u0440\u043e\u0438\u0442\u044c", "An" to "\u0412\u043a\u043b",
    "Aus" to "\u0412\u044b\u043a\u043b", "Manuell" to "\u0412\u0440\u0443\u0447\u043d\u0443\u044e",
    "Regeln" to "\u041f\u0440\u0430\u0432\u0438\u043b\u0430", "Verlauf" to "\u0416\u0443\u0440\u043d\u0430\u043b",
    "Zeit & Ort" to "\u0412\u0440\u0435\u043c\u044f \u0438 \u043c\u0435\u0441\u0442\u043e",
    "Protokoll \u00f6ffnen" to "\u041e\u0442\u043a\u0440\u044b\u0442\u044c \u0436\u0443\u0440\u043d\u0430\u043b",
    "Heizung & Zeitfenster" to "\u041e\u0442\u043e\u043f\u043b\u0435\u043d\u0438\u0435 \u0438 \u0440\u0430\u0441\u043f\u0438\u0441\u0430\u043d\u0438\u0435",
    "Temperatur-Automatik" to "\u0410\u0432\u0442\u043e\u043c\u0430\u0442\u0438\u043a\u0430 \u0442\u0435\u043c\u043f\u0435\u0440\u0430\u0442\u0443\u0440\u044b",
    "Zielbereich " to "\u0414\u0438\u0430\u043f\u0430\u0437\u043e\u043d ",
    "EIN unter" to "\u0412\u041a\u041b \u043d\u0438\u0436\u0435", "AUS ab" to "\u0412\u042b\u041a\u041b \u043e\u0442",
    "Nacht ab" to "\u041d\u043e\u0447\u044c \u0441", "Nacht bis" to "\u041d\u043e\u0447\u044c \u0434\u043e",
    "Regeln & Protokoll" to "\u041f\u0440\u0430\u0432\u0438\u043b\u0430 \u0438 \u0436\u0443\u0440\u043d\u0430\u043b",
    "Platz-Projekte & Einkauf" to "\u041f\u0440\u043e\u0435\u043a\u0442\u044b \u0443\u0447\u0430\u0441\u0442\u043a\u0430 \u0438 \u043f\u043e\u043a\u0443\u043f\u043a\u0438",
    "Aufgaben, Ma\u00dfe & Baumarkt-Liste f\u00fcr deinen Platz" to "\u0417\u0430\u0434\u0430\u0447\u0438, \u0440\u0430\u0437\u043c\u0435\u0440\u044b \u0438 \u0441\u043f\u0438\u0441\u043e\u043a \u043f\u043e\u043a\u0443\u043f\u043e\u043a",
    "SwitchBot & Tuya Cloud" to "SwitchBot \u0438 \u043e\u0431\u043b\u0430\u043a\u043e Tuya",
    "API-Keys, Sensor-ID und Schalter-Aktionen verwalten" to "\u0423\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435 API-\u043a\u043b\u044e\u0447\u0430\u043c\u0438 \u0438 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f\u043c\u0438",
    "Stromz\u00e4hler" to "\u0421\u0447\u0451\u0442\u0447\u0438\u043a \u044d\u043d\u0435\u0440\u0433\u0438\u0438", "Garten & Caravan" to "\u0423\u0447\u0430\u0441\u0442\u043e\u043a \u0438 \u043a\u0430\u0440\u0430\u0432\u0430\u043d",
    "Tippen zum Einrichten" to "\u041d\u0430\u0436\u043c\u0438\u0442\u0435 \u0434\u043b\u044f \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438", "Tuya Cloud fehlt" to "\u041d\u0435\u0442 \u043e\u0431\u043b\u0430\u043a\u0430 Tuya",
    "Leistung" to "\u041c\u043e\u0449\u043d\u043e\u0441\u0442\u044c", "Gesamt" to "\u0412\u0441\u0435\u0433\u043e",
    "Warnung (Tippen)" to "\u041b\u0438\u043c\u0438\u0442 (\u043d\u0430\u0436\u0430\u0442\u044c)", "Werte ausblenden" to "\u0421\u043a\u0440\u044b\u0442\u044c \u0437\u043d\u0430\u0447\u0435\u043d\u0438\u044f",
    "Z\u00e4hler-ID" to "ID \u0441\u0447\u0451\u0442\u0447\u0438\u043a\u0430", "Aktualisieren" to "\u041e\u0431\u043d\u043e\u0432\u0438\u0442\u044c",
    "Stromz\u00e4hler-ID" to "ID \u0441\u0447\u0451\u0442\u0447\u0438\u043a\u0430 \u044d\u043d\u0435\u0440\u0433\u0438\u0438", "Tuya Ger\u00e4te-ID" to "ID \u0443\u0441\u0442\u0440\u043e\u0439\u0441\u0442\u0432\u0430 Tuya",
    "Steckdosen & Schalter" to "\u0420\u043e\u0437\u0435\u0442\u043a\u0438 \u0438 \u0432\u044b\u043a\u043b\u044e\u0447\u0430\u0442\u0435\u043b\u0438",
    "Hinzuf\u00fcgen" to "\u0414\u043e\u0431\u0430\u0432\u0438\u0442\u044c", "Smart-Life-Ger\u00e4te" to "\u0423\u0441\u0442\u0440\u043e\u0439\u0441\u0442\u0432\u0430 Smart Life",
    "Keine weiteren Ger\u00e4te gefunden." to "\u0414\u0440\u0443\u0433\u0438\u0435 \u0443\u0441\u0442\u0440\u043e\u0439\u0441\u0442\u0432\u0430 \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d\u044b.",
    "Neu laden" to "\u041e\u0431\u043d\u043e\u0432\u0438\u0442\u044c",
    "Tippe auf +, um Smart-Life-Ger\u00e4te zu \u00fcbernehmen" to "\u041d\u0430\u0436\u043c\u0438\u0442\u0435 +, \u0447\u0442\u043e\u0431\u044b \u0434\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u0443\u0441\u0442\u0440\u043e\u0439\u0441\u0442\u0432\u0430",
    "Tuya Cloud unter Men\u00fc einrichten" to "\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u0442\u0435 \u043e\u0431\u043b\u0430\u043a\u043e Tuya \u0432 \u043c\u0435\u043d\u044e",
    "Netzwerk & Router-Status" to "\u0421\u0435\u0442\u044c \u0438 \u0441\u0442\u0430\u0442\u0443\u0441 \u0440\u043e\u0443\u0442\u0435\u0440\u0430", "TP-Link AC & Pixel Hotspot getrennt" to "TP-Link AC \u0438 Pixel Hotspot \u0440\u0430\u0437\u0434\u0435\u043b\u044c\u043d\u043e", "Pixel Hotspot (Direkt)" to "Pixel Hotspot (\u041f\u0440\u044f\u043c\u043e\u0435)", "Aufgaben, Ma\u00dfe & Baumarkt-Liste f\u00fcr deinen Platz" to "\u0417\u0430\u0434\u0430\u0447\u0438, \u0440\u0430\u0437\u043c\u0435\u0440\u044b \u0438 \u0441\u043f\u0438\u0441\u043e\u043a \u043f\u043e\u043a\u0443\u043f\u043e\u043a", "API-Keys, Sensor-ID und Schalter-Aktionen verwalten" to "\u0423\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435 API-\u043a\u043b\u044e\u0447\u0430\u043c\u0438, ID \u0434\u0430\u0442\u0447\u0438\u043a\u0430 \u0438 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f\u043c\u0438"
)

fun translateText(lang: String, de: String, en: String, trText: String? = null, ruText: String? = null): String = when (lang) {
    "en" -> en
    "tr" -> trText ?: dictTr[de] ?: de
    "ru" -> ruText ?: dictRu[de] ?: de
    else -> de
}

@Composable
fun tr(de: String, en: String): String = translateText(LocalAppLang.current, de, en)

@Composable
fun tr4(de: String, en: String, trText: String, ruText: String): String = translateText(LocalAppLang.current, de, en, trText, ruText)
