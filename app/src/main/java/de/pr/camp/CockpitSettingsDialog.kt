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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

@Composable
fun CockpitSettingsDialog(
    initialConfig: CockpitConfig,
    availableApps: List<SmartAppItem>,
    onDismiss: () -> Unit,
    onSave: (CockpitConfig) -> Unit,
    onTestAction: suspend (ActionSlot, ActionBinding, CockpitConfig) -> String
) {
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

    var expandedSlot by remember { mutableStateOf<ActionSlot?>(ActionSlot.HEIDENFELD_ON) }
    var testResultMessage by remember { mutableStateOf<String?>(null) }
    var isTestingSlot by remember { mutableStateOf<ActionSlot?>(null) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color(0xFF38BDF8),
        unfocusedBorderColor = Color(0xFF334155),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = Color(0xFF38BDF8),
        unfocusedLabelColor = Color(0xFF94A3B8),
        cursorColor = Color(0xFF38BDF8)
    )

    fun currentDraftConfig(): CockpitConfig = CockpitConfig(
        switchBotToken = token.trim(),
        switchBotSecret = secret.trim(),
        tempDeviceId = tempDeviceId.trim(),
        tempDeviceName = tempDeviceName.trim(),
        tuyaRegion = tuyaRegion,
        tuyaClientId = tuyaClientId.trim(),
        tuyaClientSecret = tuyaClientSecret.trim(),
        tuyaUserOrDeviceId = tuyaUserOrDeviceId.trim(),
        tuyaHomeId = tuyaHomeId.trim(),
        actions = actionsMap,
        thermostat = thermostat
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .imePadding(),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF18202A)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SwitchBot Hub & Smart Life",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Sensor & Szenen im Hintergrund",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                    Button(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFF94A3B8))
                    }
                }

                HorizontalDivider(color = Color(0xFF243040))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 540.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0F172A))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "1. SwitchBot Hub (Innentemperatur)",
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "SwitchBot App → Profil → Einstellungen → App-Version 10× tippen → Entwickleroptionen",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )

                        OutlinedTextField(
                            value = token,
                            onValueChange = { token = it },
                            label = { Text("SwitchBot Token") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = secret,
                            onValueChange = { secret = it },
                            label = { Text("SwitchBot Client Secret") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        isLoadingSb = true
                                        sbDiscoveryStatus = null
                                        val res =
                                            SwitchBotClient.fetchDevicesAndScenes(token, secret)
                                        isLoadingSb = false
                                        res.onSuccess { result ->
                                            discoveredDevices = result.devices
                                            if (tempDeviceId.isBlank()) {
                                                val auto =
                                                    result.devices.firstOrNull { it.isLikelyTemperatureSensor }
                                                        ?: result.devices.firstOrNull { !it.isInfrared }
                                                if (auto != null) {
                                                    tempDeviceId = auto.deviceId
                                                    tempDeviceName = auto.deviceName
                                                }
                                            }

                                            sbDiscoveryStatus =
                                                "${result.devices.count { !it.isInfrared }} Hub-Geräte geladen"
                                        }.onFailure { err ->
                                            sbDiscoveryStatus = "Fehler: ${err.message}"
                                        }
                                    }
                                },
                                enabled = !isLoadingSb && token.isNotBlank() && secret.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                if (isLoadingSb) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Hub laden", fontSize = 13.sp)
                                }
                            }
                            if (sbDiscoveryStatus != null) {
                                Text(
                                    text = sbDiscoveryStatus.orEmpty(),
                                    color = if (sbDiscoveryStatus!!.startsWith("Fehler")) Color(
                                        0xFFF87171
                                    ) else Color(0xFF34D399),
                                    fontSize = 11.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (discoveredDevices.any { !it.isInfrared }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                discoveredDevices.filter { !it.isInfrared }.forEach { device ->
                                    FilterChip(
                                        selected = tempDeviceId == device.deviceId,
                                        onClick = {
                                            tempDeviceId = device.deviceId
                                            tempDeviceName = device.deviceName
                                        },
                                        label = {
                                            Text(
                                                "${device.deviceName} (${device.deviceType})",
                                                fontSize = 12.sp
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF0284C7),
                                            selectedLabelColor = Color.White,
                                            labelColor = Color(0xFFCBD5E1)
                                        )
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = tempDeviceId,
                            onValueChange = { tempDeviceId = it },
                            label = { Text("Temperatur Device-ID (Hub 2)") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0F172A))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "2. Smart Life Cloud (Tuya IoT)",
                            color = Color(0xFF34D399),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "tuya.com → Cloud Project (Central Europe) → Smart Life App verknüpfen → Szenen direkt im Hintergrund ausführen.",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TuyaRegion.entries.forEach { region ->
                                FilterChip(
                                    selected = tuyaRegion == region,
                                    onClick = { tuyaRegion = region },
                                    label = { Text(region.labelDe, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF10B981),
                                        selectedLabelColor = Color.White,
                                        labelColor = Color(0xFFCBD5E1)
                                    )
                                )
                            }
                        }
                        OutlinedTextField(
                            value = tuyaClientId,
                            onValueChange = { tuyaClientId = it },
                            label = { Text("Tuya Access ID (Client ID)") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tuyaClientSecret,
                            onValueChange = { tuyaClientSecret = it },
                            label = { Text("Tuya Access Secret (Client Secret)") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tuyaUserOrDeviceId,
                            onValueChange = { tuyaUserOrDeviceId = it },
                            label = { Text("Smart Life UID, Home-ID oder eine Geräte-ID") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                            Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        isLoadingTuya = true
                                        tuyaDiscoveryStatus = null
                                        val res = TuyaCloudClient.listDevices(
                                            region = tuyaRegion,
                                            clientId = tuyaClientId,
                                            secret = tuyaClientSecret,
                                            uid = tuyaUserOrDeviceId.ifBlank { tuyaHomeId }
                                        )
                                        res.onSuccess { list ->
                                            val existing = MyDeviceStore.load(ctx)
                                            val added = mutableListOf<MyDevice>()
                                            for (dev in list) {
                                                if (existing.none { it.id == dev.id }) {
                                                    val codes = TuyaCloudClient.deviceSwitchCodes(
                                                        region = tuyaRegion,
                                                        clientId = tuyaClientId,
                                                        secret = tuyaClientSecret,
                                                        deviceId = dev.id
                                                    ).getOrNull() ?: emptyList()
                                                    val code = codes.firstOrNull()
                                                    if (code != null) {
                                                        added += MyDevice(dev.id, dev.name, code)
                                                    }
                                                }
                                            }
                                            isLoadingTuya = false
                                            if (added.isNotEmpty()) {
                                                MyDeviceStore.save(ctx, existing + added)
                                            }
                                            tuyaDiscoveryStatus = "${added.size} neue Ger\u00e4te geladen (${list.size} gesamt)"
                                        }.onFailure { err ->
                                            isLoadingTuya = false
                                            tuyaDiscoveryStatus = "Fehler: ${err.message}"
                                        }
                                    }
                                },
                                enabled = !isLoadingTuya && tuyaClientId.isNotBlank() && tuyaClientSecret.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0EA5E9),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Ger\u00e4te laden", fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        isLoadingTuya = true
                                        tuyaDiscoveryStatus = null
                                        val res = TuyaCloudClient.fetchSmartLifeScenes(
                                            region = tuyaRegion,
                                            clientId = tuyaClientId,
                                            secret = tuyaClientSecret,
                                            uidOrDeviceOrHomeId = tuyaUserOrDeviceId.ifBlank { tuyaHomeId }
                                        )
                                        isLoadingTuya = false
                                        res.onSuccess { result ->
                                            tuyaHomeId = result.homeId
                                            discoveredTuyaScenes = result.scenes; SavedSceneStore.save(ctx, result.scenes.map { SavedScene(it.sceneId, it.name, it.homeId, it.isV2Rule) })
                                            val updatedMap = actionsMap.toMutableMap()
                                            fun autoBind(slot: ActionSlot, keywords: List<String>) {
                                                val current = updatedMap[slot] ?: ActionBinding()
                                                if (current.type == ActionTargetType.SMARTLIFE_CLOUD_SCENE && current.target.isBlank()) {
                                                    val match = result.scenes.firstOrNull { scene ->
                                                        val lower = scene.name.lowercase()
                                                        lower.contains("heidenfeld") && keywords.any {
                                                            lower.contains(
                                                                it
                                                            )
                                                        }
                                                    } ?: result.scenes.firstOrNull { scene ->
                                                        val lower = scene.name.lowercase()
                                                        keywords.any { lower.contains(it) }
                                                    }
                                                    if (match != null) {
                                                        updatedMap[slot] = current.copy(
                                                            target = match.sceneId,
                                                            commandOrMethod = if (match.isV2Rule) "v2" else "v1",
                                                            label = match.name
                                                        )
                                                    }
                                                }
                                            }
                                            autoBind(ActionSlot.HEIDENFELD_ON, listOf("on", "ein"))
                                            autoBind(
                                                ActionSlot.HEIDENFELD_OFF,
                                                listOf("off", "aus")
                                            )
                                            actionsMap = updatedMap
                                            tuyaDiscoveryStatus =
                                                "${result.scenes.size} Smart Life Szenen geladen"
                                        }.onFailure { err ->
                                            tuyaDiscoveryStatus = "Fehler: ${err.message}"
                                        }
                                    }
                                },
                                enabled = !isLoadingTuya && tuyaClientId.isNotBlank() && tuyaClientSecret.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF10B981),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                if (isLoadingTuya) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Szenen laden", fontSize = 13.sp, maxLines = 1)
                                }
                            }
                            }; if (tuyaDiscoveryStatus != null) { Row(Modifier.fillMaxWidth()) {
                                Text(
                                    text = tuyaDiscoveryStatus.orEmpty(),
                                    color = if (tuyaDiscoveryStatus!!.startsWith("Fehler")) Color(
                                        0xFFF87171
                                    ) else Color(0xFF34D399),
                                    fontSize = 11.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0F172A))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val wifiCtx = androidx.compose.ui.platform.LocalContext.current
                        var draftWifiSsid by remember { mutableStateOf(WifiPresenceStore.loadSsid(wifiCtx)) }
                        Text(
                            text = "Anwesenheits-WLAN (Optional)",
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Wenn leer: GPS-Geofence aktiv. Wenn gesetzt: wechselt bei WLAN-Verbindung automatisch auf Zuhause.",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                        OutlinedTextField(
                            value = draftWifiSsid,
                            onValueChange = {
                                draftWifiSsid = it
                                WifiPresenceStore.saveSsid(wifiCtx, it)
                            },
                            label = { Text("Caravan / Hotspot WLAN-Name (SSID)") },
                            singleLine = true,
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val ssid = WifiPresenceStore.currentConnectedSsid(wifiCtx)
                                if (!ssid.isNullOrBlank()) {
                                    draftWifiSsid = ssid
                                    WifiPresenceStore.saveSsid(wifiCtx, ssid)
                                    testResultMessage = "WLAN '$ssid' gespeichert"
                                } else {
                                    testResultMessage = "Kein aktives WLAN erkannt (Standort-Freigabe prüfen)"
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Aktuelles WLAN übernehmen", color = Color(0xFF38BDF8), fontSize = 12.sp)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0F172A))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "3. Heizungs-Automatik (EIN / AUS)",
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        if (testResultMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF1E293B)
                            ) {
                                Text(
                                    text = testResultMessage.orEmpty(),
                                    color = Color(0xFF38BDF8),
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp)
                                )
                            }
                        }
                        val baseTypes = listOf(
                            ActionTargetType.NONE,
                            ActionTargetType.SMARTLIFE_CLOUD_SCENE,
                            ActionTargetType.LAUNCH_APP
                        )
                        ActionSlot.entries
                            .filter { it == ActionSlot.HEIDENFELD_ON || it == ActionSlot.HEIDENFELD_OFF }
                            .forEach { slot ->

                                val binding = actionsMap[slot] ?: ActionBinding()
                                val isExpanded = expandedSlot == slot
                                val visibleTypes =
                                    if (binding.type in baseTypes) baseTypes else baseTypes + binding.type
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF18202A))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                expandedSlot = if (isExpanded) null else slot
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = slot.titleDe,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                text = if (binding.isConfigured) {
                                                    "${binding.type.labelDe}: ${binding.label.ifBlank { binding.target }}"
                                                } else {
                                                    "Noch keine Szene/Aktion verknüpft"
                                                },
                                                color = if (binding.isConfigured) Color(0xFF34D399) else Color(
                                                    0xFF94A3B8
                                                ),
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                        }
                                        Text(
                                            text = if (isExpanded) "▲" else "▼",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                    if (isExpanded) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            visibleTypes.forEach { targetType ->
                                                FilterChip(
                                                    selected = binding.type == targetType,
                                                    onClick = {
                                                        val updated = when (targetType) {
                                                            ActionTargetType.NONE -> ActionBinding()
                                                            ActionTargetType.SMARTLIFE_CLOUD_SCENE -> binding.copy(
                                                                type = targetType,
                                                                commandOrMethod = binding.commandOrMethod.ifBlank { "v1" }
                                                            )

                                                            ActionTargetType.LAUNCH_APP -> {
                                                                val defaultApp =
                                                                    availableApps.firstOrNull()
                                                                binding.copy(
                                                                    type = targetType,
                                                                    target = binding.target.ifBlank {
                                                                        defaultApp?.packageNames?.firstOrNull()
                                                                            .orEmpty()
                                                                    },
                                                                    label = binding.label.ifBlank { defaultApp?.name.orEmpty() }
                                                                )
                                                            }

                                                            else -> binding.copy(type = targetType)
                                                        }
                                                        actionsMap = actionsMap + (slot to updated)
                                                    },
                                                    label = {
                                                        Text(
                                                            targetType.labelDe,
                                                            fontSize = 11.sp
                                                        )
                                                    },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = Color(0xFF0284C7),
                                                        selectedLabelColor = Color.White,
                                                        labelColor = Color(0xFFCBD5E1)
                                                    )
                                                )
                                            }
                                        }
                                        when (binding.type) {
                                            ActionTargetType.NONE -> Unit
                                            ActionTargetType.SMARTLIFE_CLOUD_SCENE -> {
                                                if (discoveredTuyaScenes.isNotEmpty()) {
                                                    Text(
                                                        text = "Smart Life Szene auswählen:",
                                                        color = Color(0xFFCBD5E1),
                                                        fontSize = 11.sp
                                                    )
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(
                                                            6.dp
                                                        )
                                                    ) {
                                                        discoveredTuyaScenes.forEach { scene ->
                                                            FilterChip(
                                                                selected = binding.target == scene.sceneId,
                                                                onClick = {
                                                                    tuyaHomeId = scene.homeId
                                                                    actionsMap = actionsMap + (
                                                                            slot to binding.copy(
                                                                                target = scene.sceneId,
                                                                                commandOrMethod = if (scene.isV2Rule) "v2" else "v1",
                                                                                label = scene.name
                                                                            )
                                                                            )
                                                                },
                                                                label = {
                                                                    Text(
                                                                        scene.name,
                                                                        fontSize = 11.sp
                                                                    )
                                                                },
                                                                colors = FilterChipDefaults.filterChipColors(
                                                                    selectedContainerColor = Color(
                                                                        0xFF10B981
                                                                    ),
                                                                    selectedLabelColor = Color.White,
                                                                    labelColor = Color(0xFFCBD5E1)
                                                                )
                                                            )
                                                        }
                                                    }
                                                }
                                                OutlinedTextField(
                                                    value = binding.target,
                                                    onValueChange = { id ->
                                                        actionsMap =
                                                            actionsMap + (slot to binding.copy(
                                                                target = id
                                                            ))
                                                    },
                                                    label = { Text("Smart Life Scene-ID (oder oben laden)") },
                                                    singleLine = true,
                                                    colors = textFieldColors,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }

                                            ActionTargetType.LAUNCH_APP -> {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    availableApps.forEach { app ->
                                                        val pkg =
                                                            app.packageNames.firstOrNull().orEmpty()
                                                        FilterChip(
                                                            selected = binding.target == pkg,
                                                            onClick = {
                                                                actionsMap = actionsMap + (
                                                                        slot to binding.copy(
                                                                            target = pkg,
                                                                            label = app.name
                                                                        )
                                                                        )
                                                            },
                                                            label = {
                                                                Text(
                                                                    app.name,
                                                                    fontSize = 11.sp
                                                                )
                                                            },
                                                            colors = FilterChipDefaults.filterChipColors(
                                                                selectedContainerColor = Color(
                                                                    0xFF10B981
                                                                ),
                                                                selectedLabelColor = Color.White,
                                                                labelColor = Color(0xFFCBD5E1)
                                                            )
                                                        )
                                                    }
                                                }
                                            }

                                            else -> {
                                                Text(
                                                    text = "Veralteter Aktionstyp — oben auf „Smart Life Szene“ oder „Nicht belegt“ umstellen.",
                                                    color = Color(0xFFFBBF24),
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                        if (binding.isConfigured) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                Button(
                                                    onClick = {
                                                        scope.launch {
                                                            isTestingSlot = slot
                                                            testResultMessage = onTestAction(
                                                                slot,
                                                                binding,
                                                                currentDraftConfig()
                                                            )
                                                            isTestingSlot = null
                                                        }
                                                    },
                                                    enabled = isTestingSlot == null,
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    if (isTestingSlot == slot) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(14.dp),
                                                            strokeWidth = 2.dp
                                                        )
                                                    } else {
                                                        Text(
                                                            "Aktion testen",
                                                            color = Color(0xFF38BDF8),
                                                            fontSize = 12.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                    }
                }
                HorizontalDivider(color = Color(0xFF243040))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                    }
                    Button(
                        onClick = { onSave(currentDraftConfig()) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF38BDF8),
                            contentColor = Color(0xFF0F172A)
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) { Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }
}

