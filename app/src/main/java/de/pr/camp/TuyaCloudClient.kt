package de.pr.camp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

enum class TuyaRegion(val labelDe: String, val baseUrl: String) {
    CENTRAL_EUROPE("Mitteleuropa (EU)", "https://openapi.tuyaeu.com"),
    WESTERN_EUROPE("Westeuropa", "https://openapi-weaz.tuyaeu.com"),
    WESTERN_AMERICA("Amerika West", "https://openapi.tuyaus.com"),
    EASTERN_AMERICA("Amerika Ost", "https://openapi-ueaz.tuyaus.com"),
    CHINA("China", "https://openapi.tuyacn.com"),
    INDIA("Indien", "https://openapi.tuyain.com")
}

data class TuyaScene(
    val sceneId: String,
    val name: String,
    val homeId: String,
    val isV2Rule: Boolean = false
)

data class TuyaDiscoveryResult(
    val homeId: String,
    val scenes: List<TuyaScene>
)

data class TuyaDevice(
    val id: String,
    val name: String,
    val category: String,
    val online: Boolean
)

data class SpecInfo(
    val unit: String,
    val scale: Int
)

object TuyaCloudClient {

    private const val TIMEOUT_MS = 12_000

    suspend fun fetchSmartLifeScenes(
        region: TuyaRegion,
        clientId: String,
        secret: String,
        uidOrDeviceOrHomeId: String
    ): Result<TuyaDiscoveryResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = clientId.trim()
            val cleanSecret = secret.trim()
            val cleanRef = uidOrDeviceOrHomeId.trim()
            require(cleanId.isNotEmpty() && cleanSecret.isNotEmpty()) {
                "Tuya Access ID und Access Secret fehlen"
            }

            val (accessToken, tokenUid) = fetchToken(region.baseUrl, cleanId, cleanSecret)

            val homeIds = resolveHomeIds(
                baseUrl = region.baseUrl,
                clientId = cleanId,
                secret = cleanSecret,
                accessToken = accessToken,
                uidOrDeviceOrHomeId = cleanRef.ifBlank { tokenUid }
            )

            require(homeIds.isNotEmpty()) {
                "Kein Smart Life Zuhause gefunden. Bitte UID, Home-ID oder eine Geräte-ID aus iot.tuya.com angeben."
            }

            val allScenes = mutableListOf<TuyaScene>()
            for (homeId in homeIds) {
                val v1Scenes = fetchV1Scenes(region.baseUrl, cleanId, cleanSecret, accessToken, homeId)
                if (v1Scenes.isNotEmpty()) {
                    allScenes += v1Scenes
                } else {
                    allScenes += fetchV2Scenes(region.baseUrl, cleanId, cleanSecret, accessToken, homeId)
                }
            }

            TuyaDiscoveryResult(
                homeId = homeIds.first(),
                scenes = allScenes
            )
        }
    }

    suspend fun triggerScene(
        region: TuyaRegion,
        clientId: String,
        secret: String,
        homeId: String,
        sceneId: String,
        isV2Rule: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = clientId.trim()
            val cleanSecret = secret.trim()
            val cleanHome = homeId.trim()
            val cleanScene = sceneId.trim()
            require(cleanId.isNotEmpty() && cleanSecret.isNotEmpty()) {
                "Tuya Access ID und Access Secret fehlen"
            }
            require(cleanScene.isNotEmpty()) {
                "Keine Smart Life Szene ausgewählt"
            }

            val (accessToken, _) = fetchToken(region.baseUrl, cleanId, cleanSecret)
            val path = if (isV2Rule) {
                "/v2.0/cloud/scene/rule/$cleanScene/actions/trigger"
            } else {
                require(cleanHome.isNotEmpty()) {
                    "Smart Life Home-ID fehlt (einmal 'Smart Life Szenen laden' drücken)"
                }
                "/v1.0/homes/$cleanHome/scenes/$cleanScene/trigger"
            }

            val root = signedRequest(
                baseUrl = region.baseUrl,
                pathAndQuery = path,
                method = "POST",
                clientId = cleanId,
                secret = cleanSecret,
                accessToken = accessToken,
                body = "{}"
            )
            if (!root.optBoolean("success", false)) {
                val code = root.optInt("code", -1)
                val msg = root.optString("msg", "Unbekannter Fehler")
                error("Tuya Fehler ($code): $msg")
            }
            "Smart Life Szene lautlos ausgeführt"
        }
    }

    /** Alle Geräte eines verknüpften Smart-Life-Kontos. */
    suspend fun listDevices(
        region: TuyaRegion,
        clientId: String,
        secret: String,
        uid: String
    ): Result<List<TuyaDevice>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = clientId.trim()
            val cleanSecret = secret.trim()
            val cleanUid = uid.trim()
            require(cleanId.isNotEmpty() && cleanSecret.isNotEmpty()) {
                "Tuya Access ID und Access Secret fehlen"
            }
            require(cleanUid.isNotEmpty()) {
                "Smart Life UID fehlt (unter Einstellungen eintragen)"
            }
            val (accessToken, _) = fetchToken(region.baseUrl, cleanId, cleanSecret)
            val ownerFromDevice = runCatching {
                val devRes = signedRequest(
                    baseUrl = region.baseUrl,
                    pathAndQuery = "/v1.0/devices/$cleanUid",
                    method = "GET",
                    clientId = cleanId,
                    secret = cleanSecret,
                    accessToken = accessToken,
                    body = null
                )
                if (devRes.optBoolean("success", false)) {
                    devRes.optJSONObject("result")?.opt("owner_id")?.toString().orEmpty()
                } else ""
            }.getOrDefault("")

            val candidateUids = listOf(cleanUid, ownerFromDevice).filter { it.isNotBlank() }.distinct()
            var root = JSONObject()
            for (uidCandidate in candidateUids) {
                val res = signedRequest(
                    baseUrl = region.baseUrl,
                    pathAndQuery = if (uidCandidate == ownerFromDevice) "/v1.0/homes/$uidCandidate/devices" else "/v1.0/users/$uidCandidate/devices",
                    method = "GET",
                    clientId = cleanId,
                    secret = cleanSecret,
                    accessToken = accessToken,
                    body = null
                )
                if (res.optBoolean("success", false)) {
                    root = res
                    if ((res.optJSONArray("result")?.length() ?: 0) > 0) break
                } else if (!root.has("success")) {
                    root = res
                }
            }
            if (!root.optBoolean("success", false)) {
                error("Tuya Fehler (${root.optInt("code", -1)}): ${root.optString("msg", "Unbekannt")}")
            }
            val arr = root.optJSONArray("result") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").trim()
                val name = o.optString("name").trim().ifBlank { id }
                if (id.isEmpty()) null else TuyaDevice(id = id, name = name, category = o.optString("category"), online = o.optBoolean("online", true))
            }
        }
    }

    suspend fun deviceSwitchCodes(
        region: TuyaRegion,
        clientId: String,
        secret: String,
        deviceId: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val (accessToken, _) = fetchToken(region.baseUrl, clientId.trim(), secret.trim())
            val root = signedRequest(
                baseUrl = region.baseUrl,
                pathAndQuery = "/v1.0/devices/${deviceId.trim()}/status",
                method = "GET",
                clientId = clientId.trim(),
                secret = secret.trim(),
                accessToken = accessToken,
                body = null
            )
            if (!root.optBoolean("success", false)) {
                error("Tuya Fehler (${root.optInt("code", -1)}): ${root.optString("msg", "Unbekannt")}")
            }
            val arr = root.optJSONArray("result") ?: JSONArray()
            val fromStatus = (0 until arr.length())
                .map { arr.getJSONObject(it) }
                .filter {
                    val code = it.optString("code").lowercase()
                    it.opt("value") is Boolean && !code.contains("child_lock") && !code.contains("overcharge")
                }
                .map { it.optString("code") }
            if (fromStatus.isNotEmpty()) return@runCatching fromStatus

            val specRoot = runCatching {
                signedRequest(
                    baseUrl = region.baseUrl,
                    pathAndQuery = "/v1.0/devices/${deviceId.trim()}/specifications",
                    method = "GET",
                    clientId = clientId.trim(),
                    secret = secret.trim(),
                    accessToken = accessToken,
                    body = null
                )
            }.getOrNull()
            val specArr = specRoot?.optJSONObject("result")?.optJSONArray("functions") ?: JSONArray()
            (0 until specArr.length())
                .map { specArr.getJSONObject(it) }
                .filter {
                    val code = it.optString("code").lowercase()
                    val type = it.optString("type").lowercase()
                    type == "boolean" && !code.contains("child_lock") && !code.contains("overcharge")
                }
                .map { it.optString("code") }
        }
    }

    /** Schaltet einen Schalter eines Smart-Life-Geräts direkt. */
    suspend fun switchDevice(
        region: TuyaRegion,
        clientId: String,
        secret: String,
        deviceId: String,
        code: String,
        on: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = clientId.trim()
            val cleanSecret = secret.trim()
            require(cleanId.isNotEmpty() && cleanSecret.isNotEmpty()) {
                "Tuya Access ID und Access Secret fehlen"
            }
            val (accessToken, _) = fetchToken(region.baseUrl, cleanId, cleanSecret)
            val body = JSONObject()
                .put("commands", JSONArray().put(JSONObject().put("code", code).put("value", on)))
                .toString()
            val root = signedRequest(
                baseUrl = region.baseUrl,
                pathAndQuery = "/v1.0/devices/${deviceId.trim()}/commands",
                method = "POST",
                clientId = cleanId,
                secret = cleanSecret,
                accessToken = accessToken,
                body = body
            )
            if (!root.optBoolean("success", false)) {
                error("Tuya Fehler (${root.optInt("code", -1)}): ${root.optString("msg", "Unbekannt")}")
            }
            "$code ${if (on) "an" else "aus"}"
        }
    }

    /**
     * Alle Messwerte eines Geräts als Code zu Rohwert.
     * Zuerst der klassische Weg (v1.0). Liefert Tuya dort Fehler 2003, wird der
     * neuere Eigenschaften-Weg (v2.0 shadow) versucht.
     */
    suspend fun deviceDetails(region: TuyaRegion, clientId: String, secret: String, deviceId: String): Result<Pair<String, Boolean>> = withContext(Dispatchers.IO) { runCatching { val (tk, _) = fetchToken(region.baseUrl, clientId.trim(), secret.trim()); val r = signedRequest(region.baseUrl, "/v1.0/devices/${deviceId.trim()}", "GET", clientId.trim(), secret.trim(), tk, null); val res = r.optJSONObject("result") ?: JSONObject(); res.optString("ip", "") to res.optBoolean("online", false) } }

    suspend fun deviceStatus(
        region: TuyaRegion,
        clientId: String,
        secret: String,
        deviceId: String
    ): Result<Map<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = clientId.trim()
            val cleanSecret = secret.trim()
            val id = deviceId.trim()
            val (accessToken, _) = fetchToken(region.baseUrl, cleanId, cleanSecret)
            val out = linkedMapOf<String, String>()

            val v1 = signedRequest(
                baseUrl = region.baseUrl,
                pathAndQuery = "/v1.0/devices/$id/status",
                method = "GET",
                clientId = cleanId,
                secret = cleanSecret,
                accessToken = accessToken,
                body = null
            )
            if (v1.optBoolean("success", false)) {
                val arr = v1.optJSONArray("result") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    out[o.optString("code")] = o.opt("value")?.toString() ?: ""
                }
                return@runCatching out
            }

            val v2 = signedRequest(
                baseUrl = region.baseUrl,
                pathAndQuery = "/v2.0/cloud/thing/$id/shadow/properties",
                method = "GET",
                clientId = cleanId,
                secret = cleanSecret,
                accessToken = accessToken,
                body = null
            )
            if (!v2.optBoolean("success", false)) {
                error(
                    "Tuya Fehler (${v1.optInt("code", -1)}): ${v1.optString("msg", "Unbekannt")} " +
                            "| v2 (${v2.optInt("code", -1)}): ${v2.optString("msg", "Unbekannt")}"
                )
            }
            val props = v2.optJSONObject("result")?.optJSONArray("properties") ?: JSONArray()
            for (i in 0 until props.length()) {
                val o = props.getJSONObject(i)
                out[o.optString("code")] = o.opt("value")?.toString() ?: ""
            }
            out
        }
    }

    /** Einheit und Skalierung jedes Messwerts, damit die Rohwerte umgerechnet werden können. */
    suspend fun deviceSpecs(
        region: TuyaRegion,
        clientId: String,
        secret: String,
        deviceId: String
    ): Result<Map<String, SpecInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = clientId.trim()
            val cleanSecret = secret.trim()
            val (accessToken, _) = fetchToken(region.baseUrl, cleanId, cleanSecret)
            val root = signedRequest(
                baseUrl = region.baseUrl,
                pathAndQuery = "/v1.0/devices/${deviceId.trim()}/specifications",
                method = "GET",
                clientId = cleanId,
                secret = cleanSecret,
                accessToken = accessToken,
                body = null
            )
            if (!root.optBoolean("success", false)) {
                error("Tuya Fehler (${root.optInt("code", -1)}): ${root.optString("msg", "Unbekannt")}")
            }
            val result = root.optJSONObject("result") ?: JSONObject()
            val arr = result.optJSONArray("status") ?: JSONArray()
            val out = linkedMapOf<String, SpecInfo>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val values = runCatching { JSONObject(o.optString("values", "{}")) }
                    .getOrDefault(JSONObject())
                out[o.optString("code")] = SpecInfo(
                    unit = values.optString("unit", ""),
                    scale = values.optInt("scale", 0)
                )
            }
            out
        }
    }

    private fun fetchToken(baseUrl: String, clientId: String, secret: String): Pair<String, String> {
        val root = signedRequest(
            baseUrl = baseUrl,
            pathAndQuery = "/v1.0/token?grant_type=1",
            method = "GET",
            clientId = clientId,
            secret = secret,
            accessToken = null,
            body = null
        )
        if (!root.optBoolean("success", false)) {
            val code = root.optInt("code", -1)
            val msg = root.optString("msg", "Token-Abruf fehlgeschlagen")
            error("Tuya Auth Fehler ($code): $msg")
        }
        val res = root.optJSONObject("result") ?: error("Leere Token-Antwort")
        val token = res.optString("access_token")
        val uid = res.optString("uid")
        require(token.isNotEmpty()) { "Kein Access-Token erhalten" }
        return token to uid
    }

    private fun resolveHomeIds(
        baseUrl: String,
        clientId: String,
        secret: String,
        accessToken: String,
        uidOrDeviceOrHomeId: String
    ): List<String> {
        if (uidOrDeviceOrHomeId.isBlank()) return emptyList()

        if (uidOrDeviceOrHomeId.all { it.isDigit() }) {
            return listOf(uidOrDeviceOrHomeId)
        }

        val homesByUid = runCatching {
            val root = signedRequest(
                baseUrl = baseUrl,
                pathAndQuery = "/v1.0/users/$uidOrDeviceOrHomeId/homes",
                method = "GET",
                clientId = clientId,
                secret = secret,
                accessToken = accessToken,
                body = null
            )
            if (root.optBoolean("success", false)) {
                val arr = root.optJSONArray("result") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.opt("home_id")?.toString().orEmpty()
                        if (id.isNotBlank()) add(id)
                    }
                }
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        if (homesByUid.isNotEmpty()) return homesByUid

        val deviceInfo = runCatching {
            signedRequest(
                baseUrl = baseUrl,
                pathAndQuery = "/v1.0/devices/$uidOrDeviceOrHomeId",
                method = "GET",
                clientId = clientId,
                secret = secret,
                accessToken = accessToken,
                body = null
            )
        }.getOrNull()

        if (deviceInfo != null && deviceInfo.optBoolean("success", false)) {
            val res = deviceInfo.optJSONObject("result")
            val ownerId = res?.opt("owner_id")?.toString().orEmpty()
            if (ownerId.isNotBlank()) return listOf(ownerId)

            val deviceUid = res?.optString("uid").orEmpty()
            if (deviceUid.isNotBlank()) {
                return resolveHomeIds(baseUrl, clientId, secret, accessToken, deviceUid)
            }
        }

        return emptyList()
    }

    private fun fetchV1Scenes(
        baseUrl: String,
        clientId: String,
        secret: String,
        accessToken: String,
        homeId: String
    ): List<TuyaScene> {
        val root = runCatching {
            signedRequest(
                baseUrl = baseUrl,
                pathAndQuery = "/v1.0/homes/$homeId/scenes",
                method = "GET",
                clientId = clientId,
                secret = secret,
                accessToken = accessToken,
                body = null
            )
        }.getOrNull() ?: return emptyList()

        if (!root.optBoolean("success", false)) return emptyList()
        val arr = root.optJSONArray("result") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("scene_id").ifBlank { obj.optString("id") }
                val name = obj.optString("name", "Szene")
                if (id.isNotBlank()) {
                    add(TuyaScene(sceneId = id, name = name, homeId = homeId, isV2Rule = false))
                }
            }
        }
    }

    private fun fetchV2Scenes(
        baseUrl: String,
        clientId: String,
        secret: String,
        accessToken: String,
        homeId: String
    ): List<TuyaScene> {
        val root = runCatching {
            signedRequest(
                baseUrl = baseUrl,
                pathAndQuery = "/v2.0/cloud/scene/rule?space_id=$homeId",
                method = "GET",
                clientId = clientId,
                secret = secret,
                accessToken = accessToken,
                body = null
            )
        }.getOrNull() ?: return emptyList()

        if (!root.optBoolean("success", false)) return emptyList()
        val resultObj = root.optJSONObject("result")
        val arr = resultObj?.optJSONArray("list") ?: root.optJSONArray("result") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { obj.optString("rule_id") }
                val name = obj.optString("name", "Szene")
                if (id.isNotBlank()) {
                    add(TuyaScene(sceneId = id, name = name, homeId = homeId, isV2Rule = true))
                }
            }
        }
    }

    private fun signedRequest(
        baseUrl: String,
        pathAndQuery: String,
        method: String,
        clientId: String,
        secret: String,
        accessToken: String?,
        body: String?
    ): JSONObject {
        val t = System.currentTimeMillis().toString()
        val contentSha = sha256Hex(body.orEmpty())
        val stringToSign = "$method\n$contentSha\n\n$pathAndQuery"
        val signPayload = if (accessToken != null) {
            clientId + accessToken + t + stringToSign
        } else {
            clientId + t + stringToSign
        }
        val sign = hmacSha256UpperHex(secret, signPayload)

        val conn = (URL("$baseUrl$pathAndQuery").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("client_id", clientId)
            setRequestProperty("sign", sign)
            setRequestProperty("t", t)
            setRequestProperty("sign_method", "HMAC-SHA256")
            if (accessToken != null) {
                setRequestProperty("access_token", accessToken)
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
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
            if (text.isBlank()) {
                error("HTTP Fehler ${conn.responseCode}")
            }
            JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun fetchEnergyStats(region: TuyaRegion, clientId: String, secret: String, deviceId: String, statType: String, startKey: String, endKey: String): Map<String, Double> = withContext(Dispatchers.IO) {
        val id = clientId.trim(); val sec = secret.trim(); val dev = deviceId.trim()
        if (id.isEmpty() || sec.isEmpty() || dev.isEmpty()) return@withContext emptyMap()
        val token = runCatching { fetchToken(region.baseUrl, id, sec).first }.getOrNull() ?: return@withContext emptyMap()
        val out = linkedMapOf<String, Double>()
        for (code in listOf("add_ele", "total_forward_energy", "totalenergy1", "total_energy1")) {
            for (path in listOf("/v1.0/devices/$dev/statistics/$statType?code=$code&start_$statType=$startKey&end_$statType=$endKey&stat_type=sum", "/v1.0/iot-03/devices/$dev/statistics/$statType?code=$code&start_$statType=$startKey&end_$statType=$endKey&stat_type=sum")) {
                val root = runCatching { signedRequest(region.baseUrl, path, "GET", id, sec, token, null) }.getOrNull() ?: continue
                if (!root.optBoolean("success", false)) continue
                val res = root.optJSONObject("result") ?: continue
                val obj = res.optJSONObject(statType) ?: res
                val keys = obj.keys()
                while (keys.hasNext()) { val k = keys.next(); val v = obj.optString(k, "").toDoubleOrNull(); if (v != null && v > 0.0) out[k] = v }
                if (out.isNotEmpty()) return@withContext out
            }
        }
        out
    }
    suspend fun fetchLastTriggerReason(region: TuyaRegion, clientId: String, secret: String, deviceId: String): String = withContext(Dispatchers.IO) {
        val id = clientId.trim(); val sec = secret.trim(); val dev = deviceId.trim()
        if (id.isEmpty() || sec.isEmpty() || dev.isEmpty()) return@withContext "Unbekannt"
        val token = runCatching { fetchToken(region.baseUrl, id, sec).first }.getOrNull() ?: return@withContext "Unbekannt"
        val details = runCatching { deviceDetails(region, id, sec, dev).getOrNull() }.getOrNull()
        if (details != null && !details.second) return@withContext "Gerät Offline / Strom- oder WLAN-Verlust"

        val endMs = System.currentTimeMillis()
        val startMs = endMs - 24L * 3600L * 1000L
        val path = "/v1.0/devices/$dev/logs?type=1,2,3,4,5,6,7&start_time=$startMs&end_time=$endMs&size=5"
        val root = runCatching { signedRequest(region.baseUrl, path, "GET", id, sec, token, null) }.getOrNull()
        val logs = root?.optJSONObject("result")?.optJSONArray("logs")
        if (logs != null && logs.length() > 0) {
            val top = logs.getJSONObject(0)
            val evFrom = top.optString("event_from", "").lowercase()
            val code = top.optString("code", "")
            val valStr = top.optString("value", "")
            val sourceTxt = when {
                evFrom.contains("key") || evFrom.contains("local") || evFrom.contains("phys") -> "Physischer Knopf am Gerät"
                evFrom.contains("timer") || evFrom.contains("sched") -> "Zeitplan / Timer"
                evFrom.contains("scene") || evFrom.contains("auto") -> "Smart-Life Szene / Automation"
                evFrom.contains("app") || evFrom.contains("cloud") -> "Smart-Life App / Cloud"
                evFrom.contains("alarm") || code.contains("over") -> "Überlast-/Schutzabschaltung"
                evFrom.isNotBlank() -> "Extern ($evFrom)"
                else -> "Gerät / Cloud ($code=$valStr)"
            }
            return@withContext sourceTxt
        }
        "Extern (Knopf, Timer oder Stromunterbrechung)"
    }

    suspend fun sendRawCommand(region: TuyaRegion, clientId: String, secret: String, deviceId: String, code: String, value: Any): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val id = clientId.trim(); val sec = secret.trim(); val dev = deviceId.trim()
            val token = fetchToken(region.baseUrl, id, sec).first
            val cmd = JSONObject().put("code", code).put("value", value)
            val body = JSONObject().put("commands", JSONArray().put(cmd)).toString()
            val root = signedRequest(region.baseUrl, "/v1.0/iot-03/devices/$dev/commands", "POST", id, sec, token, body)
            if (!root.optBoolean("success", false)) error(root.optString("msg", "Befehl fehlgeschlagen"))
        }
    }

    data class TuyaTimerItem(val id: String, val time: String, val loops: String, val turnOn: Boolean, val enabled: Boolean)

    suspend fun fetchDeviceTimers(region: TuyaRegion, clientId: String, secret: String, deviceId: String): List<TuyaTimerItem> = withContext(Dispatchers.IO) {
        runCatching {
            val id = clientId.trim(); val sec = secret.trim(); val dev = deviceId.trim()
            val token = fetchToken(region.baseUrl, id, sec).first
            val root = signedRequest(region.baseUrl, "/v1.0/devices/$dev/timers", "GET", id, sec, token, null)
            val arr = root.optJSONArray("result") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val cat = arr.getJSONObject(i)
                    val groups = cat.optJSONArray("groups") ?: continue
                    for (g in 0 until groups.length()) {
                        val grp = groups.getJSONObject(g)
                        val timers = grp.optJSONArray("timers") ?: continue
                        for (t in 0 until timers.length()) {
                            val item = timers.getJSONObject(t)
                            val dps = item.optJSONObject("dps")
                            val firstKey = dps?.keys()?.asSequence()?.firstOrNull()
                            val turnOn = if (firstKey != null) dps.optBoolean(firstKey, false) else false
                            add(TuyaTimerItem(
                                id = item.optString("timer_id", grp.optString("id", "$t")),
                                time = item.optString("time", "00:00"),
                                loops = item.optString("loops", "0000000"),
                                turnOn = turnOn,
                                enabled = item.optInt("status", 1) == 1
                            ))
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun setDeviceTimerStatus(region: TuyaRegion, clientId: String, secret: String, deviceId: String, timerId: String, enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val id = clientId.trim(); val sec = secret.trim(); val dev = deviceId.trim()
            val token = fetchToken(region.baseUrl, id, sec).first
            val body = JSONObject().put("status", if (enabled) 1 else 0).toString()
            val root = signedRequest(region.baseUrl, "/v1.0/devices/$dev/timers/$timerId", "PUT", id, sec, token, body)
            root.optBoolean("success", false)
        }.getOrDefault(false)
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun hmacSha256UpperHex(secret: String, data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val bytes = mac.doFinal(data.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02X".format(it) }
    }
}