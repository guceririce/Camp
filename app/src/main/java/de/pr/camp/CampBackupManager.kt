package de.pr.camp

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File

object CampBackupManager {
    fun exportJson(context: Context): String {
        val root = JSONObject()
        val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
        prefsDir.listFiles { f -> f.name.startsWith("camp_") && f.name.endsWith(".xml") }?.forEach { file ->
            val prefName = file.name.removeSuffix(".xml")
            val sp = context.getSharedPreferences(prefName, Context.MODE_PRIVATE)
            val obj = JSONObject()
            for ((k, v) in sp.all) {
                when (v) {
                    is Boolean -> obj.put(k, JSONObject().put("t", "b").put("v", v))
                    is Int -> obj.put(k, JSONObject().put("t", "i").put("v", v))
                    is Long -> obj.put(k, JSONObject().put("t", "l").put("v", v))
                    is Float -> obj.put(k, JSONObject().put("t", "f").put("v", v.toDouble()))
                    is String -> obj.put(k, JSONObject().put("t", "s").put("v", v))
                }
            }
            root.put(prefName, obj)
        }
        return root.toString(2)
    }

    private const val INTERNAL_FILE = "gold_backup.json"

    fun hasInternalBackup(context: Context): Boolean =
        File(context.filesDir, INTERNAL_FILE).exists()

    fun saveInternal(context: Context): Result<Int> = runCatching {
        val json = exportJson(context)
        val count = JSONObject(json).length()
        File(context.filesDir, INTERNAL_FILE).writeText(json, Charsets.UTF_8)
        count
    }

    fun restoreInternal(context: Context): Result<Int> = runCatching {
        val f = File(context.filesDir, INTERNAL_FILE)
        require(f.exists()) { "Noch kein interner Soll-Zustand gespeichert" }
        val root = JSONObject(f.readText(Charsets.UTF_8))
        var restored = 0
        val names = root.keys()
        while (names.hasNext()) {
            val prefName = names.next()
            if (!prefName.startsWith("camp_")) continue
            val obj = root.optJSONObject(prefName) ?: continue
            val ed = context.getSharedPreferences(prefName, Context.MODE_PRIVATE).edit().clear()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val entry = obj.optJSONObject(k) ?: continue
                when (entry.optString("t")) {
                    "b" -> ed.putBoolean(k, entry.optBoolean("v"))
                    "i" -> ed.putInt(k, entry.optInt("v"))
                    "l" -> ed.putLong(k, entry.optLong("v"))
                    "f" -> ed.putFloat(k, entry.optDouble("v").toFloat())
                    "s" -> ed.putString(k, entry.optString("v"))
                }
            }
            ed.apply()
            restored++
        }
        restored
    }

    fun writeToUri(context: Context, uri: Uri): Result<Int> = runCatching {
        val json = exportJson(context)
        val count = JSONObject(json).length()
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
        } ?: error("Konnte Datei nicht schreiben")
        count
    }

    fun restoreFromUri(context: Context, uri: Uri): Result<Int> = runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("Konnte Datei nicht lesen")
        val root = JSONObject(raw)
        var restored = 0
        val names = root.keys()
        while (names.hasNext()) {
            val prefName = names.next()
            if (!prefName.startsWith("camp_")) continue
            val obj = root.optJSONObject(prefName) ?: continue
            val ed = context.getSharedPreferences(prefName, Context.MODE_PRIVATE).edit().clear()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val entry = obj.optJSONObject(k) ?: continue
                when (entry.optString("t")) {
                    "b" -> ed.putBoolean(k, entry.optBoolean("v"))
                    "i" -> ed.putInt(k, entry.optInt("v"))
                    "l" -> ed.putLong(k, entry.optLong("v"))
                    "f" -> ed.putFloat(k, entry.optDouble("v").toFloat())
                    "s" -> ed.putString(k, entry.optString("v"))
                }
            }
            ed.apply()
            restored++
        }
        restored
    }
}