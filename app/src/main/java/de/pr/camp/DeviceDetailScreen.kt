package de.pr.camp

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

@Composable
fun DeviceDetailFullScreen(
    dev: MyDevice, index: Int, totalCount: Int, config: CockpitConfig, accent: Color,
    onMoveEarlier: () -> Unit, onMoveLater: () -> Unit, onDeleteDevice: () -> Unit, onDismiss: () -> Unit
) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var propsMap by remember(dev.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var timers by remember(dev.id) { mutableStateOf<List<TuyaCloudClient.TuyaTimerItem>>(emptyList()) }
    var isOnline by remember(dev.id) { mutableStateOf<Boolean?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(dev.id) {
        propsMap = TuyaCloudClient.deviceStatus(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id).getOrNull().orEmpty()
        isOnline = TuyaCloudClient.deviceDetails(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id).getOrNull()?.second
        timers = TuyaCloudClient.fetchDeviceTimers(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id)
    }
    val isOn = propsMap[dev.switchCode]?.equals("true", ignoreCase = true) == true

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B1220)) {
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = Color(0xFF162032), modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onDismiss)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Zurück", tint = Color.White, modifier = Modifier.size(20.dp)) }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(dev.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                        if (isOnline != null) Text(if (isOnline == true) "Online" else "Offline", fontSize = 11.sp, color = if (isOnline == true) Color(0xFF10B981) else Color(0xFFF87171))
                    }
                    Button(onClick = onDeleteDevice, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D), contentColor = Color(0xFFFCA5A5)), shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(20.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    when (tab) {
                        0 -> {
                            Spacer(Modifier.height(16.dp))
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(190.dp).clip(CircleShape)
                                .background(Brush.radialGradient(listOf(if (isOn) Color(0xFF8B5CF6).copy(alpha = 0.35f) else Color(0xFF1E293B), Color(0xFF131C2E))))
                                .border(6.dp, if (isOn) Color(0xFFA855F7) else Color(0xFF334155), CircleShape)
                                .clickable(enabled = !busy) {
                                    scope.launch {
                                        busy = true; val next = !isOn
                                        if (TuyaCloudClient.switchDevice(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id, dev.switchCode, next).isSuccess) {
                                            propsMap = propsMap + (dev.switchCode to next.toString())
                                            DeviceStateMonitor.recordManualSwitch(context, dev.id, dev.name, next)
                                        }
                                        busy = false
                                    }
                                }
                            ) { Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "Power", tint = if (isOn) Color(0xFFC084FC) else Color(0xFF64748B), modifier = Modifier.size(64.dp)) }
                            Text(if (isOn) "Power On" else "Power Off", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = if (isOn) Color(0xFFC084FC) else Color(0xFF94A3B8))
                            Spacer(Modifier.height(22.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (index > 0) Color(0xFF162032) else Color(0xFF0F172A),
                                    border = BorderStroke(1.dp, if (index > 0) accent.copy(alpha = 0.45f) else Color(0xFF1E293B)),
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = index > 0, onClick = onMoveEarlier)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Move Earlier", tint = if (index > 0) accent else Color(0xFF334155), modifier = Modifier.size(20.dp))
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF131C2E),
                                    border = BorderStroke(1.dp, Color(0xFF1E293B))
                                ) {
                                    Text("Position ${index + 1} / $totalCount", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color(0xFF94A3B8), modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (index in 0 until totalCount - 1) Color(0xFF162032) else Color(0xFF0F172A),
                                    border = BorderStroke(1.dp, if (index in 0 until totalCount - 1) accent.copy(alpha = 0.45f) else Color(0xFF1E293B)),
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = index in 0 until totalCount - 1, onClick = onMoveLater)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Move Later", tint = if (index in 0 until totalCount - 1) accent else Color(0xFF334155), modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                        1 -> {
                            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF131C2E), border = BorderStroke(1.dp, Color(0xFF1E293B)), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Countdown", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(0 to "Aus", 900 to "15m", 1800 to "30m", 3600 to "1h", 7200 to "2h").forEach { (secVal, lbl) ->
                                            val act = (propsMap["countdown_1"]?.toIntOrNull() ?: 0) == secVal
                                            Surface(shape = RoundedCornerShape(9.dp), color = if (act) accent.copy(alpha = 0.25f) else Color(0xFF1E293B), border = BorderStroke(1.dp, if (act) accent else Color.Transparent), modifier = Modifier.clickable {
                                                scope.launch { if (TuyaCloudClient.sendRawCommand(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id, "countdown_1", secVal).isSuccess) propsMap = propsMap + ("countdown_1" to secVal.toString()) }
                                            }) { Text(lbl, fontSize = 12.sp, color = if (act) accent else Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                                        }
                                    }
                                }
                            }
                            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF131C2E), border = BorderStroke(1.dp, Color(0xFF1E293B)), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Schedule (Smart Life Zeitpläne)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                                    if (timers.isEmpty()) Text("Keine aktiven Zeitpläne.", fontSize = 12.sp, color = Color(0xFF94A3B8))
                                    timers.forEach { t ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column { Text(t.time, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White); Text("Switch 1: ${if (t.turnOn) "ON" else "OFF"}", fontSize = 12.sp, color = Color(0xFF94A3B8)) }
                                            Switch(checked = t.enabled, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF38BDF8), uncheckedThumbColor = Color(0xFFCBD5E1), uncheckedTrackColor = Color(0xFF334155), uncheckedBorderColor = Color(0xFF64748B)), onCheckedChange = { nextEn -> scope.launch { if (TuyaCloudClient.setDeviceTimerStatus(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id, t.id, nextEn)) timers = timers.map { if (it.id == t.id) it.copy(enabled = nextEn) else it } } })
                                        }
                                    }
                                }
                            }
                        }
                        2 -> {
                            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF131C2E), border = BorderStroke(1.dp, Color(0xFF1E293B)), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Light Mode", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White); Text(propsMap["light_mode"] ?: "none", fontSize = 12.sp, color = accent) }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf("relay" to "Switch Status", "pos" to "Position", "none" to "OFF").forEach { (codeVal, lbl) ->
                                                val act = propsMap["light_mode"] == codeVal
                                                Surface(shape = RoundedCornerShape(9.dp), color = if (act) accent.copy(alpha = 0.25f) else Color(0xFF1E293B), border = BorderStroke(1.dp, if (act) accent else Color.Transparent), modifier = Modifier.clickable {
                                                    scope.launch { if (TuyaCloudClient.sendRawCommand(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id, "light_mode", codeVal).isSuccess) propsMap = propsMap + ("light_mode" to codeVal) }
                                                }) { Text(lbl, fontSize = 11.5.sp, color = if (act) accent else Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = Color(0xFF1E293B))
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Relay Status", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White); Text(propsMap["relay_status"] ?: "memory", fontSize = 12.sp, color = accent) }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf("memory" to "Memory last status", "on" to "Power On", "off" to "Power Off").forEach { (codeVal, lbl) ->
                                                val act = propsMap["relay_status"] == codeVal
                                                Surface(shape = RoundedCornerShape(9.dp), color = if (act) accent.copy(alpha = 0.25f) else Color(0xFF1E293B), border = BorderStroke(1.dp, if (act) accent else Color.Transparent), modifier = Modifier.clickable {
                                                    scope.launch { if (TuyaCloudClient.sendRawCommand(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id, "relay_status", codeVal).isSuccess) propsMap = propsMap + ("relay_status" to codeVal) }
                                                }) { Text(lbl, fontSize = 11.sp, color = if (act) accent else Color.White, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) }
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = Color(0xFF1E293B))
                                    val childLocked = propsMap["child_lock"]?.equals("true", ignoreCase = true) == true
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) { Text("Child Lock", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White); Text("4x Taste am Stecker drücken zum Entsperren", fontSize = 11.sp, color = Color(0xFF94A3B8)) }
                                        Switch(checked = childLocked, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF38BDF8), uncheckedThumbColor = Color(0xFFCBD5E1), uncheckedTrackColor = Color(0xFF334155), uncheckedBorderColor = Color(0xFF64748B)), onCheckedChange = { nextLock -> scope.launch { if (TuyaCloudClient.sendRawCommand(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, dev.id, "child_lock", nextLock).isSuccess) propsMap = propsMap + ("child_lock" to nextLock.toString()) } })
                                    }
                                    HorizontalDivider(color = Color(0xFF1E293B))
                                    Text("switchLog (${dev.name})", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White)
                                    val devLogs = remember(dev.name) { AppLog.all(context).filter { it.source.equals(dev.name, ignoreCase = true) }.take(8) }
                                    if (devLogs.isEmpty()) Text("Noch keine Schalt-Logs für dieses Gerät.", fontSize = 11.5.sp, color = Color(0xFF94A3B8))
                                    devLogs.forEach { entry -> Text("• ${entry.message}", fontSize = 11.5.sp, color = Color(0xFFCBD5E1)) }
                                }
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf(Triple(0, "Power", Icons.Rounded.PowerSettingsNew), Triple(1, "Timer", Icons.Rounded.Schedule), Triple(2, "Setting", Icons.Rounded.Settings)).forEach { (idx, lbl, ic) ->
                        val sel = tab == idx
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { tab = idx }) {
                            Surface(shape = CircleShape, color = if (sel) accent.copy(alpha = 0.25f) else Color(0xFF162032), modifier = Modifier.size(46.dp)) {
                                Box(contentAlignment = Alignment.Center) { Icon(ic, contentDescription = lbl, tint = if (sel) accent else Color(0xFF94A3B8), modifier = Modifier.size(22.dp)) }
                            }
                            Text(lbl, fontSize = 11.sp, color = if (sel) accent else Color(0xFF94A3B8), modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }
}