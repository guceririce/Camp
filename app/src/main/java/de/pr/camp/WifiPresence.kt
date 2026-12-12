package de.pr.camp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.edit

object WifiPresenceStore {
    private const val PREFS = "camp_wifi_presence"
    private const val KEY_SSID = "home_ssid"
    private const val KEY_LAST_STATE = "last_wifi_home"

    fun loadSsid(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SSID, "")?.trim() ?: ""

    fun saveSsid(context: Context, ssid: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY_SSID, ssid.trim().removeSurrounding("\""))
            remove(KEY_LAST_STATE)
        }
    }

    @Suppress("DEPRECATION")
    fun currentConnectedSsid(context: Context): String? {
        val hasLoc = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasLoc) return null

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && cm != null) {
            val net = cm.activeNetwork
            val caps = net?.let { cm.getNetworkCapabilities(it) }
            if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                val info = caps.transportInfo as? WifiInfo
                val raw = info?.ssid?.removeSurrounding("\"").orEmpty()
                if (raw.isNotBlank() && raw != "<unknown ssid>") return raw
            }
        }
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val raw = wm?.connectionInfo?.ssid?.removeSurrounding("\"").orEmpty()
        return raw.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
    }

    fun syncIfConfigured(context: Context) {
        val target = loadSsid(context)
        if (target.isBlank()) return

        val current = currentConnectedSsid(context) ?: return
        val isHome = current.equals(target, ignoreCase = true)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_LAST_STATE) || prefs.getBoolean(KEY_LAST_STATE, !isHome) != isHome) {
            prefs.edit { putBoolean(KEY_LAST_STATE, isHome) }
            CampModeStore.setAtHome(context, isHome)
            val msg = if (isHome) "WLAN '$current' verbunden -> Zuhause" else "WLAN '$target' getrennt -> Unterwegs"
            AppLog.add(context, "WLAN-Präsenz", msg, ok = true)
        }
    }
}