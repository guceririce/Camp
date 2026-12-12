package de.pr.camp

import android.app.TimePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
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
import java.time.DayOfWeek
import java.util.Locale
import java.util.UUID

@Composable
fun GoogleHomeRuleEditor(
    initialRule: Rule?,
    onSave: (Rule) -> Unit,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initialRule?.name ?: "") }
    var enabled by remember { mutableStateOf(initialRule?.enabled ?: true) }
    var trigger by remember { mutableStateOf(initialRule?.trigger ?: TriggerType.TIME) }
    var hour by remember { mutableIntStateOf(initialRule?.hour ?: 20) }
    var minute by remember { mutableIntStateOf(initialRule?.minute ?: 0) }
    var sunOffset by remember { mutableIntStateOf(initialRule?.sunOffsetMinutes ?: 0) }
    var days by remember { mutableStateOf(initialRule?.days ?: DayOfWeek.entries.toSet()) }
    var actions by remember { mutableStateOf(initialRule?.actions ?: emptyList()) }
    var deviceActions by remember { mutableStateOf(initialRule?.deviceActions ?: emptyList()) }
    var hasEndTime by remember { mutableStateOf(initialRule?.endHour != null) }
    var endHour by remember { mutableIntStateOf(initialRule?.endHour ?: 23) }
    var endMinute by remember { mutableIntStateOf(initialRule?.endMinute ?: 0) }
    var showAddActionDialog by remember { mutableStateOf(false) }

    val blueAccent = Color(0xFF38BDF8)
    val cardDark = Color(0xFF131C2E)
    val borderDark = Color(0xFF1E293B)

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0B1220)).safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Google-Home Top-Bar mit einheitlichen abgerundeten Icon-Buttons
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = Color(0xFF162032), modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onCancel)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Zurück", tint = Color.White, modifier = Modifier.size(20.dp)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) {
                    Button(onClick = onDelete, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D), contentColor = Color(0xFFFCA5A5)), shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(20.dp))
                    }
                }
                Button(
                    onClick = {
                        val finalName = name.trim().ifBlank { "Wohnwagen Routine" }
                        onSave(Rule(
                            id = initialRule?.id ?: UUID.randomUUID().toString(),
                            name = finalName,
                            enabled = enabled,
                            trigger = trigger,
                            hour = hour,
                            minute = minute,
                            days = days.ifEmpty { DayOfWeek.entries.toSet() },
                            actions = actions,
                            sunOffsetMinutes = sunOffset,
                            deviceActions = deviceActions,
                            endHour = if (hasEndTime) endHour else null,
                            endMinute = if (hasEndTime) endMinute else null
                        ))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = blueAccent, contentColor = Color(0xFF0F172A)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) { Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp)) }
            }
        }
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            // Großer Titel wie Google Home
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Name der Routine...", fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = Color.White),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Zweigeteilter Pill-Switch (Aktiv | Inaktiv) wie Google Home
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF162032)).padding(4.dp)) {
                listOf(true to "Aktiv", false to "Inaktiv").forEach { (isAct, lbl) ->
                    val sel = enabled == isAct
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                            .background(if (sel) blueAccent.copy(alpha = 0.25f) else Color.Transparent)
                            .clickable { enabled = isAct }
                            .padding(vertical = 10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (sel) Icon(Icons.Rounded.Check, contentDescription = null, tint = blueAccent, modifier = Modifier.size(16.dp))
                            Text(lbl, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp, color = if (sel) blueAccent else Color(0xFF94A3B8))
                        }
                    }
                }
            }

            // Sektion 1: Starters (Auslöser)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Starter (Auslöser)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TriggerType.TIME to "Uhrzeit", TriggerType.SUNRISE to "Sonnenaufgang", TriggerType.SUNSET to "Sonnenuntergang").forEach { (tVal, lbl) ->
                        val sel = trigger == tVal
                        Surface(shape = RoundedCornerShape(10.dp), color = if (sel) blueAccent.copy(alpha = 0.22f) else cardDark, border = BorderStroke(1.dp, if (sel) blueAccent else borderDark), modifier = Modifier.clickable { trigger = tVal }) {
                            Text(lbl, fontSize = 12.sp, color = if (sel) blueAccent else Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp), color = cardDark, border = BorderStroke(1.dp, borderDark),
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (trigger == TriggerType.TIME) TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
                    }
                ) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (trigger == TriggerType.TIME) Icons.Rounded.Schedule else Icons.Rounded.WbTwilight, contentDescription = null, tint = blueAccent, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (trigger == TriggerType.TIME) String.format(Locale.GERMANY, "Um %02d:%02d Uhr", hour, minute) else if (trigger == TriggerType.SUNRISE) "Bei Sonnenaufgang" else "Bei Sonnenuntergang", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White)
                            Text(if (trigger == TriggerType.TIME) "Tippen zum Ändern der Startzeit" else "Automatisch nach Wohnwagen-Standort", fontSize = 11.5.sp, color = Color(0xFF94A3B8))
                        }
                    }
                }
            }

            // Sektion 2: Conditions (Wochentage & optionale Ausschaltzeit)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bedingungen (optional)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf(DayOfWeek.MONDAY to "Mo", DayOfWeek.TUESDAY to "Di", DayOfWeek.WEDNESDAY to "Mi", DayOfWeek.THURSDAY to "Do", DayOfWeek.FRIDAY to "Fr", DayOfWeek.SATURDAY to "Sa", DayOfWeek.SUNDAY to "So").forEach { (d, lbl) ->
                        val sel = d in days
                        Surface(shape = CircleShape, color = if (sel) blueAccent.copy(alpha = 0.25f) else cardDark, border = BorderStroke(1.dp, if (sel) blueAccent else borderDark), modifier = Modifier.size(38.dp).clip(CircleShape).clickable { days = if (sel) days - d else days + d }) {
                            Box(contentAlignment = Alignment.Center) { Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (sel) blueAccent else Color(0xFF94A3B8)) }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp), color = cardDark, border = BorderStroke(1.dp, borderDark),
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (!hasEndTime) { hasEndTime = true; TimePickerDialog(context, { _, h, m -> endHour = h; endMinute = m }, endHour, endMinute, true).show() }
                        else TimePickerDialog(context, { _, h, m -> endHour = h; endMinute = m }, endHour, endMinute, true).show()
                    }
                ) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(if (hasEndTime) String.format(Locale.GERMANY, "Automatisch beenden um %02d:%02d Uhr", endHour, endMinute) else "Keine automatische Endzeit", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = Color.White)
                            Text("Schaltet gewählte Geräte zur Endzeit wieder aus", fontSize = 11.sp, color = Color(0xFF94A3B8))
                        }
                        Switch(checked = hasEndTime, onCheckedChange = { hasEndTime = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF38BDF8), uncheckedThumbColor = Color(0xFFCBD5E1), uncheckedTrackColor = Color(0xFF334155), uncheckedBorderColor = Color(0xFF64748B)))
                    }
                }
            }
            // Sektion 3: Actions (Aktionen) wie Google Home
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Aktionen", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                    Surface(shape = CircleShape, color = blueAccent.copy(alpha = 0.22f), modifier = Modifier.size(34.dp).clip(CircleShape).clickable { showAddActionDialog = true }) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, contentDescription = "Add", tint = blueAccent, modifier = Modifier.size(20.dp)) }
                    }
                }
                actions.forEach { slot ->
                    Surface(shape = RoundedCornerShape(16.dp), color = cardDark, border = BorderStroke(1.dp, borderDark), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(slot.titleDe, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = Color.White)
                            IconButton(onClick = { actions = actions - slot }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp)) }
                        }
                    }
                }
                deviceActions.forEachIndexed { idx, da ->
                    Surface(shape = RoundedCornerShape(16.dp), color = cardDark, border = BorderStroke(1.dp, borderDark), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(da.deviceName, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = Color.White)
                                Text(if (da.turnOn) "Einschalten (AN)" else "Ausschalten (AUS)", fontSize = 11.5.sp, color = if (da.turnOn) Color(0xFF10B981) else Color(0xFFF87171))
                            }
                            IconButton(onClick = { deviceActions = deviceActions.filterIndexed { i, _ -> i != idx } }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp)) }
                        }
                    }
                }
                if (actions.isEmpty() && deviceActions.isEmpty()) {
                    Surface(shape = RoundedCornerShape(16.dp), color = cardDark, border = BorderStroke(1.dp, borderDark), modifier = Modifier.fillMaxWidth().clickable { showAddActionDialog = true }) {
                        Text("+ Aktion hinzufügen (Gerät oder Heidenfeld)", fontSize = 13.sp, color = blueAccent, modifier = Modifier.padding(14.dp))
                    }
                }
            }
        }
    }

    if (showAddActionDialog) {
        val devs = remember { MyDeviceStore.load(context) }
        AlertDialog(
            onDismissRequest = { showAddActionDialog = false },
            containerColor = Color(0xFF0F172A), titleContentColor = Color.White, textContentColor = Color(0xFFCBD5E1),
            title = { Text("Aktion hinzufügen", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ActionSlot.HEIDENFELD_ON, ActionSlot.HEIDENFELD_OFF).forEach { sl ->
                        Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF1E293B), modifier = Modifier.fillMaxWidth().clickable { if (sl !in actions) actions = actions + sl; showAddActionDialog = false }) {
                            Text(sl.titleDe, fontSize = 13.sp, modifier = Modifier.padding(10.dp))
                        }
                    }
                    devs.forEach { d ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(d.name, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF10B981).copy(alpha = 0.22f), modifier = Modifier.clickable {
                                deviceActions = deviceActions + DeviceRuleAction(d.id, d.name, d.switchCode, true); showAddActionDialog = false
                            }) { Text("AN", fontSize = 11.sp, color = Color(0xFF10B981), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFF87171).copy(alpha = 0.22f), modifier = Modifier.clickable {
                                deviceActions = deviceActions + DeviceRuleAction(d.id, d.name, d.switchCode, false); showAddActionDialog = false
                            }) { Text("AUS", fontSize = 11.sp, color = Color(0xFFF87171), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showAddActionDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                }
            }
        )
    }
}