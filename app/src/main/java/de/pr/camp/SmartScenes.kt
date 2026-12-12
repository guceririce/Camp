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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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

data class SavedScene(
    val sceneId: String,
    val name: String,
    val homeId: String,
    val isV2Rule: Boolean
)

object SavedSceneStore {
    private const val PREFS = "camp_saved_scenes"
    private const val KEY = "list"

    fun load(context: Context): List<SavedScene> {
        val raw = prefs(context).getString(KEY, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id")
            if (id.isBlank()) return@mapNotNull null
            SavedScene(
                sceneId = id,
                name = o.optString("name", "Szene"),
                homeId = o.optString("homeId"),
                isV2Rule = o.optBoolean("v2", false)
            )
        }
    }

    fun save(context: Context, list: List<SavedScene>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.sceneId)
                    .put("name", it.name)
                    .put("homeId", it.homeId)
                    .put("v2", it.isV2Rule)
            )
        }
        prefs(context).edit { putString(KEY, arr.toString()) }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SmartScenesCard(
    config: CockpitConfig,
    card: Color,
    txt: Color,
    sub: Color,
    accent: Color
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tiles = LocalTileTokens.current
    val en = LocalAppLang.current == "en"
    fun l(de: String, eng: String): String = if (en) eng else de

    var mine by remember { mutableStateOf(SavedSceneStore.load(context)) }
    var found by remember { mutableStateOf<List<TuyaScene>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<SavedScene?>(null) }
    val busy = remember { mutableStateMapOf<String, Boolean>() }

    fun persist(list: List<SavedScene>) {
        mine = list
        SavedSceneStore.save(context, list)
    }

    fun loadScenes() {
        scope.launch {
            loading = true
            status = null
            val res = TuyaCloudClient.fetchSmartLifeScenes(
                region = config.tuyaRegion,
                clientId = config.tuyaClientId,
                secret = config.tuyaClientSecret,
                uidOrDeviceOrHomeId = config.tuyaUserOrDeviceId.ifBlank { config.tuyaHomeId }
            )
            loading = false
            res.onSuccess { result ->
                found = result.scenes
            }.onFailure { err ->
                status = err.message
            }
        }
    }

    fun runScene(scene: SavedScene) {
        if (busy[scene.sceneId] == true) return
        scope.launch {
            busy[scene.sceneId] = true
            status = null
            val res = TuyaCloudClient.triggerScene(
                region = config.tuyaRegion,
                clientId = config.tuyaClientId,
                secret = config.tuyaClientSecret,
                homeId = scene.homeId.ifBlank { config.tuyaHomeId },
                sceneId = scene.sceneId,
                isV2Rule = scene.isV2Rule
            )
            busy[scene.sceneId] = false
            res.onSuccess {
                AppLog.add(context, "IR/RF", scene.name, ok = true)
            }.onFailure { err ->
                status = "${scene.name}: ${err.message}"
                AppLog.add(context, "IR/RF", "${scene.name}: ${err.message}", ok = false)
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
                text = l("IR / RF Szenen", "IR / RF scenes"),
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
                        loadScenes()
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

        if (mine.isNotEmpty()) {
            mine.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { scene ->
                        val isBusy = busy[scene.sceneId] == true
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = card,
                            border = BorderStroke(1.dp, tiles.borderOff),
                            modifier = Modifier
                                .weight(1f)
                                .height(112.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .combinedClickable(
                                    onClick = { runScene(scene) },
                                    onLongClick = { pendingRemove = scene }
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
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SettingsRemote,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(tiles.powerBgOff),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isBusy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                                color = accent
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = scene.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                    color = txt,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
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
        val candidates = found.filter { f -> mine.none { it.sceneId == f.sceneId } }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = card,
            titleContentColor = txt,
            textContentColor = sub,
            title = { Text(l("Smart-Life-Szenen", "Smart Life scenes")) },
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
                                "Keine weiteren Szenen gefunden.",
                                "No additional scenes found."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = sub
                        )
                    } else {
                        candidates.forEach { scene ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = scene.name,
                                    color = txt,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    persist(
                                        mine + SavedScene(
                                            sceneId = scene.sceneId,
                                            name = scene.name,
                                            homeId = scene.homeId,
                                            isV2Rule = scene.isV2Rule
                                        )
                                    )
                                }) {
                                    Text(l("Hinzufügen", "Add"), color = accent)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { loadScenes() }) {
                    Text(l("Neu laden", "Reload"))
                }
            },
            dismissButton = { Spacer(Modifier.width(8.dp));
                Button(onClick = { showAddDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) }
            }
        )
    }
    pendingRemove?.let { scene ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            containerColor = card,
            titleContentColor = txt,
            textContentColor = sub,
            title = { Text(scene.name) },
            text = { Text(l("Szene aus der App entfernen?", "Remove scene from the app?")) },
            confirmButton = {
                TextButton(onClick = {
                    persist(mine.filter { it.sceneId != scene.sceneId })
                    pendingRemove = null
                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D), contentColor = Color(0xFFFCA5A5)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(20.dp)) }
            },
            dismissButton = { Spacer(Modifier.width(8.dp));
                Button(onClick = { pendingRemove = null }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) }
            }
        )
    }
}

