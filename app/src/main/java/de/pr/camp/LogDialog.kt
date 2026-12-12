package de.pr.camp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.AutoAwesome
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var eintraege by remember { mutableStateOf(AppLog.all(context)) }
    var filterIdx by remember { mutableIntStateOf(0) }; val scope = rememberCoroutineScope(); var aiLoading by remember { mutableStateOf(false) }; var aiSummary by remember { mutableStateOf<String?>(null) }
    val filters = listOf("Alle", "Geräte", "Heizung", "Strom", "Fehler")
    val format = remember { SimpleDateFormat("dd.MM. • HH:mm:ss", Locale.GERMANY) }

    val filtered = remember(eintraege, filterIdx) {
        when (filterIdx) {
            1 -> eintraege.filter { it.message.contains("Grund:") || it.message.contains("Überwachung") || it.message.contains("Eingeschaltet") || it.message.contains("Ausgeschaltet") }
            2 -> eintraege.filter { it.source.contains("Thermostat", true) || it.source.contains("Heidenfeld", true) || it.message.contains("Heidenfeld", true) }
            3 -> eintraege.filter { it.source.contains("Strom", true) || it.message.contains("Watt", true) || it.message.contains("kWh", true) }
            4 -> eintraege.filter { !it.ok }
            else -> eintraege
        }
    }

    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.95f),
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0B1220),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Logbook", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${filtered.size}", fontSize = 11.sp, color = Color(0xFF64748B))
                    Button(
                        enabled = !aiLoading,
                        onClick = {
                            scope.launch {
                                aiLoading = true
                                val res = GeminiRuleClient.analyzeHamaAndLogs(context)
                                aiLoading = false
                                res.fold(
                                    onSuccess = { txt ->
                                        aiSummary = txt
                                        AppLog.add(context, "Gemini Diagnose", txt, ok = true)
                                        eintraege = AppLog.all(context)
                                    },
                                    onFailure = { aiSummary = it.message ?: "Fehler" }
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFF38BDF8)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        if (aiLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF38BDF8))
                        else Icon(Icons.Rounded.AutoAwesome, contentDescription = "Gemini Analyse", modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filters.size) { idx ->
                        val sel = filterIdx == idx
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (sel) Color(0xFF38BDF8).copy(alpha = 0.22f) else Color(0xFF162032),
                            border = BorderStroke(1.dp, if (sel) Color(0xFF38BDF8) else Color(0xFF243044)),
                            modifier = Modifier.clip(RoundedCornerShape(9.dp)).clickable { filterIdx = idx }
                        ) {
                            Text(filters[idx], fontSize = 11.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, color = if (sel) Color(0xFF38BDF8) else Color(0xFF94A3B8), modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }
                if (aiSummary != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF172554),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(aiSummary!!, fontSize = 12.sp, color = Color(0xFFE0F2FE), lineHeight = 17.sp, modifier = Modifier.padding(10.dp))
                    }
                }
                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                        Text("Keine Einträge in dieser Ansicht.", fontSize = 12.sp, color = Color(0xFF64748B))
                    }
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(filtered) { e ->
                            val dotColor = if (e.ok) Color(0xFF10B981) else Color(0xFFF87171)
                            val mainMsg = e.message.substringBefore(" | Grund:").trim()
                            val reason = if (e.message.contains(" | Grund:")) e.message.substringAfter(" | Grund:").trim() else null
                            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF131C2E), border = BorderStroke(1.dp, Color(0xFF1E293B)), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                    Box(modifier = Modifier.padding(top = 5.dp).size(8.dp).clip(CircleShape).background(dotColor))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Surface(shape = RoundedCornerShape(6.dp), color = dotColor.copy(alpha = 0.14f)) {
                                                Text(e.source, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = dotColor, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                            Text(format.format(Date(e.timeMillis)), fontSize = 10.sp, color = Color(0xFF64748B))
                                        }
                                        Text(mainMsg, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = Color(0xFFF1F5F9), lineHeight = 16.sp)
                                        if (reason != null) Text("Grund: $reason", fontSize = 11.sp, color = Color(0xFF38BDF8))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (eintraege.isNotEmpty()) {
                Button(onClick = { AppLog.clear(context); eintraege = emptyList() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D), contentColor = Color(0xFFFCA5A5)), shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(20.dp))
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
            }
        }
    )
}
