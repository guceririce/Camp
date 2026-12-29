package de.pr.camp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import kotlinx.coroutines.launch

@Composable
fun CockpitSettingsDialog(initialConfig: CockpitConfig, availableApps: List<SmartAppItem>, onDismiss: () -> Unit, onSave: (CockpitConfig) -> Unit, onTestAction: suspend (ActionSlot, ActionBinding, CockpitConfig) -> String) {
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(initialConfig.switchBotToken) }
    var secret by remember { mutableStateOf(initialConfig.switchBotSecret) }
    var tempDeviceId by remember { mutableStateOf(initialConfig.tempDeviceId) }
    var tempDeviceName by remember { mutableStateOf(initialConfig.tempDeviceName) }
    var tuyaRegion by remember { mutableStateOf(initialConfig.tuyaRegion) }
    var tuyaClientId by remember { mutableStateOf(initialConfig.tuyaClientId) }
    var tuyaClientSecret by remember { mutableStateOf(initialConfig.tuyaClientSecret) }
    var tuyaUserOrDeviceId by remember { mutableStateOf(initialConfig.tuyaUserOrDeviceId) }
    var tuyaHomeId by remember { mutableStateOf(initialConfig.tuyaHomeId) }
    var actionsMap by remember { mutableStateOf(initialConfig.actions) }
    val thermostat = initialConfig.thermostat
    var discoveredDevices by remember { mutableStateOf<List<SwitchBotDevice>>(emptyList()) }
    var isLoadingSb by remember { mutableStateOf(false) }
    var sbDiscoveryStatus by remember { mutableStateOf<String?>(null) }
    var discoveredTuyaScenes by remember { mutableStateOf<List<TuyaScene>>(emptyList()) }
    var isLoadingTuya by remember { mutableStateOf(false) }
    var tuyaDiscoveryStatus by remember { mutableStateOf<String?>(null) }
    val textFieldColors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF38BDF8), unfocusedBorderColor = Color(0xFF334155), focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedLabelColor = Color(0xFF38BDF8), unfocusedLabelColor = Color(0xFF94A3B8), cursorColor = Color(0xFF38BDF8))
    fun currentDraftConfig() = CockpitConfig(token.trim(), secret.trim(), tempDeviceId.trim(), tempDeviceName.trim(), tuyaRegion, tuyaClientId.trim(), tuyaClientSecret.trim(), tuyaUserOrDeviceId.trim(), tuyaHomeId.trim(), actionsMap, thermostat)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color(0xFF0F172A), modifier = Modifier.fillMaxWidth().padding(14.dp).imePadding()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(tr4("SwitchBot Hub & Smart Life","SwitchBot Hub & Smart Life","SwitchBot Hub ve Smart Life","SwitchBot Hub \u0438 Smart Life"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(tr4("Sensor & Szenen im Hintergrund","Sensor & scenes in background","Arka planda sens\u00f6r ve sahneler","\u0414\u0430\u0442\u0447\u0438\u043a \u0438 \u0441\u0446\u0435\u043d\u044b \u0432 \u0444\u043e\u043d\u0435"), color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                    Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFF94A3B8)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                HorizontalDivider(color = Color(0xFF1E293B))
                Column(modifier = Modifier.weight(1f, fill = false).heightIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF162032), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(tr4("1. SwitchBot Hub (Innentemperatur)","1. SwitchBot Hub (Indoor temperature)","1. SwitchBot Hub (\u0130\u00e7 s\u0131cakl\u0131k)","1. SwitchBot Hub (\u0442\u0435\u043c\u043f\u0435\u0440\u0430\u0442\u0443\u0440\u0430)"), color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text(tr4("SwitchBot Token","SwitchBot Token","SwitchBot Anahtar\u0131 (Token)","\u0422\u043e\u043a\u0435\u043d SwitchBot")) }, singleLine = true, colors = textFieldColors, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = secret, onValueChange = { secret = it }, label = { Text(tr4("SwitchBot Client Secret","SwitchBot Client Secret","SwitchBot Gizli Anahtar (Secret)","\u0421\u0435\u043a\u0440\u0435\u0442 SwitchBot")) }, singleLine = true, colors = textFieldColors, modifier = Modifier.fillMaxWidth())
                            Button(enabled = !isLoadingSb && token.isNotBlank() && secret.isNotBlank(), onClick = { scope.launch { isLoadingSb = true; SwitchBotClient.fetchDevicesAndScenes(token.trim(), secret.trim()).onSuccess { (d, _) -> discoveredDevices = d; val s = d.firstOrNull { it.deviceType.contains("Hub", true) || it.deviceType.contains("Meter", true) } ?: d.firstOrNull(); if (s != null) { tempDeviceId = s.deviceId; tempDeviceName = s.deviceName } }.onFailure { sbDiscoveryStatus = it.message }; isLoadingSb = false } }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7), contentColor = Color.White), shape = RoundedCornerShape(10.dp)) { Text(tr4("Hub laden","Load hub","Hub y\u00fckle","\u0417\u0430\u0433\u0440\u0443\u0437\u0438\u0442\u044c Hub"), fontSize = 13.sp) }
                            OutlinedTextField(value = tempDeviceId, onValueChange = { tempDeviceId = it }, label = { Text(tr4("Temperatur Device-ID (Hub 2)","Temperature Device ID (Hub 2)","S\u0131cakl\u0131k Cihaz Kimli\u011fi (Hub 2)","ID \u0434\u0430\u0442\u0447\u0438\u043a\u0430 \u0442\u0435\u043c\u043f\u0435\u0440\u0430\u0442\u0443\u0440\u044b (Hub 2)")) }, singleLine = true, colors = textFieldColors, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF162032), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("2. Smart Life Cloud (Tuya IoT)", color = Color(0xFF34D399), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            OutlinedTextField(value = tuyaClientId, onValueChange = { tuyaClientId = it }, label = { Text("Tuya Access ID (Client ID)") }, singleLine = true, colors = textFieldColors, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = tuyaClientSecret, onValueChange = { tuyaClientSecret = it }, label = { Text("Tuya Access Secret (Client Secret)") }, singleLine = true, colors = textFieldColors, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = tuyaUserOrDeviceId, onValueChange = { tuyaUserOrDeviceId = it }, label = { Text(tr4("Smart Life UID, Home-ID oder eine Ger\u00e4te-ID","Smart Life UID, Home ID or Device ID","Smart Life UID, Ev ID veya Cihaz ID","Smart Life UID, ID \u0434\u043e\u043c\u0430 \u0438\u043b\u0438 \u0443\u0441\u0442\u0440\u043e\u0439\u0441\u0442\u0432\u0430")) }, singleLine = true, colors = textFieldColors, modifier = Modifier.fillMaxWidth())
                            Button(enabled = !isLoadingTuya && tuyaClientId.isNotBlank() && tuyaClientSecret.isNotBlank(), onClick = { scope.launch { isLoadingTuya = true; TuyaCloudClient.fetchSmartLifeScenes(tuyaRegion, tuyaClientId.trim(), tuyaClientSecret.trim(), tuyaUserOrDeviceId.trim()).onSuccess { res -> val sc = res.scenes; discoveredTuyaScenes = sc; val onS = sc.firstOrNull { it.name.contains("heidenfeld", true) && (it.name.contains("on", true) || it.name.contains("ein", true)) }; val offS = sc.firstOrNull { it.name.contains("heidenfeld", true) && (it.name.contains("off", true) || it.name.contains("aus", true)) }; val next = actionsMap.toMutableMap(); if (onS != null) next[ActionSlot.HEIDENFELD_ON] = ActionBinding(ActionTargetType.SMARTLIFE_CLOUD_SCENE, onS.sceneId, if (onS.isV2Rule) "v2" else "v1", onS.name); if (offS != null) next[ActionSlot.HEIDENFELD_OFF] = ActionBinding(ActionTargetType.SMARTLIFE_CLOUD_SCENE, offS.sceneId, if (offS.isV2Rule) "v2" else "v1", offS.name); actionsMap = next }.onFailure { tuyaDiscoveryStatus = it.message }; isLoadingTuya = false } }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669), contentColor = Color.White), shape = RoundedCornerShape(10.dp)) { Text(tr4("Szenen laden","Load scenes","Sahneleri y\u00fckle","\u0417\u0430\u0433\u0440\u0443\u0437\u0438\u0442\u044c \u0441\u0446\u0435\u043d\u044b"), fontSize = 13.sp) }
                            if (tuyaDiscoveryStatus != null) Text(tuyaDiscoveryStatus!!, color = Color(0xFF94A3B8), fontSize = 12.sp)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) }
                    Button(onClick = { onSave(currentDraftConfig()) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF0F172A)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }
}