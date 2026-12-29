    package de.pr.camp

    import android.content.Context
    import androidx.compose.foundation.BorderStroke
    import androidx.compose.foundation.background
    import androidx.compose.foundation.clickable
    import androidx.compose.foundation.layout.*
    import androidx.compose.foundation.shape.CircleShape
    import androidx.compose.foundation.shape.RoundedCornerShape
    import androidx.compose.material.icons.Icons
    import androidx.compose.material.icons.rounded.Refresh
    import androidx.compose.material3.*
    import androidx.compose.runtime.*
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

    data class DeviceNetStatus(val id: String, val name: String, val online: Boolean, val ip: String, val isTpLink: Boolean)

    object NetworkMonitorEngine {
        private const val PREFS = "camp_net_monitor"
        suspend fun fetchAllStatuses(context: Context, config: CockpitConfig): List<DeviceNetStatus> {
            if (!config.isTuyaConfigured) return emptyList()
            val uid = config.tuyaUserOrDeviceId.ifBlank { config.tuyaHomeId }
            val tracked = LinkedHashMap<String, String>()
            TuyaCloudClient.listDevices(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, uid).getOrDefault(emptyList()).forEach { tracked[it.id] = it.name }
            MyDeviceStore.load(context).forEach { tracked.putIfAbsent(it.id, it.name) }
            val mId = PowerMeterStore.load(context); if (mId.isNotBlank()) tracked.putIfAbsent(mId, "WLAN-Stromzähler")
            val out = mutableListOf<DeviceNetStatus>()
            for ((id, name) in tracked) {
                val info = TuyaCloudClient.deviceDetails(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, id).getOrNull() ?: continue
                val isTp = info.first.startsWith("192.168.0.") || info.first.startsWith("192.168.1.")
                out += DeviceNetStatus(id, name, info.second, info.first.ifBlank { "?" }, isTp)
            }
            return out
        }
        suspend fun checkOfflineAlerts(context: Context, config: CockpitConfig) {
            val list = fetchAllStatuses(context, config); if (list.isEmpty()) return
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val anyOn = list.any { it.online }
            val tpList = list.filter { it.isTpLink }; val tpOn = tpList.any { it.online }
            if (!anyOn && !prefs.getBoolean("px_off", false)) {
                prefs.edit { putBoolean("px_off", true) }
                val m = "Pixel Hotspot offline – alle ${list.size} Geräte getrennt!"
                AppLog.add(context, "Netzwerk", m, ok = false); AppNotifier.show(context, "Wohnwagen Offline", m)
            } else if (anyOn) {
                prefs.edit { putBoolean("px_off", false) }
                if (tpList.isNotEmpty() && !tpOn && !prefs.getBoolean("tp_off", false)) {
                    prefs.edit { putBoolean("tp_off", true) }
                    val m = "TP-Link AC Router offline (${tpList.size} Geräte getrennt)"
                    AppLog.add(context, "Netzwerk", m, ok = false); AppNotifier.show(context, "TP-Link Offline", m)
                } else if (tpOn) prefs.edit { putBoolean("tp_off", false) }
            }
        }
    }
    @Composable
    fun NetworkMonitorCard(config: CockpitConfig, card: Color, txt: Color, sub: Color, accent: Color) {
        val context = LocalContext.current; val scope = rememberCoroutineScope(); val tiles = LocalTileTokens.current
        var items by remember { mutableStateOf<List<DeviceNetStatus>>(emptyList()) }
        var loading by remember { mutableStateOf(false) }
        suspend fun refresh() { if (config.isTuyaConfigured) { loading = true; items = NetworkMonitorEngine.fetchAllStatuses(context, config); loading = false } }
        LaunchedEffect(config.tuyaClientId, config.tuyaClientSecret, config.tuyaRegion) { refresh() }
        Surface(shape = RoundedCornerShape(22.dp), color = card, border = BorderStroke(1.dp, tiles.borderOff), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(tr("Netzwerk & Router-Status", "Network & router status"), style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp), color = txt)
                        Text(tr("TP-Link AC & Pixel Hotspot getrennt", "TP-Link AC & Pixel Hotspot separated"), style = MaterialTheme.typography.labelMedium, color = sub)
                    }
                    Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)).clickable(enabled = !loading) { scope.launch { refresh() } }, contentAlignment = Alignment.Center) {
                        if (loading) CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = accent)
                        else Icon(Icons.Rounded.Refresh, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                    }
                }
                NetGroupBox("TP-Link AC Router (192.168.0/1.x)", items.filter { it.isTpLink }, txt, sub)
                NetGroupBox(tr("Pixel Hotspot (Direkt)", "Pixel Hotspot (Direct)"), items.filter { !it.isTpLink }, txt, sub)
            }
        }
    }

    @Composable
    private fun NetGroupBox(title: String, list: List<DeviceNetStatus>, txt: Color, sub: Color) {
        if (list.isEmpty()) return
        var expanded by remember { mutableStateOf(false) }
        val onlineCount = list.count { it.online }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0F172A).copy(alpha = 0.55f))
                .clickable { expanded = !expanded }
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (onlineCount > 0) Color(0xFF10B981) else Color(0xFFF87171)))
                    Text("$title (${list.size})", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF38BDF8))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("$onlineCount Online", style = MaterialTheme.typography.labelSmall, color = Color(0xFF34D399))
                    Text(if (expanded) "▲" else "▼", fontSize = 11.sp, color = sub)
                }
            }
            if (expanded) {
                list.forEach { d ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (d.online) Color(0xFF10B981) else Color(0xFFF87171)))
                            Text(d.name, style = MaterialTheme.typography.labelMedium, color = txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(if (d.online) "Online" else "Offline", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = if (d.online) Color(0xFF34D399) else Color(0xFFF87171))
                    }
                }
            }
        }
    }