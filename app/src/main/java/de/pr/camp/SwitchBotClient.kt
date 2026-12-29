package de.pr.camp

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class SwitchBotDevice(
    val deviceId: String,
    val deviceName: String,
    val deviceType: String,
    val isInfrared: Boolean = false,
    val hubDeviceId: String = ""
) {
    val isLikelyTemperatureSensor: Boolean
        get() = !isInfrared && (
            deviceType.contains("Hub 2", ignoreCase = true) ||
                deviceType.contains("Hub 3", ignoreCase = true) ||
                deviceType.contains("Meter", ignoreCase = true) ||
                deviceType.contains("Sensor", ignoreCase = true) ||
                deviceType.contains("Thermo", ignoreCase = true)
            )
}

data class SwitchBotScene(
    val sceneId: String,
    val sceneName: String
)

data class SwitchBotDiscoveryResult(
    val devices: List<SwitchBotDevice>,
    val scenes: List<SwitchBotScene>
)

data class SwitchBotTemperatureReading(
    val temperatureCelsius: Double,
    val humidity: Int?,
    val deviceName: String,
    val updatedAtMillis: Long
)

object SwitchBotClient {

    private const val BASE_URL = "https://api.switch-bot.com/v1.1"
    private const val TIMEOUT_MS = 10_000

    suspend fun fetchDevicesAndScenes(
        token: String,
        secret: String
    ): Result<SwitchBotDiscoveryResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = token.trim()
            val cleanSecret = secret.trim()
            require(cleanToken.isNotEmpty() && cleanSecret.isNotEmpty()) {
                "SwitchBot Token und Secret fehlen"
            }

            val devicesJson = request(
                url = "$BASE_URL/devices",
                method = "GET",
                headers = buildAuthHeaders(cleanToken, cleanSecret)
            )
            val root = JSONObject(devicesJson)
            val statusCode = root.optInt("statusCode", -1)
            if (statusCode != 100) {
                error("SwitchBot Fehler ($statusCode): ${root.optString("message", "Unbekannt")}")
            }

            val body = root.optJSONObject("body") ?: JSONObject()
            val devices = mutableListOf<SwitchBotDevice>()

            val physicalArray = body.optJSONArray("deviceList") ?: JSONArray()
            for (i in 0 until physicalArray.length()) {
                val obj = physicalArray.optJSONObject(i) ?: continue
                devices += SwitchBotDevice(
                    deviceId = obj.optString("deviceId"),
                    deviceName = obj.optString("deviceName", "Unbekanntes Gerät"),
                    deviceType = obj.optString("deviceType", ""),
                    isInfrared = false,
                    hubDeviceId = obj.optString("hubDeviceId", "")
                )
            }

            val irArray = body.optJSONArray("infraredRemoteList") ?: JSONArray()
            for (i in 0 until irArray.length()) {
                val obj = irArray.optJSONObject(i) ?: continue
                devices += SwitchBotDevice(
                    deviceId = obj.optString("deviceId"),
                    deviceName = obj.optString("deviceName", "IR Gerät"),
                    deviceType = obj.optString("remoteType", "IR"),
                    isInfrared = true,
                    hubDeviceId = obj.optString("hubDeviceId", "")
                )
            }

            val scenes = mutableListOf<SwitchBotScene>()
            runCatching {
                val scenesJson = request(
                    url = "$BASE_URL/scenes",
                    method = "GET",
                    headers = buildAuthHeaders(cleanToken, cleanSecret)
                )
                val scenesRoot = JSONObject(scenesJson)
                if (scenesRoot.optInt("statusCode", -1) == 100) {
                    val arr = scenesRoot.optJSONArray("body") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        scenes += SwitchBotScene(
                            sceneId = obj.optString("sceneId"),
                            sceneName = obj.optString("sceneName", "Szene")
                        )
                    }
                }
            }

            SwitchBotDiscoveryResult(devices = devices, scenes = scenes)
        }
    }

    suspend fun fetchDeviceTemperature(
        token: String,
        secret: String,
        deviceId: String,
        deviceName: String
    ): Result<SwitchBotTemperatureReading> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = token.trim()
            val cleanSecret = secret.trim()
            val cleanId = deviceId.trim()
            require(cleanToken.isNotEmpty() && cleanSecret.isNotEmpty()) {
                "SwitchBot Token und Secret fehlen"
            }
            require(cleanId.isNotEmpty()) {
                "Kein SwitchBot Temperatur-Gerät ausgewählt"
            }

            val responseText = request(
                url = "$BASE_URL/devices/$cleanId/status",
                method = "GET",
                headers = buildAuthHeaders(cleanToken, cleanSecret)
            )
            val root = JSONObject(responseText)
            val statusCode = root.optInt("statusCode", -1)
            if (statusCode != 100) {
                error("SwitchBot Fehler ($statusCode): ${root.optString("message", "Unbekannt")}")
            }

            val body = root.optJSONObject("body")
                ?: error("Keine Statusdaten vom Gerät erhalten")

            if (!body.has("temperature") || body.isNull("temperature")) {
                error("Gerät \"$deviceName\" liefert keine Temperatur (z.B. Hub 2 oder Meter wählen)")
            }

            val temp = body.getDouble("temperature")
            val humidity = if (body.has("humidity") && !body.isNull("humidity")) {
                body.optInt("humidity")
            } else {
                null
            }

            SwitchBotTemperatureReading(
                temperatureCelsius = temp,
                humidity = humidity,
                deviceName = deviceName.ifBlank { body.optString("deviceType", "SwitchBot") },
                updatedAtMillis = System.currentTimeMillis()
            )
        }
    }

    suspend fun sendDeviceCommand(
        token: String,
        secret: String,
        deviceId: String,
        command: String,
        parameter: String = "default",
        commandType: String = "command"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = token.trim()
            val cleanSecret = secret.trim()
            val cleanId = deviceId.trim()
            require(cleanToken.isNotEmpty() && cleanSecret.isNotEmpty()) {
                "SwitchBot Token und Secret fehlen"
            }
            require(cleanId.isNotEmpty()) {
                "Keine SwitchBot Device-ID konfiguriert"
            }

            val payload = JSONObject().apply {
                put("command", command.trim().ifEmpty { "turnOn" })
                put("parameter", parameter)
                put("commandType", commandType)
            }.toString()

            val responseText = request(
                url = "$BASE_URL/devices/$cleanId/commands",
                method = "POST",
                headers = buildAuthHeaders(cleanToken, cleanSecret),
                body = payload
            )
            val root = JSONObject(responseText)
            val statusCode = root.optInt("statusCode", -1)
            if (statusCode != 100) {
                error("SwitchBot Fehler ($statusCode): ${root.optString("message", "Unbekannt")}")
            }
            "SwitchBot: $command ausgeführt"
        }
    }

    suspend fun executeScene(
        token: String,
        secret: String,
        sceneId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = token.trim()
            val cleanSecret = secret.trim()
            val cleanSceneId = sceneId.trim()
            require(cleanToken.isNotEmpty() && cleanSecret.isNotEmpty()) {
                "SwitchBot Token und Secret fehlen"
            }
            require(cleanSceneId.isNotEmpty()) {
                "Keine SwitchBot Szenen-ID konfiguriert"
            }

            val responseText = request(
                url = "$BASE_URL/scenes/$cleanSceneId/execute",
                method = "POST",
                headers = buildAuthHeaders(cleanToken, cleanSecret),
                body = "{}"
            )
            val root = JSONObject(responseText)
            val statusCode = root.optInt("statusCode", -1)
            if (statusCode != 100) {
                error("SwitchBot Fehler ($statusCode): ${root.optString("message", "Unbekannt")}")
            }
            "SwitchBot Szene ausgeführt"
        }
    }

    suspend fun sendWebhook(
        url: String,
        method: String = "POST"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = url.trim()
            require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                "Ungültige URL (muss mit http:// oder https:// beginnen)"
            }
            val cleanMethod = if (method.equals("GET", ignoreCase = true)) "GET" else "POST"
            val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = cleanMethod
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                if (cleanMethod == "POST") {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            try {
                if (cleanMethod == "POST") {
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                        it.write("{}")
                    }
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("HTTP Fehler $code")
                }
                "Webhook OK (HTTP $code)"
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun buildAuthHeaders(token: String, secret: String): Map<String, String> {
        val t = System.currentTimeMillis().toString()
        val nonce = UUID.randomUUID().toString()
        val data = token + t + nonce
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val sign = Base64.encodeToString(mac.doFinal(data.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)

        return mapOf(
            "Authorization" to token,
            "sign" to sign,
            "t" to t,
            "nonce" to nonce,
            "Content-Type" to "application/json; charset=utf8"
        )
    }

    private fun request(
        url: String,
        method: String,
        headers: Map<String, String>,
        body: String? = null
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
            }
        }
        return try {
            if (body != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            }.orEmpty()
            if (conn.responseCode !in 200..299 && text.isBlank()) {
                error("HTTP Fehler ${conn.responseCode}")
            }
            text
        } finally {
            conn.disconnect()
        }
    }
}
