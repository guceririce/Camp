package de.pr.camp

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat

data class CampBtDevice(val name: String, val address: String, val connected: Boolean)

object CampBluetoothHelper {
    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    @SuppressLint("MissingPermission")
    fun pairedDevices(context: Context): List<CampBtDevice> {
        if (!hasPermission(context)) return emptyList()
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return emptyList()
        val adapter = mgr.adapter ?: return emptyList()
        return runCatching {
            adapter.bondedDevices.orEmpty().map { dev ->
                val isConn = runCatching {
                    val m = dev.javaClass.getMethod("isConnected")
                    (m.invoke(dev) as? Boolean) == true
                }.getOrDefault(false)
                CampBtDevice(dev.name ?: dev.address, dev.address, isConn)
            }.sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    fun toggleConnect(context: Context, address: String, onResult: (String) -> Unit) {
        if (!hasPermission(context)) {
            Toast.makeText(context, "Bitte Bluetooth-Berechtigung für Camp erlauben", Toast.LENGTH_SHORT).show()
            runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            onResult("Berechtigung")
            return
        }
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = mgr?.adapter
        val device: BluetoothDevice? = adapter?.bondedDevices?.firstOrNull { it.address.equals(address, ignoreCase = true) }
        if (adapter == null || device == null) {
            onResult("Nicht gefunden")
            return
        }
        val wasConnected = runCatching { (device.javaClass.getMethod("isConnected").invoke(device) as? Boolean) == true }.getOrDefault(false)
        adapter.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                runCatching {
                    val methodName = if (wasConnected) "disconnect" else "connect"
                    val m = proxy.javaClass.getMethod(methodName, BluetoothDevice::class.java)
                    m.invoke(proxy, device)
                }
                adapter.closeProfileProxy(profile, proxy)
                val msg = if (wasConnected) "Getrennt" else "Verbindet..."
                AppLog.add(context, device.name ?: "Bluetooth", " | Grund: Camp-App Bluetooth", ok = true)
                onResult(msg)
            }
            override fun onServiceDisconnected(profile: Int) {}
        }, BluetoothProfile.A2DP)
    }
}