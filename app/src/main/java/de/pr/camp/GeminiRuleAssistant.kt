package de.pr.camp

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.DayOfWeek
import java.util.UUID

object GeminiRuleClient {
    private const val PREFS = "camp_gemini"
    private const val KEY_API = "api_key"

    fun loadApiKey(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_API, "") ?: ""

    fun saveApiKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY_API, key.trim()) }
    }

    suspend fun analyzeHamaAndLogs(context: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = loadApiKey(context).trim()
            require(apiKey.isNotEmpty()) { "Bitte zuerst Gemini API-Key hinterlegen." }
            val cfg = CockpitConfigStore.load(context)
            val hama = MyDeviceStore.load(context).firstOrNull { it.name.contains("Hama", ignoreCase = true) }
            val hamaDetails = if (hama != null && cfg.isTuyaConfigured) {
                val st = TuyaCloudClient.deviceStatus(cfg.tuyaRegion, cfg.tuyaClientId, cfg.tuyaClientSecret, hama.id).getOrNull()
                val rawReason = TuyaCloudClient.fetchLastTriggerReason(cfg.tuyaRegion, cfg.tuyaClientId, cfg.tuyaClientSecret, hama.id)
                "Hama-Status: $st | Letzter Tuya-Trigger: $rawReason"
            } else "Hama-Plug nicht gefunden"

            val recentLogs = AppLog.all(context).take(35).joinToString("\n") {
                "[${java.text.SimpleDateFormat("dd.MM HH:mm:ss", java.util.Locale.GERMANY).format(java.util.Date(it.timeMillis))}] ${it.source}: ${it.message} (ok=${it.ok})"
            }

            val prompt = """
Analysiere diese Wohnwagen-Logs und Tuya-Daten auf Deutsch (kurz, klar, max. 5 Sätze).
Hauptfrage: Warum geht der HamaSmart_Plug (an dem der 1000W Heidenfeld Heizstrahler hängt) immer wieder aus, und was passiert rund um die Schaltvorgänge?
Nenne die wahrscheinlichste technische Ursache (z.B. Überlast-/Überhitzungsschutz bei ~1180W, Relais-Status nach WLAN/Stromverlust, Timer/Inching in Smart Life oder Tuya-Event) und einen konkreten Lösungsschritt.

$hamaDetails

Letzte Log-Einträge:
$recentLogs
""".trimIndent()

            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                }))
            }
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                doOutput = true
                connectTimeout = 30000
                readTimeout = 45000
            }
            conn.outputStream.use { it.write(bodyJson.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val respStr = (if (code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
            if (code !in 200..299) error("Gemini HTTP $code: $respStr")

            JSONObject(respStr)
                .getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
                .getString("text").trim()
        }
    }

    suspend fun createRuleFromPrompt(context: Context, prompt: String): Result<Rule> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = loadApiKey(context).trim()
            require(apiKey.isNotEmpty()) { "Bitte zuerst deinen Gemini API-Key hinterlegen (Schlüssel-Symbol)." }
            val devices = MyDeviceStore.load(context)
            val devDesc = devices.joinToString("\n") { "- id=\"${it.id}\", name=\"${it.name}\", code=\"${it.switchCode}\"" }

            val sysPrompt = """
Du bist der Automations-Assistent für eine Wohnwagen-App. Wandle den deutschen Wunsch des Nutzers in EINE gültige JSON-Regel um.
Antworte AUSSCHLIESSLICH mit reinem JSON (ohne Markdown-Backticks, ohne Erklärtext).
Verfügbare Smart-Life-Geräte:
$devDesc

Verfügbare Hauptaktionen (actions): "HEIDENFELD_ON", "HEIDENFELD_OFF", "CHROMECAST"
Verfügbare Trigger (trigger): "TIME" (feste Uhrzeit), "SUNRISE" (Sonnenaufgang), "SUNSET" (Sonnenuntergang)
Wochentage (days): ["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"] (Standard: alle 7 Tage)

JSON-Format:
{
  "name": "Kurzer deutscher Titel",
  "trigger": "TIME",
  "hour": 21,
  "minute": 30,
  "sunOffsetMinutes": 0,
  "days": ["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"],
  "actions": [],
  "deviceActions": [
    {"deviceId": "ID_AUS_LISTE", "deviceName": "NAME_AUS_LISTE", "switchCode": "switch_1", "turnOn": true}
  ],
  "endHour": 23,
  "endMinute": 0
}
Hinweise:
- Wenn kein Ausschalten gewünscht ist, setze "endHour": null, "endMinute": null.
- Wenn "Heidenfeld" geschaltet werden soll, nutze "actions": ["HEIDENFELD_ON"] oder ["HEIDENFELD_OFF"].
- Ordne Gerätenamen (auch bei Tippfehlern wie "outer light", "kochplatte", "hama") exakt der passenden deviceId aus der Liste zu.
""".trimIndent()

            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", "$sysPrompt\n\nNutzerwunsch: $prompt")))
                }))
            }

                                    bodyJson.put("generationConfig", JSONObject().apply {
                put("temperature", 0.1)
                put("responseMimeType", "application/json")
            })
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                doOutput = true
                connectTimeout = 30000
                readTimeout = 45000
            }
            conn.outputStream.use { it.write(bodyJson.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val respStr = (if (code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
            if (code !in 200..299) error("Gemini HTTP $code: $respStr")

            val rawText = JSONObject(respStr)
                .getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
                .getString("text")
                .replace("`json", "").replace("`", "").trim()

            val o = JSONObject(rawText)
            val trig = runCatching { TriggerType.valueOf(o.optString("trigger", "TIME")) }.getOrDefault(TriggerType.TIME)
            val daysArr = o.optJSONArray("days")
            val daysSet = if (daysArr != null && daysArr.length() > 0) {
                (0 until daysArr.length()).mapNotNull { runCatching { DayOfWeek.valueOf(daysArr.getString(it)) }.getOrNull() }.toSet()
            } else DayOfWeek.entries.toSet()

            val actArr = o.optJSONArray("actions")
            val acts = if (actArr != null) {
                (0 until actArr.length()).mapNotNull { runCatching { ActionSlot.valueOf(actArr.getString(it)) }.getOrNull() }
            } else emptyList()

            val devArr = o.optJSONArray("deviceActions")
            val devActs = if (devArr != null) {
                (0 until devArr.length()).mapNotNull { idx ->
                    val d = devArr.optJSONObject(idx) ?: return@mapNotNull null
                    val dId = d.optString("deviceId", "")
                    val known = devices.firstOrNull { it.id == dId }
                    if (dId.isBlank()) null else DeviceRuleAction(
                        deviceId = dId,
                        deviceName = known?.name ?: d.optString("deviceName", "Gerät"),
                        switchCode = known?.switchCode ?: d.optString("switchCode", "switch_1"),
                        turnOn = d.optBoolean("turnOn", true)
                    )
                }
            } else emptyList()

            Rule(
                id = UUID.randomUUID().toString(),
                name = o.optString("name", prompt.take(32)),
                enabled = true,
                trigger = trig,
                hour = o.optInt("hour", 20).coerceIn(0, 23),
                minute = o.optInt("minute", 0).coerceIn(0, 59),
                days = daysSet.ifEmpty { DayOfWeek.entries.toSet() },
                actions = acts,
                sunOffsetMinutes = o.optInt("sunOffsetMinutes", 0),
                deviceActions = devActs,
                endHour = if (o.isNull("endHour")) null else o.optInt("endHour").coerceIn(0, 23),
                endMinute = if (o.isNull("endMinute")) null else o.optInt("endMinute").coerceIn(0, 59)
            )
        }
    }
}
@Composable
fun GeminiRuleCard(onRuleCreated: (Rule) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var promptText by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var showKeyDialog by remember { mutableStateOf(false) }
    var hasKey by remember { mutableStateOf(GeminiRuleClient.loadApiKey(context).isNotBlank()) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF131C2E),
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                    Text("Gemini Routinen-Assistent", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = Color.White)
                }
                Button(
                    onClick = { showKeyDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hasKey) Color(0xFF1E293B) else Color(0xFF7F1D1D),
                        contentColor = if (hasKey) Color(0xFF38BDF8) else Color(0xFFFCA5A5)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = "API Key", modifier = Modifier.size(18.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = { Text("z. B. Bei Sonnenuntergang Outer light an, 23 Uhr aus", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = !loading && promptText.isNotBlank(),
                    onClick = {
                        scope.launch {
                            loading = true
                            feedback = "Gemini erstellt Routine..."
                            val res = GeminiRuleClient.createRuleFromPrompt(context, promptText)
                            loading = false
                            res.fold(
                                onSuccess = { rule ->
                                    onRuleCreated(rule)
                                    AppLog.add(context, "Gemini KI", "Routine erstellt: ${rule.name}", ok = true)
                                    feedback = "Routine '${rule.name}' aktiv!"
                                    promptText = ""
                                },
                                onFailure = { err ->
                                    feedback = err.message ?: "Fehler bei Gemini"
                                }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF0F172A)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF0F172A))
                    } else {
                        Icon(Icons.Rounded.Check, contentDescription = "Erstellen", modifier = Modifier.size(20.dp))
                    }
                }
            }

            if (feedback != null) {
                Text(feedback!!, fontSize = 11.5.sp, color = Color(0xFF94A3B8))
            }
        }
    }

    if (showKeyDialog) {
        var draftKey by remember { mutableStateOf(GeminiRuleClient.loadApiKey(context)) }
        AlertDialog(
            onDismissRequest = { showKeyDialog = false },
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Gemini API-Key", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kostenlosen Key unter https://google.com erstellen und hier einfügen:", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    OutlinedTextField(
                        value = draftKey,
                        onValueChange = { draftKey = it },
                        label = { Text("AIza...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        GeminiRuleClient.saveApiKey(context, draftKey)
                        hasKey = draftKey.trim().isNotBlank()
                        showKeyDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF0F172A)),
                    shape = RoundedCornerShape(10.dp)
                ) { Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp)) }
            },
            dismissButton = {
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { showKeyDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)),
                    shape = RoundedCornerShape(10.dp)
                ) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) }
            }
        )
    }
}