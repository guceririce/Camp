package de.pr.camp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import android.app.TimePickerDialog
import androidx.compose.ui.platform.LocalContext
import java.util.Calendar
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GoogleHomeRuleEditor(
    initialActive: Boolean = true,
    initialTrigger: TriggerType = TriggerType.GEOFENCE_ENTER,
    initialConditions: Set<String> = emptySet(),
    initialDays: Set<String> = emptySet(),
    initialEndTime: String? = null,
    initialGeofenceRadius: Int = 500,
    initialActions: List<ActionSlot> = emptyList(),
    initialDeviceActions: List<DeviceRuleAction> = emptyList(),
    onDismiss: () -> Unit = {},
    onSave: (
        active: Boolean,
        trigger: TriggerType,
        conditions: Set<String>,
        days: Set<String>,
        endTime: String?,
        geofenceRadius: Int,
        actions: List<ActionSlot>,
        deviceActions: List<DeviceRuleAction>
    ) -> Unit = { _, _, _, _, _, _, _, _ -> }
) {
    val context = LocalContext.current
    val bgDark = Color(0xFF020617)
    val cardDark = Color(0xFF0F172A)
    val borderDark = Color(0xFF1E293B)
    val blueAccent = Color(0xFF38BDF8)

    var isActive by remember { mutableStateOf(initialActive) }
    var selectedTrigger by remember { mutableStateOf(initialTrigger) }
    var conditions by remember(initialConditions) { mutableStateOf(initialConditions) }
    var selectedDays by remember { mutableStateOf(initialDays) }
    var endTime by remember { mutableStateOf(initialEndTime) }
    var geofenceRadius by remember { mutableIntStateOf(initialGeofenceRadius.coerceIn(100, 5000)) }
    val useEnglishLabels = false
    var actions by remember { mutableStateOf(initialActions) }
    var deviceActions by remember { mutableStateOf(initialDeviceActions) }

    var showGeofenceDialog by remember { mutableStateOf(false) }
    var geofenceDraft by remember { mutableStateOf(geofenceRadius.toString()) }
    var geofenceError by remember { mutableStateOf<String?>(null) }
    var showAddActionDialog by remember { mutableStateOf(false) }

    val triggerOptions = remember { TriggerType.entries.toList() }
    val conditionOptions = remember {
        listOf(
            "SUNRISE" to "Sonnenaufgang",
            "SUNSET" to "Sonnenuntergang",
            "BATTERY_LOW" to "Batterie niedrig",
            "SHORE_POWER" to "Landstrom"
        )
    }
    val dayOptions = remember { listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So") }

    val showSunBanner = selectedTrigger.name.contains("SUN", ignoreCase = true) ||
        conditions.contains("SUNRISE") ||
        conditions.contains("SUNSET")

    Surface(
        color = bgDark,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Kopfzeile + Aktiv/Inaktiv
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Routine bearbeiten",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "${if (isActive) "Aktiv" else "Inaktiv"} · ${selectedDays.size} Tage · ${actions.size + deviceActions.size} Aktionen",
                        fontSize = 12.sp,
                        color = if (isActive) Color(0xFF34D399) else Color(0xFF94A3B8)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(2.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isActive) Color(0xFF10B981).copy(alpha = 0.26f) else Color(0xFF111827),
                            border = BorderStroke(1.5.dp, if (isActive) Color(0xFF34D399) else borderDark),
                            modifier = Modifier.clickable { isActive = true }
                        ) {
                            Text(
                                text = "Aktiv",
                                fontSize = 12.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (isActive) Color(0xFFECFDF5) else Color(0xFF94A3B8),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (!isActive) Color(0xFFEF4444).copy(alpha = 0.22f) else Color(0xFF111827),
                            border = BorderStroke(1.5.dp, if (!isActive) Color(0xFFF87171) else borderDark),
                            modifier = Modifier.clickable { isActive = false }
                        ) {
                            Text(
                                text = "Inaktiv",
                                fontSize = 12.sp,
                                fontWeight = if (!isActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (!isActive) Color(0xFFFEF2F2) else Color(0xFF94A3B8),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
Switch(
                        checked = isActive,
                        onCheckedChange = { isActive = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF0EA5E9)
                        )
                    )
                }
            }

            if (showSunBanner) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0EA5E9).copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, blueAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "SA/SU-Hinweis: Sonnenauf- und -untergangszeiten richten sich nach Standort & Geofence.",
                        fontSize = 12.sp,
                        color = Color(0xFFE0F2FE),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // 1. Trigger (2-Zeilen-Grid, kein Scrollen)
            SectionCard(title = "1. Trigger", cardDark = cardDark, borderDark = borderDark) {
                val rows = triggerOptions.chunked(((triggerOptions.size + 1) / 2).coerceAtLeast(1))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { tr ->
                                val sel = tr == selectedTrigger
                                val lbl = triggerLabel(tr, useEnglishLabels)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (sel) blueAccent.copy(alpha = 0.22f) else Color(0xFF111827),
                                    border = BorderStroke(1.dp, if (sel) blueAccent else borderDark),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedTrigger = tr }
                                ) {
                                    Text(
                                        text = lbl,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (sel) Color.White else Color(0xFFCBD5E1),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Conditions (Grid)
            SectionCard(title = "2. Bedingungen", cardDark = cardDark, borderDark = borderDark) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    conditionOptions.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { (key, label) ->
                                val active = isConditionActive(conditions, key)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) Color(0xFF10B981).copy(alpha = 0.28f) else Color(0xFF111827),
                                    border = BorderStroke(1.5.dp, if (active) Color(0xFF34D399) else borderDark),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            conditions = toggleCondition(conditions, key)
                                        }
                                ) {
                                    Text(
                                        text = conditionLabel(key, useEnglishLabels, label),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) Color(0xFFECFDF5) else Color(0xFFCBD5E1),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Optional (Wochentage, Endzeit, Geofence 100–5000m)
            SectionCard(title = "3. Optional", cardDark = cardDark, borderDark = borderDark) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Wochentage", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        dayOptions.forEach { day ->
                            val sel = selectedDays.contains(day)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) blueAccent.copy(alpha = 0.24f) else Color(0xFF111827),
                                border = BorderStroke(1.dp, if (sel) blueAccent else borderDark),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        selectedDays = if (sel) selectedDays - day else selectedDays + day
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                    Text(day, fontSize = 11.5.sp, color = Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Endzeit", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            Text(
                                text = endTime ?: "Keine gesetzt",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (endTime != null) blueAccent else Color(0xFF64748B)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(null to "Keine", "22:00" to "22:00", "23:30" to "23:30").forEach { (valTime, label) ->
                                val sel = endTime == valTime
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) blueAccent.copy(alpha = 0.24f) else Color(0xFF111827),
                                    border = BorderStroke(1.dp, if (sel) blueAccent else borderDark),
                                    modifier = Modifier.clickable { endTime = valTime }
                                ) {
                                    Text(
                                        label,
                                        fontSize = 12.sp,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            val isCustom = endTime != null && endTime != "22:00" && endTime != "23:30"
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isCustom) Color(0xFF10B981).copy(alpha = 0.22f) else Color(0xFF111827),
                                border = BorderStroke(1.dp, if (isCustom) Color(0xFF34D399) else borderDark),
                                modifier = Modifier.clickable {
                                    val cal = Calendar.getInstance()
                                    val parts = endTime?.split(":")
                                    val startHour = parts?.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.HOUR_OF_DAY)
                                    val startMin = parts?.getOrNull(1)?.toIntOrNull() ?: cal.get(Calendar.MINUTE)
                                    TimePickerDialog(
                                        context,
                                        { _, h, m -> endTime = "%02d:%02d".format(h, m) },
                                        startHour,
                                        startMin,
                                        true
                                    ).show()
                                }
                            ) {
                                Text(
                                    text = if (isCustom) endTime!! else "Frei…",
                                    fontSize = 12.sp,
                                    fontWeight = if (isCustom) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCustom) Color(0xFF34D399) else blueAccent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    GeofenceDistanceStepper(
                        radiusMeters = geofenceRadius,
                        onRadiusChange = { geofenceRadius = it.coerceIn(100, 5000) }
                    )
                }
            }

            // 4. Aktionen
            SectionCard(title = "4. Aktionen", cardDark = cardDark, borderDark = borderDark) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.forEach { slot ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF111827),
                            border = BorderStroke(1.dp, borderDark),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(slot.titleDe, fontSize = 13.sp, color = Color.White)
                                Text(
                                    "Entfernen",
                                    fontSize = 12.sp,
                                    color = Color(0xFFF87171),
                                    modifier = Modifier.clickable { actions = actions - slot }
                                )
                            }
                        }
                    }
                    deviceActions.forEach { dev ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF111827),
                            border = BorderStroke(1.dp, borderDark),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${dev.deviceName} (${if (dev.turnOn) "AN" else "AUS"})",
                                    fontSize = 13.sp,
                                    color = Color.White
                                )
                                Text(
                                    "Entfernen",
                                    fontSize = 12.sp,
                                    color = Color(0xFFF87171),
                                    modifier = Modifier.clickable { deviceActions = deviceActions - dev }
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cardDark,
                        border = BorderStroke(1.dp, borderDark),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAddActionDialog = true }
                    ) {
                        Text(
                            "+ Aktion hinzufügen (Gerät oder Heidenfeld)",
                            fontSize = 13.sp,
                            color = blueAccent,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Speichern / Abbrechen
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = borderDark, contentColor = Color.White),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Abbrechen")
                }
                Button(
                    onClick = {
                        val snapshotConditions = conditions.toSet()
                        onSave(
                            isActive,
                            selectedTrigger,
                            snapshotConditions,
                            selectedDays,
                            endTime,
                            geofenceRadius,
                            actions,
                            deviceActions
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7), contentColor = Color.White),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Speichern")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showGeofenceDialog) {
        AlertDialog(
            onDismissRequest = { showGeofenceDialog = false },
            containerColor = cardDark,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Radius manuell eingeben", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = geofenceDraft,
                        onValueChange = {
                            geofenceDraft = it.filter { ch -> ch.isDigit() }
                            geofenceError = null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text("Meter (100–5000)") }
                    )
                    if (geofenceError != null) {
                        Text(geofenceError!!, color = Color(0xFFF87171), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = geofenceDraft.toIntOrNull()
                    if (v == null || v !in 100..5000) {
                        geofenceError = "Bitte 100 bis 5000 m eingeben."
                    } else {
                        geofenceRadius = v
                        showGeofenceDialog = false
                    }
                }) {
                    Text("Übernehmen", color = blueAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGeofenceDialog = false }) {
                    Text("Abbrechen", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    if (showAddActionDialog) {
        val devs = remember { MyDeviceStore.load(context) }
        AlertDialog(
            onDismissRequest = { showAddActionDialog = false },
            containerColor = cardDark,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Aktion hinzufügen", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(ActionSlot.HEIDENFELD_ON, ActionSlot.HEIDENFELD_OFF).forEach { sl ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = borderDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (sl !in actions) actions = actions + sl
                                    showAddActionDialog = false
                                }
                        ) {
                            Text(sl.titleDe, fontSize = 13.sp, modifier = Modifier.padding(10.dp))
                        }
                    }
                    devs.forEach { d ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(d.name, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.22f),
                                modifier = Modifier.clickable {
                                    deviceActions = deviceActions + DeviceRuleAction(d.id, d.name, d.switchCode, true)
                                    showAddActionDialog = false
                                }
                            ) {
                                Text("AN", fontSize = 11.sp, color = Color(0xFF10B981), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF87171).copy(alpha = 0.22f),
                                modifier = Modifier.clickable {
                                    deviceActions = deviceActions + DeviceRuleAction(d.id, d.name, d.switchCode, false)
                                    showAddActionDialog = false
                                }
                            ) {
                                Text("AUS", fontSize = 11.sp, color = Color(0xFFF87171), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showAddActionDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = borderDark, contentColor = Color(0xFFCBD5E1)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    cardDark: Color,
    borderDark: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardDark,
        border = BorderStroke(1.dp, borderDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            content()
        }
    }
}

@Composable
private fun GeofenceDistanceStepper(
    radiusMeters: Int,
    onRadiusChange: (Int) -> Unit
) {
    var showManualDialog by remember { mutableStateOf(false) }
    var draftText by remember(radiusMeters) { mutableStateOf(radiusMeters.toString()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF111827),
        border = BorderStroke(1.dp, Color(0xFF1E293B)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        draftText = radiusMeters.toString()
                        errorText = null
                        showManualDialog = true
                    }
                    .padding(vertical = 2.dp)
            ) {
                Text(
                    text = "Geofence-Radius (tippen für Eingabe)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE2E8F0)
                )
                Text(
                    text = "${radiusMeters} m",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF38BDF8)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1E293B),
                    modifier = Modifier
                        .size(34.dp)
                        .clickable { onRadiusChange((radiusMeters - 100).coerceAtLeast(100)) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("-", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0EA5E9).copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    modifier = Modifier
                        .size(34.dp)
                        .clickable { onRadiusChange((radiusMeters + 100).coerceAtMost(5000)) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("+", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            containerColor = Color(0xFF0F172A),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Radius manuell eingeben", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { input ->
                            draftText = input.filter { it.isDigit() }
                            errorText = null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text("Meter (100–5000)") }
                    )
                    if (errorText != null) {
                        Text(errorText!!, color = Color(0xFFF87171), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = draftText.toIntOrNull()
                    if (parsed == null || parsed !in 100..5000) {
                        errorText = "Bitte einen Wert zwischen 100 und 5000 m eingeben."
                    } else {
                        onRadiusChange(parsed)
                        showManualDialog = false
                    }
                }) {
                    Text("Übernehmen", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text("Abbrechen", color = Color(0xFF94A3B8))
                }
            }
        )
    }
}
@Composable
fun GoogleHomeRuleEditor(
    initialRule: Rule?,
    existingRules: List<Rule> = emptyList(),
    onSave: (Rule) -> Unit,
    onDelete: (() -> Unit)? = null,
    onCancel: () -> Unit = {}
) {
    val base = initialRule ?: Rule(
        id = java.util.UUID.randomUUID().toString(),
        name = "Neue Routine",
        enabled = true,
        trigger = TriggerType.GEOFENCE_ENTER,
        hour = 8,
        minute = 0,
        days = emptySet(),
        actions = emptyList(),
        sunOffsetMinutes = 0,
        deviceActions = emptyList(),
        endHour = null
    )

    GoogleHomeRuleEditor(
        initialActive = base.enabled,
        initialTrigger = base.trigger,
        initialGeofenceRadius = 500,
        initialActions = base.actions,
        initialDeviceActions = base.deviceActions,
        onDismiss = onCancel,
        onSave = { active, trigger, savedConditions, _, _, _, actions, deviceActions ->
            val duplicateName = existingRules.any { it.id != base.id && it.name.equals(base.name, ignoreCase = true) }
            val nextName = if (duplicateName) "${base.name} (Kopie)" else base.name
            onSave(
                base.copy(
                    name = nextName,
                    enabled = active,
                    trigger = trigger,
                    actions = actions,
                    deviceActions = deviceActions
                )
            )
        }
    )
    // Falls onDelete gesetzt ist, wird es in RulesScreen bereits über editing?.let verwaltet;
    // bei Bedarf kann hier ein zusätzlicher Delete-Button ergänzt werden.
    val _unusedDelete = onDelete
}
private fun triggerLabel(trigger: TriggerType, english: Boolean): String = when (trigger.name) {
    "GEOFENCE_ENTER" -> if (english) "Geofence Enter" else "Ankunft"
    "GEOFENCE_EXIT" -> if (english) "Geofence Exit" else "Verlassen"
    else -> {
        val base = trigger.name.replace('_', ' ').lowercase()
        if (english) base.replaceFirstChar { it.uppercase() } else base.replaceFirstChar { it.uppercase() }
    }
}

private fun conditionLabel(key: String, english: Boolean, fallbackDe: String): String = when (key.uppercase()) {
    "INSIDE", "ENTER", "GEOFENCE_ENTER" -> if (english) "Geofence Enter" else "Ankunft"
    "OUTSIDE", "EXIT", "GEOFENCE_EXIT" -> if (english) "Geofence Exit" else "Verlassen"
    "SUNRISE" -> if (english) "Sunrise" else "Sonnenaufgang"
    "SUNSET" -> if (english) "Sunset" else "Sonnenuntergang"
    "BATTERY_LOW" -> if (english) "Battery Low" else "Batterie schwach"
    "SHORE_POWER" -> if (english) "Shore Power" else "Landstrom"
    else -> if (english) key.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() } else fallbackDe
}

private fun conditionAliases(key: String): Set<String> = when (key.uppercase()) {
    "INSIDE", "ENTER", "GEOFENCE_ENTER" -> setOf("INSIDE", "ENTER", "GEOFENCE_ENTER")
    "OUTSIDE", "EXIT", "GEOFENCE_EXIT" -> setOf("OUTSIDE", "EXIT", "GEOFENCE_EXIT")
    else -> setOf(key)
}

private fun isConditionActive(conditions: Set<String>, key: String): Boolean {
    val upperSet = conditions.map { it.uppercase() }.toSet()
    return conditionAliases(key).any { it.uppercase() in upperSet }
}

private fun toggleCondition(conditions: Set<String>, key: String): Set<String> {
    val aliases = conditionAliases(key)
    val upperAliases = aliases.map { it.uppercase() }.toSet()
    val isCurrentlyActive = conditions.any { it.uppercase() in upperAliases }
    return if (isCurrentlyActive) {
        conditions.filterNot { it.uppercase() in upperAliases }.toSet()
    } else {
        conditions + key
    }
}
