package de.pr.camp

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Ein Smart-Life-Gerät, das in dieser App gesteuert wird. */
data class MyDevice(
    val id: String,
    val name: String,
    val switchCode: String
)

/** Speichert die ausgewählten Geräte lokal. */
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
        prefs(context).edit().putString(KEY, arr.toString()).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Karte: Geräte aus Smart Life laden, hinzufügen, ein- und ausschalten. */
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
    val en = LocalAppLang.current == "en"
    fun l(de: String, eng: String): String = if (en) eng else de

    var mine by remember { mutableStateOf(MyDeviceStore.load(context)) }
    var found by remember { mutableStateOf<List<TuyaDevice>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val states = remember { mutableStateMapOf<String, Boolean>() }

    fun save(list: List<MyDevice>) {
        mine = list
        MyDeviceStore.save(context, list)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = card)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = l("Smart-Life-Geräte", "Smart Life devices"),
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = txt
            )
            Text(
                text = l(
                    "Lade Steckdosen und Lichter aus Smart Life und füge sie hier hinzu. Die UID steht unter ⚙ → Smart Life Cloud.",
                    "Load sockets and lights from Smart Life and add them here. The UID is under ⚙ → Smart Life Cloud."
                ),
                fontSize = 12.sp,
                color = sub
            )

            Button(
                onClick = {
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
                            status = l("${list.size} Geräte gefunden", "${list.size} devices found")
                        }.onFailure { e ->
                            status = l("Fehler: ", "Error: ") + e.message
                        }
                    }
                },
                enabled = !loading && config.isTuyaConfigured,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    if (loading) l("Lade ...", "Loading...")
                    else l("Geräte aus Smart Life laden", "Load devices from Smart Life")
                )
            }

            found.filter { f -> mine.none { it.id == f.id } }.forEach { dev ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = dev.name, color = txt, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        scope.launch {
                            val codes = TuyaCloudClient.deviceSwitchCodes(
                                region = config.tuyaRegion,
                                clientId = config.tuyaClientId,
                                secret = config.tuyaClientSecret,
                                deviceId = dev.id
                            ).getOrNull() ?: emptyList()
                            val code = codes.firstOrNull()
                            if (code == null) {
                                status = dev.name + ": " + l("kein schaltbarer Schalter gefunden", "no switchable channel found")
                            } else {
                                save(mine + MyDevice(dev.id, dev.name, code))
                            }
                        }
                    }) {
                        Text(l("Hinzufügen", "Add"), color = accent)
                    }
                }
            }

            mine.forEach { dev ->
                val on = states[dev.id] ?: false
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = dev.name, color = txt)
                        Text(text = dev.switchCode, fontSize = 11.sp, color = sub)
                    }
                    TextButton(onClick = { save(mine.filter { it.id != dev.id }) }) {
                        Text(l("Entfernen", "Remove"), color = sub)
                    }
                    Switch(
                        checked = on,
                        onCheckedChange = { neu ->
                            scope.launch {
                                val res = TuyaCloudClient.switchDevice(
                                    region = config.tuyaRegion,
                                    clientId = config.tuyaClientId,
                                    secret = config.tuyaClientSecret,
                                    deviceId = dev.id,
                                    code = dev.switchCode,
                                    on = neu
                                )
                                res.onSuccess {
                                    states[dev.id] = neu
                                    status = dev.name + ": " + (if (neu) l("an", "on") else l("aus", "off"))
                                }.onFailure { e ->
                                    status = dev.name + ": " + e.message
                                }
                            }
                        }
                    )
                }
            }

            status?.let {
                Text(text = it, fontSize = 12.sp, color = accent)
            }
        }
    }
}