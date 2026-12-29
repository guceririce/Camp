    package de.pr.camp
    import androidx.compose.ui.text.font.FontWeight
    import androidx.compose.foundation.verticalScroll
    import androidx.compose.foundation.rememberScrollState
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
    import androidx.compose.foundation.ExperimentalFoundationApi
    import androidx.compose.foundation.background
    import androidx.compose.foundation.clickable
    import androidx.compose.foundation.combinedClickable
    import androidx.compose.foundation.layout.Arrangement
    import androidx.compose.foundation.layout.Box
    import androidx.compose.foundation.layout.Column
    import androidx.compose.foundation.layout.Row
    import androidx.compose.foundation.layout.fillMaxSize
    import androidx.compose.foundation.layout.fillMaxWidth
    import androidx.compose.foundation.layout.height
    import androidx.compose.foundation.layout.padding
    import androidx.compose.foundation.layout.size
    import androidx.compose.foundation.shape.CircleShape
    import androidx.compose.foundation.shape.RoundedCornerShape
    import androidx.compose.material.icons.rounded.Add
    import androidx.compose.material.icons.rounded.Bolt
    import androidx.compose.material.icons.rounded.Power
    import androidx.compose.material3.AlertDialog
    import androidx.compose.material3.CircularProgressIndicator
    import androidx.compose.material3.MaterialTheme
    import androidx.compose.material3.Surface
    import androidx.compose.material3.Text
    import androidx.compose.material3.TextButton
    import androidx.compose.runtime.Composable
    import androidx.compose.runtime.LaunchedEffect
    import androidx.compose.runtime.getValue
    import androidx.compose.runtime.mutableStateMapOf
    import androidx.compose.runtime.mutableStateOf
    import androidx.compose.runtime.remember
    import androidx.compose.runtime.rememberCoroutineScope
    import androidx.compose.runtime.setValue
    import androidx.compose.ui.Alignment
    import androidx.compose.ui.Modifier
    import androidx.compose.ui.draw.clip
    import androidx.compose.ui.graphics.Color
    import androidx.compose.ui.platform.LocalContext
    import androidx.compose.ui.text.style.TextOverflow
    import androidx.compose.ui.unit.dp
    import androidx.compose.ui.unit.sp
    import androidx.core.content.edit
    import kotlinx.coroutines.launch
    import org.json.JSONArray
    import org.json.JSONObject

    data class MyDevice(
        val id: String,
        val name: String,
        val switchCode: String
    )

    object MyDeviceStore {
        private const val PREFS = "camp_my_devices"
        private const val KEY = "list"

        fun load(context: Context): List<MyDevice> {
            val arr = runCatching {
                JSONArray(prefs(context).getString(KEY, "[]") ?: "[]")
            }.getOrDefault(JSONArray())
            return (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                MyDevice(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    switchCode = o.optString("code", "switch_1")
                )
            }
        }

        fun save(context: Context, list: List<MyDevice>) {
            val arr = JSONArray()
            list.forEach {
                arr.put(JSONObject().put("id", it.id).put("name", it.name).put("code", it.switchCode))
            }
            prefs(context).edit { putString(KEY, arr.toString()) }
        }

        private fun prefs(context: Context) =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    @Composable
    fun SmartDevicesCard(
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

        var mine by remember { mutableStateOf(MyDeviceStore.load(context)) }
        var found by remember { mutableStateOf<List<TuyaDevice>>(emptyList()) }
        var loading by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf<String?>(null) }
        var showAddDialog by remember { mutableStateOf(false) }
        var pendingRemove by remember { mutableStateOf<MyDevice?>(null) }
        val states = remember { mutableStateMapOf<String, Boolean>() }
        val busy = remember { mutableStateMapOf<String, Boolean>() }

        fun save(list: List<MyDevice>) {
            mine = list
            MyDeviceStore.save(context, list)
        }

        fun toggle(dev: MyDevice) {
            if (busy[dev.id] == true) return
            val next = !(states[dev.id] ?: false)
            scope.launch {
                busy[dev.id] = true
                val res = TuyaCloudClient.switchDevice(
                    region = config.tuyaRegion,
                    clientId = config.tuyaClientId,
                    secret = config.tuyaClientSecret,
                    deviceId = dev.id,
                    code = dev.switchCode,
                    on = next
                )
                busy[dev.id] = false
                res.onSuccess {
                    states[dev.id] = next
                    status = null
                }.onFailure { e ->
                    status = "${dev.name}: ${e.message}"
                }
            }
        }

        fun loadFromCloud() {
            scope.launch {
                loading = true
                status = null
                val res = TuyaCloudClient.listDevices(
                    region = config.tuyaRegion,
                    clientId = config.tuyaClientId,
                    secret = config.tuyaClientSecret,
                    uid = config.tuyaUserOrDeviceId
                )
                loading = false
                res.onSuccess { list ->
                    found = list
                }.onFailure { e ->
                    status = l("Fehler: ", "Error: ") + e.message
                }
            }
        }

        LaunchedEffect(mine, config.tuyaClientId, config.tuyaClientSecret, config.tuyaRegion) {
            if (!config.isTuyaConfigured) return@LaunchedEffect
            mine.forEach { dev ->
                TuyaCloudClient.deviceStatus(
                    region = config.tuyaRegion,
                    clientId = config.tuyaClientId,
                    secret = config.tuyaClientSecret,
                    deviceId = dev.id
                ).onSuccess { map ->
                    val v = map[dev.switchCode]?.lowercase()
                    if (v == "true" || v == "false") {
                        states[dev.id] = v == "true"
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = l("Steckdosen & Schalter", "Sockets & switches"),
                    style = MaterialTheme.typography.titleMedium,
                    color = txt,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .clickable(enabled = config.isTuyaConfigured) {
                            showAddDialog = true
                            loadFromCloud()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = l("Hinzufügen", "Add"),
                        tint = if (config.isTuyaConfigured) accent else sub,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            if (mine.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = card,
                    border = BorderStroke(1.dp, tiles.borderOff),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(enabled = config.isTuyaConfigured) {
                            showAddDialog = true
                            loadFromCloud()
                        }
                ) {
                    Text(
                        text = if (config.isTuyaConfigured) {
                            l(
                                "Tippe auf +, um Smart-Life-Geräte zu übernehmen",
                                "Tap + to import Smart Life devices"
                            )
                        } else {
                            l("Tuya Cloud unter Menü einrichten", "Set up Tuya Cloud in Menu")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = sub,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                mine.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { dev ->
                            val isOn = states[dev.id] ?: false
                            val isBusy = busy[dev.id] == true
                            SmartLifeTile(
                                modifier = Modifier.weight(1f),
                                name = dev.name,
                                status = when {
                                    isBusy -> "..."
                                    isOn -> l("An", "On")
                                    else -> l("Aus", "Off")
                                },
                                isOn = isOn,
                                isBusy = isBusy,
                                accent = accent,
                                card = card,
                                txt = txt,
                                sub = sub,
                                onToggle = { toggle(dev) },
                                onLongClick = { pendingRemove = dev }
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            status?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = SmartThingsVivid.Coral,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
        if (showAddDialog) {
            val candidates = found.filter { f -> mine.none { it.id == f.id } }
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                containerColor = card,
                titleContentColor = txt,
                textContentColor = sub,
                title = { Text(l("Smart-Life-Geräte", "Smart Life devices")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = accent
                            )
                        } else if (candidates.isEmpty()) {
                            Text(
                                text = l(
                                    "Keine weiteren Geräte gefunden.",
                                    "No additional devices found."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = sub
                            )
                        } else {
                            candidates.forEach { dev ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dev.name,
                                        color = txt,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(onClick = {
                                        scope.launch {
                                            val codes = TuyaCloudClient.deviceSwitchCodes(
                                                region = config.tuyaRegion,
                                                clientId = config.tuyaClientId,
                                                secret = config.tuyaClientSecret,
                                                deviceId = dev.id
                                            ).getOrNull() ?: emptyList()
                                            val code = codes.firstOrNull()
                                            if (code == null) {
                                                status = "${dev.name}: " + l(
                                                    "kein Schalterkanal",
                                                    "no switch channel"
                                                )
                                            } else {
                                                save(mine + MyDevice(dev.id, dev.name, code))
                                            }
                                        }
                                    }) {
                                        Text(l("Hinzufügen", "Add"), color = accent)
                                    }

                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { loadFromCloud() }) {
                        Text(l("Neu laden", "Reload"))
                    }
                },
                dismissButton = { Spacer(Modifier.width(8.dp));
                    Button(onClick = { showAddDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) }
                }
            )
        }
        pendingRemove?.let { dev ->
            val idx = mine.indexOfFirst { it.id == dev.id }
            DeviceDetailFullScreen(
                dev = dev, index = idx, totalCount = mine.size, config = config, accent = accent,
                onMoveEarlier = { val copy = mine.toMutableList(); copy.removeAt(idx); copy.add(idx - 1, dev); save(copy); pendingRemove = null },
                onMoveLater = { val copy = mine.toMutableList(); copy.removeAt(idx); copy.add(idx + 1, dev); save(copy); pendingRemove = null },
                onDeleteDevice = { save(mine.filterNot { it.id == dev.id }); pendingRemove = null },
                onDismiss = { pendingRemove = null }
            )
        }
    }
    @OptIn(ExperimentalFoundationApi::class)

    @Composable
    private fun SmartLifeTile(
        modifier: Modifier,
        name: String,
        status: String,
        isOn: Boolean,
        isBusy: Boolean,
        accent: Color,
        card: Color,
        txt: Color,
        sub: Color,
        onToggle: () -> Unit,
        onLongClick: () -> Unit
    ) {
        val tiles = LocalTileTokens.current
        val shape = RoundedCornerShape(22.dp)
        Surface(
            shape = shape,
            color = if (isOn) tiles.cardOn else card,
            border = BorderStroke(1.dp, if (isOn) tiles.borderOn else tiles.borderOff),
            modifier = modifier
                .height(118.dp)
                .clip(shape)
                .combinedClickable(
                    onClick = onToggle,
                    onLongClick = onLongClick
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (isOn) accent.copy(alpha = 0.22f)
                                else sub.copy(alpha = 0.12f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Power,
                            contentDescription = null,
                            tint = if (isOn) accent else sub,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isOn) tiles.powerBgOn else tiles.powerBgOff)
                            .clickable(enabled = !isBusy, onClick = onToggle),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = if (isOn) tiles.powerIconOn else accent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = if (isOn) tiles.powerIconOn else tiles.powerIconOff,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = txt,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isOn) accent else sub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }



