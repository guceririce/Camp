package de.pr.camp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.pow

object PowerMeterStore {
    private const val PREFS = "camp_power_meter"
    private const val KEY = "device_id"
    private const val KEY_CACHE = "cached_rows"
    private const val KEY_CUSTOM_WARN = "custom_warn_watts"

    fun load(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""

    fun save(context: Context, id: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY, id)
        }
    }

    fun loadCustomWarnWatts(context: Context): Double? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CUSTOM_WARN, null)?.trim()?.toDoubleOrNull()?.takeIf { it > 0.0 }

    fun saveCustomWarnWatts(context: Context, watts: Double?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            if (watts != null && watts > 0.0) putString(KEY_CUSTOM_WARN, watts.toInt().toString()) else remove(KEY_CUSTOM_WARN)
        }
    }

    fun loadCachedRows(context: Context): List<MeterRow> {
        val raw =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CACHE, null)
                ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        MeterRow(
                            code = o.optString("code"),
                            raw = o.optString("raw"),
                            display = o.optString("display"),
                            unit = o.optString("unit")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCachedRows(context: Context, rows: List<MeterRow>) {
        val arr = JSONArray()
        rows.forEach { r ->
            arr.put(
                JSONObject()
                    .put("code", r.code)
                    .put("raw", r.raw)
                    .put("display", r.display)
                    .put("unit", r.unit)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY_CACHE, arr.toString())
        }
    }
}

data class MeterRow(
    val code: String,
    val raw: String,
    val display: String,
    val unit: String
)

suspend fun inspectActivePlugs(context: Context, config: CockpitConfig): String {
    val plugs = MyDeviceStore.load(context)
    if (plugs.isEmpty() || !config.isTuyaConfigured) return ""
    val active = mutableListOf<String>()
    for (plug in plugs) {
        val st = TuyaCloudClient.deviceStatus(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, plug.id).getOrNull() ?: continue
        val isOn = st[plug.switchCode]?.equals("true", ignoreCase = true) == true
        val rawW = st.entries.firstOrNull { it.key.lowercase() in listOf("cur_power", "power", "active_power") }?.value?.toDoubleOrNull()
        if (isOn || (rawW != null && rawW > 50.0)) {
            val wTxt = if (rawW != null && rawW > 0.0) " ( W)" else ""
            active += ""
        }
    }
    return if (active.isEmpty()) "Keine aktiven Plugs" else "Aktive Plugs: "
}

@Composable
fun PowerMeterCard(
    config: CockpitConfig,
    card: Color,
    txt: Color,
    sub: Color,
    accent: Color
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tiles = LocalTileTokens.current
    val lang = LocalAppLang.current
    fun l(de: String, eng: String): String = translateText(lang, de, eng)

    var deviceId by remember { mutableStateOf(PowerMeterStore.load(context)) }
    var customWarn by remember { mutableStateOf(PowerMeterStore.loadCustomWarnWatts(context)) }
    var rows by remember { mutableStateOf(PowerMeterStore.loadCachedRows(context)) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var showIdDialog by remember { mutableStateOf(false) }
    var showAllCodes by remember { mutableStateOf(false) }
    var warnAlertSent by remember { mutableStateOf(false) }

    suspend fun refreshMeter(targetId: String = deviceId.trim()) {
        if (targetId.isBlank() || !config.isTuyaConfigured) return
        loading = true
        error = null
        val statusRes = TuyaCloudClient.deviceStatus(
            region = config.tuyaRegion,
            clientId = config.tuyaClientId,
            secret = config.tuyaClientSecret,
            deviceId = targetId
        )
        val specs = TuyaCloudClient.deviceSpecs(
            region = config.tuyaRegion,
            clientId = config.tuyaClientId,
            secret = config.tuyaClientSecret,
            deviceId = targetId
        ).getOrNull() ?: emptyMap()
        loading = false

        statusRes.onSuccess { map ->
            val parsed = map.map { (code, raw) ->
                formatMeterRow(code, raw, specs[code])
            }
            rows = parsed
            PowerMeterStore.saveCachedRows(context, parsed); metricWatts(parsed, listOf("totalenergy1", "total_energy1", "total_forward_energy", "add_ele"))?.let { EnergyHistoryStore.record(context, it) }

            val powerWatts = metricWatts(parsed, listOf("cur_power", "power", "active_power"))
            val warnWatts =
                customWarn ?: PowerMeterStore.loadCustomWarnWatts(context) ?: metricWatts(parsed, listOf("warn_power", "warnpower", "alarm_power")) ?: 500.0
            if (powerWatts != null) {
                if (powerWatts > warnWatts && !warnAlertSent) {
                    warnAlertSent = true
                    val msg = l(
                        "Leistung ${powerWatts.toInt()} W über Limit (${warnWatts.toInt()} W)",
                        "Power ${powerWatts.toInt()} W over limit (${warnWatts.toInt()} W)"
                    )
                    AppLog.add(context, l("Stromzähler", "Power meter"), msg, ok = false)
                    AppNotifier.show(context, l("Stromwarnung", "Power alert"), msg)
                } else if (powerWatts < (warnWatts - 20.0).coerceAtLeast(0.0)) {
                    warnAlertSent = false
                }
            }
        }.onFailure { e ->
            error = e.message ?: l("Abruf fehlgeschlagen", "Read failed")
        }
    }

    LaunchedEffect(deviceId, config.tuyaClientId, config.tuyaClientSecret, config.tuyaRegion) {
        if (deviceId.isNotBlank() && config.isTuyaConfigured) {
            refreshMeter(deviceId.trim())
        }
    }

    val powerText = findMetric(rows, listOf("cur_power", "power", "active_power"), "W")
    val totalEnergyText = findMetric(
        rows,
        listOf("totalenergy1", "total_energy1", "total_forward_energy", "add_ele"),
        "kWh"
    )
    val warnPowerText = customWarn?.let { "${it.toInt()} W" } ?: findMetric(rows, listOf("warn_power", "warnpower", "alarm_power"), "W") ?: "500 W"

    val hasData = rows.isNotEmpty()
    val warm = tiles.warmAccent

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (hasData) tiles.cardOn else card,
        border = BorderStroke(1.dp, if (hasData) tiles.borderOn else tiles.borderOff),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable {
                if (deviceId.isBlank()) {
                    showIdDialog = true
                } else if (config.isTuyaConfigured && !loading) {
                    scope.launch { refreshMeter() }
                }
            }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(warm.copy(alpha = if (hasData) 0.22f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = if (hasData) warm else sub,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = l("Stromzähler", "Power meter"),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                            color = txt,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                deviceId.isBlank() -> l("Tippen zum Einrichten", "Tap to set up")
                                !config.isTuyaConfigured -> l(
                                    "Tuya Cloud fehlt",
                                    "Tuya Cloud missing"
                                )

                                else -> l("Garten & Caravan", "Garden & caravan")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = sub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(tiles.powerBgOff)
                            .clickable { showIdDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = l("Zähler-ID", "Meter ID"),
                            tint = sub,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f))
                            .clickable(enabled = !loading && deviceId.isNotBlank() && config.isTuyaConfigured) {
                                scope.launch { refreshMeter() }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = accent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = l("Aktualisieren", "Refresh"),
                                tint = accent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MeterPill(
                    modifier = Modifier.weight(1f),
                    label = l("Leistung", "Power"),
                    value = powerText ?: "-- W",
                    valueColor = if (powerText != null) warm else sub,
                    bg = card,
                    sub = sub
                )
                MeterPill(
                    modifier = Modifier.weight(1f),
                    label = l("Gesamt", "Total"),
                    value = totalEnergyText ?: "-- kWh",
                    valueColor = txt,
                    bg = card,
                    sub = sub
                )
                MeterPill(
                    modifier = Modifier.weight(1f),
                    label = l("Warnung (Tippen)", "Warn (Tap)"),
                    value = warnPowerText,
                    valueColor = if (warnPowerText != null) SmartThingsVivid.Coral else sub,
                    bg = card,
                    sub = sub
                )
            }
            error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = SmartThingsVivid.Coral
                )
            }
            if (rows.isNotEmpty()) {
                Text(
                    text = if (showAllCodes) l(
                        "Werte ausblenden",
                        "Hide all values"
                    ) else l("Alle Werte (${rows.size})", "All values (${rows.size})"),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.clickable { showAllCodes = !showAllCodes }
                )
            }
            if (showAllCodes) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    rows.forEach { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = r.code,
                                style = MaterialTheme.typography.labelMedium,
                                color = sub,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${r.display} ${r.unit}".trim(),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = txt
                            )
                        }
                    }
                }
            }
            val activeLimit = (customWarn ?: 500.0).toInt()
            androidx.compose.foundation.lazy.LazyRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(10) { idx ->
                    val step = (idx + 1) * 500
                    val sel = activeLimit == step
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) warm.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, if (sel) warm else Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                            customWarn = step.toDouble()
                            PowerMeterStore.saveCustomWarnWatts(context, step.toDouble())
                            warnAlertSent = false
                            context.getSharedPreferences("camp_power_alert_bg", android.content.Context.MODE_PRIVATE).edit().putBoolean("sent", false).apply()
                        }
                    ) { Text("$step W", style = MaterialTheme.typography.labelMedium, color = if (sel) warm else sub, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                }
            }
            val curKwhVal = metricWatts(rows, listOf("totalenergy1", "total_energy1", "total_forward_energy", "add_ele"))
            EnergyStatsSection(currentTotalKwh = curKwhVal, config = config, deviceId = deviceId.trim(), accent = warm, subColor = sub, textColor = txt)
        }
    }
    if (showIdDialog) {
        var draftId by remember(deviceId) { mutableStateOf(deviceId) }
        AlertDialog(
            onDismissRequest = { showIdDialog = false },
            containerColor = card,
            titleContentColor = txt,
            textContentColor = sub,
            title = { Text(l("Stromzähler-ID", "Power meter ID")) },
            text = {
                OutlinedTextField(
                    value = draftId,
                    onValueChange = { draftId = it },
                    label = { Text(l("Tuya Geräte-ID", "Tuya device ID")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = draftId.trim()
                        deviceId = clean
                        PowerMeterStore.save(context, clean)
                        showIdDialog = false
                        if (clean.isNotBlank() && config.isTuyaConfigured) {
                            scope.launch { refreshMeter(clean) }
                        }
                    }
                , colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF0F172A)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp)) }
            },
            dismissButton = { Spacer(Modifier.width(8.dp));
                Button(onClick = { showIdDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) }
            }
        )
    }
}

@Composable
private fun MeterPill(
    modifier: Modifier,
    label: String,
    value: String,
    valueColor: Color,
    bg: Color,
    sub: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
            color = sub,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatMeterRow(code: String, raw: String, spec: SpecInfo?): MeterRow {
    val number = raw.toDoubleOrNull() ?: return MeterRow(code, raw, raw, spec?.unit.orEmpty())
    val lower = code.lowercase()
    if ("warn" in lower && "power" in lower) {
        return MeterRow(code, raw, String.format(Locale.GERMANY, "%.0f", number), "W")
    }
    if ("totalenergy" in lower || "total_energy" in lower) {
        val baseScale = spec?.scale ?: 2
        val shifted = number / 10.0.pow(baseScale + 1)
        val unit = spec?.unit.orEmpty().ifBlank { "kWh" }
        return MeterRow(code, raw, String.format(Locale.GERMANY, "%.2f", shifted), unit)
    }
    val fallbackScale = when {
        "voltage" in lower -> 1
        "current" in lower -> 3
        "power" in lower -> 1
        "ele" in lower || "energy" in lower -> 2
        else -> 0
    }
    val scale = spec?.scale ?: fallbackScale
    val rawUnit = spec?.unit.orEmpty()
    val scaled = number / 10.0.pow(scale)
    return if (rawUnit.equals("mA", ignoreCase = true)) {
        val amps = number / 1000.0
        MeterRow(code, raw, String.format(Locale.GERMANY, "%.2f", amps), "A")
    } else {
        val decimals = when {
            "voltage" in lower -> 1
            "power" in lower -> 0
            else -> 2
        }
        val unit = rawUnit.ifBlank {
            when {
                "voltage" in lower -> "V"
                "current" in lower -> "A"
                "power" in lower -> "W"
                "ele" in lower || "energy" in lower -> "kWh"
                else -> ""
            }
        }
        MeterRow(code, raw, String.format(Locale.GERMANY, "%.${decimals}f", scaled), unit)
    }
}

internal fun findMetric(rows: List<MeterRow>, keys: List<String>, fallbackUnit: String): String? {
    val match = keys.firstNotNullOfOrNull { key ->
        rows.firstOrNull { it.code.equals(key, ignoreCase = true) }
    } ?: rows.firstOrNull { row ->
        keys.any { key -> row.code.contains(key, ignoreCase = true) }
    } ?: return null

    val unit = match.unit.ifBlank { fallbackUnit }
    return "${match.display} $unit".trim()
}

private fun metricWatts(rows: List<MeterRow>, keys: List<String>): Double? {
    val match = keys.firstNotNullOfOrNull { key ->
        rows.firstOrNull { it.code.equals(key, ignoreCase = true) }
    } ?: rows.firstOrNull { row ->
        keys.any { key -> row.code.contains(key, ignoreCase = true) }
    } ?: return null

    return match.display.replace(".", "").replace(",", ".").toDoubleOrNull()
}

