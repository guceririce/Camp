package de.pr.camp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import kotlinx.coroutines.launch
import java.util.Locale

data class PillChoice(val key: String, val title: String, val group: String)

object CustomPillStore {
    private const val PREFS = "camp_custom_pills"
    val appEntries = listOf(
        Triple("smartlife", "Smart Life (App öffnen)", listOf("com.tuya.smartlife")),
        Triple("switchbot", "SwitchBot (App öffnen)", listOf("com.theswitchbot.switchbot")),
        Triple("wisemirror", "WiseMirror (Spiegel-App)", listOf("com.smartteam.smartmirror", "com.sagetech.mirroringapp")),
        Triple("eseecloud", "EseeCloud (Kamera Außen)", listOf("com.juanvision.eseecloud30")),
        Triple("cam720", "cam720 (Kamera Innen/Hof)", listOf("com.jooan.qiaoanzhilian.fmr.gp")),
        Triple("mtcam", "MTCam HD (Rückfahrkamera)", listOf("com.rt.mtcamhd")),
        Triple("lotuslamp", "LotusLamp X (LED Streifen)", listOf("com.szelk.ledlamppro", "com.szelk.ledlamp")),
        Triple("tether", "TP-Link Tether (Wohnwagen WLAN)", listOf("com.tplink.tether"))
    )
    fun loadKey(context: Context, slot: Int): String {
        val def = if (slot == 1) "sensor:humidity" else "net:status"
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("pill_$slot", def) ?: def
    }
        fun loadKwhPrice(context: Context): Double =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat("kwh_price", 0.45f).toDouble()
        fun loadKwhOffset(context: Context): Double =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat("kwh_offset", 0f).toDouble()
    fun saveKwhOffset(context: Context, offset: Double) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putFloat("kwh_offset", offset.toFloat()) }
    }
    fun saveKwhPrice(context: Context, price: Double) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putFloat("kwh_price", price.toFloat()) }
    }
    fun loadHidden(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet("hidden_keys", emptySet()) ?: emptySet()
    fun hideKey(context: Context, key: String) {
        val next = loadHidden(context).toMutableSet().apply { add(key) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putStringSet("hidden_keys", next) }
    }
    fun clearHidden(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { remove("hidden_keys") }
    }
    fun saveKey(context: Context, slot: Int, key: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("pill_$slot", key) }
    }
    fun launchApp(context: Context, id: String) {
        val entry = appEntries.firstOrNull { it.first == id } ?: return
        val pm = context.packageManager
        for (pkg in entry.third) {
            val intent = pm.getLaunchIntentForPackage(pkg)
            if (intent != null) { context.startActivity(intent); return }
        }
        Toast.makeText(context, "${entry.second} nicht installiert", Toast.LENGTH_SHORT).show()
    }
    fun allChoices(context: Context): List<PillChoice> { val hidden = loadHidden(context); return buildList {
        add(PillChoice("sensor:humidity", "Luftfeuchtigkeit (%) – SwitchBot", "Klima & Sensoren"))
        add(PillChoice("sensor:temp", "Innentemperatur (°C) – SwitchBot", "Klima & Sensoren"))
        add(PillChoice("thermostat:target", "Thermostat Soll-Temperatur (°C)", "Klima & Sensoren"))
        add(PillChoice("weather:outdoor", "SwitchBot Heiz-Sperre (°C)", "Klima & Sensoren"))
        add(PillChoice("meter:watts", "Aktuelle Leistung (W) – Stromzähler", "Stromzähler"))
        add(PillChoice("meter:limit", "Eingestelltes Watt-Limit (W)", "Stromzähler"))
        add(PillChoice("meter:voltage", "Netzspannung (V) – Stromzähler", "Stromzähler"))
        add(PillChoice("meter:current", "Stromstärke (A) – Stromzähler", "Stromzähler"))
        add(PillChoice("meter:kwh", "Gesamtverbrauch (kWh) – Stromzähler", "Stromzähler"))
        add(PillChoice("meter:cost", "Stromkosten (€) – kWh-Preis wählen", "Stromzähler"))
        add(PillChoice("net:status", "TP-Link & Pixel Hotspot Status", "Netzwerk & System"))
        add(PillChoice("rules:count", "Aktive Automationen (Regeln)", "Netzwerk & System"))
        add(PillChoice("log:last", "Letzter Logbook-Eintrag", "Netzwerk & System"))
        val bt = CampBluetoothHelper.pairedDevices(context)
        if (bt.isEmpty()) add(PillChoice("app:bt_settings", "Bluetooth öffnen (0 Geräte / Berechtigung)", "Bluetooth (Beamer / Audio)"))
        bt.forEach { add(PillChoice("bt:${it.address}", "BT: ${it.name} (Verbinden)", "Bluetooth (Beamer / Audio)")) }
        add(PillChoice("slot:on", "Heidenfeld EIN (Automatik-Aktion)", "Heizung & Hauptaktionen"))
        add(PillChoice("slot:off", "Heidenfeld AUS (Automatik-Aktion)", "Heizung & Hauptaktionen"))
        appEntries.forEach { add(PillChoice("app:${it.first}", it.second, "Kameras & Smart-Home-Apps")) }
        MyDeviceStore.load(context).forEach { add(PillChoice("dev:${it.id}", "Plug: ${it.name} (Schalten)", "Smart Plugs")) }
        SavedSceneStore.load(context).forEach { add(PillChoice("scene:${it.sceneId}", "Szene: ${it.name} (Auslösen)", "Smart-Life-Szenen")) }
    }.filterNot { it.key in hidden } }
}
@Composable
fun CustomStatusPill(
    slot: Int, modifier: Modifier = Modifier, config: CockpitConfig,
    tempReading: SwitchBotTemperatureReading?, cardBg: Color, defaultAccent: Color, onRefreshTemp: () -> Unit
) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    var selectedKey by remember { mutableStateOf(CustomPillStore.loadKey(context, slot)) }
    var showPicker by remember { mutableStateOf(false) }; var btPermTick by remember { mutableIntStateOf(0) }; var hiddenTick by remember { mutableIntStateOf(0) }; val btPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { btPermTick++ }; var showPriceDialog by remember { mutableStateOf(false) }; var showWeatherDialog by remember { mutableStateOf(false) }; var outdoorTemp by remember { mutableStateOf(WeatherGuard.loadCachedOutdoorC(context)) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }
    val meterRows = remember(selectedKey, showPicker) { PowerMeterStore.loadCachedRows(context) }
    LaunchedEffect(selectedKey, showWeatherDialog) { if (selectedKey == "weather:outdoor") outdoorTemp = WeatherGuard.fetchOutdoorTempC(context, config) }

    val display: Triple<String, String, Color> = when {
        selectedKey == "sensor:humidity" -> Triple(tempReading?.humidity?.let { "$it %" } ?: "-- %", "Feuchte", SmartThingsVivid.Cyan)
        selectedKey == "sensor:temp" -> Triple(tempReading?.let { String.format(Locale.GERMANY, "%.1f °C", it.temperatureCelsius) } ?: "--,- °C", "Innen", defaultAccent)
        selectedKey == "weather:outdoor" -> {
            val limit = WeatherGuard.loadMaxOutdoorC(context)
            val tTxt = outdoorTemp?.let { String.format(Locale.GERMANY, "%.1f °C", it) } ?: "--,- °C"
            val blocked = outdoorTemp != null && limit != null && outdoorTemp!! >= limit
            val subTxt = if (limit == null) "SwitchBot (Frei)" else if (blocked) "Sperre >${limit.toInt()}°" else "Limit ${limit.toInt()}°"
            Triple(tTxt, subTxt, if (blocked) SmartThingsVivid.Coral else Color(0xFF10B981))
        }
        selectedKey == "thermostat:target" -> Triple(config.thermostat.toString().substringAfter("=").substringBefore(",").substringBefore(")") + " °C", if (config.thermostat.enabled) "Soll (Aktiv)" else "Soll (Aus)", SmartThingsVivid.Cyan)
        selectedKey == "meter:watts" -> Triple(findMetric(meterRows, listOf("cur_power", "power", "active_power"), "W") ?: "-- W", "Leistung", defaultAccent)
        selectedKey == "meter:limit" -> Triple("${(PowerMeterStore.loadCustomWarnWatts(context) ?: 500.0).toInt()} W", "Watt-Limit", SmartThingsVivid.Coral)
        selectedKey == "meter:voltage" -> Triple(findMetric(meterRows, listOf("cur_voltage", "voltage"), "V") ?: "-- V", "Spannung", SmartThingsVivid.BlueBright)
        selectedKey == "meter:current" -> Triple(findMetric(meterRows, listOf("cur_current", "current"), "A") ?: "-- A", "Strom", SmartThingsVivid.BlueBright)
        selectedKey == "meter:cost" -> {
            val rawKwh = findMetric(meterRows, listOf("totalenergy1", "total_energy1", "total_forward_energy", "add_ele"), "") ?: ""
            val kwhNum = rawKwh.replace(",", ".").replace("[^0-9.]".toRegex(), "").toDoubleOrNull()
            val price = CustomPillStore.loadKwhPrice(context)
            val offset = CustomPillStore.loadKwhOffset(context); val totalKwh = (kwhNum ?: 0.0) + offset; val costTxt = if (kwhNum != null || offset > 0.0) String.format(Locale.GERMANY, "%.2f €", totalKwh * price) else "-- €"
            Triple(costTxt, String.format(Locale.GERMANY, "%.2f €/kWh", price), defaultAccent)
        }
                selectedKey == "meter:kwh" -> {
            val rawKwh = findMetric(meterRows, listOf("totalenergy1", "total_energy1", "total_forward_energy", "add_ele"), "") ?: ""
            val kwhNum = rawKwh.replace(",", ".").replace("[^0-9.]".toRegex(), "").toDoubleOrNull()
            val offset = CustomPillStore.loadKwhOffset(context)
            val txt = if (kwhNum != null) String.format(Locale.GERMANY, "%.1f kWh", kwhNum + offset) else "-- kWh"
            Triple(txt, if (offset > 0.0) "Inkl. +${offset.toInt()} kWh" else "Zähler", SmartThingsVivid.Cyan)
        }
        selectedKey == "net:status" -> {
            val pxOff = context.getSharedPreferences("camp_net_monitor", Context.MODE_PRIVATE).getBoolean("px_off", false)
            val tpOff = context.getSharedPreferences("camp_net_monitor", Context.MODE_PRIVATE).getBoolean("tp_off", false)
            if (pxOff) Triple("Offline", "Pixel WLAN", SmartThingsVivid.Coral) else if (tpOff) Triple("TP-Link!", "Router Off", SmartThingsVivid.Coral) else Triple("Online", "TP-Link · Pixel", Color(0xFF10B981))
        }
        selectedKey == "rules:count" -> {
            val raw = context.getSharedPreferences("camp_rules", Context.MODE_PRIVATE).getString("rules", "") ?: ""
            Triple("${"\"enabled\":true".toRegex().findAll(raw).count()} Aktiv", "Regeln", SmartThingsVivid.BlueBright)
        }
        selectedKey == "log:last" -> {
            val raw = context.getSharedPreferences("camp_log", Context.MODE_PRIVATE).getString("entries", "") ?: ""
            Triple("Logbook", raw.lineSequence().firstOrNull { it.isNotBlank() }?.substringAfter("|", "Logbook")?.take(14) ?: "Leer", SmartThingsVivid.Cyan)
        }
        selectedKey == "slot:on" -> Triple("Heizer EIN", actionFeedback ?: "Tippen: Start", SmartThingsVivid.Coral)
        selectedKey == "slot:off" -> Triple("Heizer AUS", actionFeedback ?: "Tippen: Stop", SmartThingsVivid.BlueBright)
        selectedKey.startsWith("app:") -> {
            val name = CustomPillStore.appEntries.firstOrNull { it.first == selectedKey.removePrefix("app:") }?.second?.substringBefore(" (") ?: "App"
            Triple(name, "App öffnen", SmartThingsVivid.Violet)
        }
        selectedKey.startsWith("bt:") -> {
            val addr = selectedKey.removePrefix("bt:")
            val btDev = CampBluetoothHelper.pairedDevices(context).firstOrNull { it.address.equals(addr, ignoreCase = true) }
            val statusTxt = actionFeedback ?: if (btDev?.connected == true) "Verbunden" else "Tippen: Verb."
            Triple(btDev?.name ?: "Bluetooth", statusTxt, if (btDev?.connected == true) Color(0xFF10B981) else SmartThingsVivid.BlueBright)
        }
        selectedKey.startsWith("dev:") -> {
            val dev = MyDeviceStore.load(context).firstOrNull { it.id == selectedKey.removePrefix("dev:") }
            Triple(dev?.name ?: "Plug", actionFeedback ?: "Tippen: Aus/An", SmartThingsVivid.BlueBright)
        }
        selectedKey.startsWith("scene:") -> {
            val sc = SavedSceneStore.load(context).firstOrNull { it.sceneId == selectedKey.removePrefix("scene:") }
            Triple(sc?.name ?: "Szene", actionFeedback ?: "Tippen: Start", Color(0xFF10B981))
        }
        else -> Triple("Auswählen", "Pill $slot", defaultAccent)
    }
    val (label, sublabel, accent) = display

    StatusBarPill(
        modifier = modifier, label = label, sublabel = sublabel, accent = accent, cardBg = cardBg,
        onClick = {
            when {
                selectedKey == "slot:on" -> scope.launch { actionFeedback = "Läuft..."; actionFeedback = if (ActionRunner.run(context, ActionSlot.HEIDENFELD_ON).isSuccess) "Gesendet" else "Fehler" }
                selectedKey == "slot:off" -> scope.launch { actionFeedback = "Läuft..."; actionFeedback = if (ActionRunner.run(context, ActionSlot.HEIDENFELD_OFF).isSuccess) "Gesendet" else "Fehler" }
                selectedKey.startsWith("app:") -> CustomPillStore.launchApp(context, selectedKey.removePrefix("app:"))
                selectedKey.startsWith("bt:") -> {
                    val addr = selectedKey.removePrefix("bt:")
                    CampBluetoothHelper.toggleConnect(context, addr) { resTxt -> actionFeedback = resTxt }
                }
        selectedKey.startsWith("dev:") -> {
                    val dev = MyDeviceStore.load(context).firstOrNull { it.id == selectedKey.removePrefix("dev:") }
                    if (dev != null && config.isTuyaConfigured) scope.launch {
                        actionFeedback = "Schaltet..."
                        val st = TuyaCloudClient.deviceStatus(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id).getOrNull()
                        val nextOn = st?.get(dev.switchCode)?.equals("true", ignoreCase = true) != true
                        val ok = TuyaCloudClient.switchDevice(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id, dev.switchCode, nextOn).isSuccess
                        actionFeedback = if (ok) (if (nextOn) "An" else "Aus") else "Fehler"
                    } else showPicker = true
                }
                selectedKey.startsWith("scene:") -> {
                    val sc = SavedSceneStore.load(context).firstOrNull { it.sceneId == selectedKey.removePrefix("scene:") }
                    if (sc != null && config.isTuyaConfigured) scope.launch {
                        actionFeedback = "Startet..."
                        val ok = TuyaCloudClient.triggerScene(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, sc.homeId.ifBlank { config.tuyaHomeId }, sc.sceneId, sc.isV2Rule).isSuccess
                        actionFeedback = if (ok) "Gesendet" else "Fehler"
                    } else showPicker = true
                }
                else -> { if (selectedKey.startsWith("sensor:")) onRefreshTemp(); showPicker = true }
            }
        },
        onLongClick = { showPicker = true }
    )

    if (showPicker) {
        val choices = remember(btPermTick, hiddenTick) { CustomPillStore.allChoices(context) }
        AlertDialog(
            onDismissRequest = { showPicker = false }, containerColor = Color(0xFF0F172A), titleContentColor = Color.White, textContentColor = Color(0xFFCBD5E1),
            title = { Text("Pill $slot frei belegen", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Kurzer Tipp: Ausführen/Öffnen • Langer Druck: Pill ändern", fontSize = 11.sp, color = Color(0xFF94A3B8))
                                        if (!CampBluetoothHelper.hasPermission(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Text("Bluetooth (Beamer / Audio)", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1D4ED8).copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                            modifier = Modifier.fillMaxWidth().clickable { btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) }
                        ) {
                            Text("Bluetooth-Geräte (Beamer) jetzt freigeben", fontSize = 13.sp, color = Color.White, modifier = Modifier.padding(10.dp))
                        }
                    }
                    val hiddenCount = remember(hiddenTick) { CustomPillStore.loadHidden(context).size }
                    if (hiddenCount > 0) { Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF1E293B), modifier = Modifier.fillMaxWidth().clickable { CustomPillStore.clearHidden(context); hiddenTick++ }) { Text("Ausgeblendete wiederherstellen ($hiddenCount)", fontSize = 12.sp, color = Color(0xFF38BDF8), modifier = Modifier.padding(10.dp)) } }
                    var lastGroup = ""
                    choices.forEach { ch ->
                        if (ch.group != lastGroup) { lastGroup = ch.group; Text(ch.group, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (ch.key == selectedKey) Color(0xFF10B981).copy(alpha = 0.22f) else Color(0xFF1E293B),
                                border = BorderStroke(1.dp, if (ch.key == selectedKey) Color(0xFF10B981) else Color.Transparent),
                                modifier = Modifier.weight(1f).clickable { selectedKey = ch.key; CustomPillStore.saveKey(context, slot, ch.key); actionFeedback = null; showPicker = false; if (ch.key == "meter:cost") showPriceDialog = true; if (ch.key == "weather:outdoor") showWeatherDialog = true }
                            ) { Text(ch.title, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(10.dp)) }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF7F1D1D),
                                modifier = Modifier.size(38.dp).clickable { CustomPillStore.hideKey(context, ch.key); hiddenTick++ }
                            ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp)) } }
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { showPicker = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) } }
        )
    }
    if (showPriceDialog) {
        var draftPrice by remember { mutableStateOf(String.format(Locale.GERMANY, "%.2f", CustomPillStore.loadKwhPrice(context))) }
        var draftOffset by remember { mutableStateOf(String.format(Locale.GERMANY, "%.0f", CustomPillStore.loadKwhOffset(context))) }
        AlertDialog(
            onDismissRequest = { showPriceDialog = false },
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Stromtarif & Start-Offset", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftPrice,
                        onValueChange = { draftPrice = it },
                        label = { Text("Preis pro kWh in € (z. B. 0,45)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftOffset,
                        onValueChange = { draftOffset = it },
                        label = { Text("Vor-Verbrauch Offset in kWh (z. B. 200)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = draftPrice.trim().replace(",", ".").toDoubleOrNull()
                        val parsedOff = draftOffset.trim().replace(",", ".").toDoubleOrNull()
                        if (parsed != null && parsed >= 0.0) CustomPillStore.saveKwhPrice(context, parsed)
                        if (parsedOff != null && parsedOff >= 0.0) CustomPillStore.saveKwhOffset(context, parsedOff)
                        showPriceDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF0F172A)),
                    shape = RoundedCornerShape(10.dp)
                ) { Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp)) }
            },
            dismissButton = {
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { showPriceDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)),
                    shape = RoundedCornerShape(10.dp)
                ) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) }
            }
        )
    }
    if (showWeatherDialog) {
        val currentLimit = WeatherGuard.loadMaxOutdoorC(context)?.toInt()
        AlertDialog(
            onDismissRequest = { showWeatherDialog = false },
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("SwitchBot Heiz-Sperre", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Heidenfeld-Automatik sperren, sobald SwitchBot-Temperatur über:", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    listOf<Int?>(null, 16, 18, 20, 21, 22, 24, 26).forEach { opt ->
                        val isSel = currentLimit == opt
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) Color(0xFF10B981).copy(alpha = 0.22f) else Color(0xFF1E293B),
                            border = BorderStroke(1.dp, if (isSel) Color(0xFF10B981) else Color.Transparent),
                            modifier = Modifier.fillMaxWidth().clickable {
                                WeatherGuard.saveMaxOutdoorC(context, opt?.toDouble())
                                showWeatherDialog = false
                            }
                        ) {
                            Text(
                                text = if (opt == null) "Aus (Immer heizen erlauben)" else "Sperren ab $opt °C (SwitchBot)",
                                fontSize = 13.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showWeatherDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)),
                    shape = RoundedCornerShape(10.dp)
                ) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) }
            }
        )
    }
}