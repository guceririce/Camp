package de.pr.camp

import android.app.TimePickerDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.util.Calendar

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
    val lang = LocalAppLang.current
    fun t4(de: String, en: String, tr: String, ru: String): String = translateText(lang, de, en, tr, ru)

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
    var actions by remember { mutableStateOf(initialActions) }
    var deviceActions by remember { mutableStateOf(initialDeviceActions) }
    var showAddActionDialog by remember { mutableStateOf(false) }

    val triggerOptions = remember { TriggerType.entries.toList() }
    val conditionOptions = remember {
        listOf(
            "SUNRISE" to "Sonnenaufgang",
            "SUNSET" to "Sonnenuntergang",
            "AT_HOME" to "Nur Zuhause",
            "TEMP_COLD" to "Kalt (< 15 °C)"
        )
    }
    val dayKeys = remember { listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So") }
    val showSunBanner = selectedTrigger.name.contains("SUN", ignoreCase = true) ||
        conditions.contains("SUNRISE") || conditions.contains("SUNSET")

    Surface(color = bgDark, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = t4("Routine bearbeiten", "Edit routine", "Rutini düzenle", "Редактировать сценарий"),
                        fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White
                    )
                    val activeWord = if (isActive) t4("Aktiv", "Active", "Aktif", "Активен") else t4("Inaktiv", "Inactive", "Pasif", "Неактивен")
                    Text(
                        text = "$activeWord · ${selectedDays.size} ${t4("Tage", "days", "gün", "дн.")} · ${actions.size + deviceActions.size} ${t4("Aktionen", "actions", "eylem", "действ.")}",
                        fontSize = 12.sp,
                        color = if (isActive) Color(0xFF34D399) else Color(0xFF94A3B8)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) Color(0xFF10B981).copy(alpha = 0.26f) else Color(0xFF111827),
                        border = BorderStroke(1.5.dp, if (isActive) Color(0xFF34D399) else borderDark),
                        modifier = Modifier.clickable { isActive = true }
                    ) {
                        Text(t4("Aktiv", "Active", "Aktif", "Активен"), fontSize = 12.sp, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (!isActive) Color(0xFFEF4444).copy(alpha = 0.22f) else Color(0xFF111827),
                        border = BorderStroke(1.5.dp, if (!isActive) Color(0xFFF87171) else borderDark),
                        modifier = Modifier.clickable { isActive = false }
                    ) {
                        Text(t4("Inaktiv", "Inactive", "Pasif", "Неактивен"), fontSize = 12.sp, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                    Switch(checked = isActive, onCheckedChange = { isActive = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF0EA5E9)))
                }
            }

            if (showSunBanner) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF0EA5E9).copy(alpha = 0.14f), border = BorderStroke(1.dp, blueAccent.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = t4("SA/SU-Hinweis: Sonnenauf- und -untergangszeiten richten sich nach Standort & Geofence.", "Sun note: Sunrise and sunset times follow your saved location & geofence.", "Güneş bilgisi: Gün doğumu ve gün batımı saatleri kayıtlı konumunuza göre hesaplanır.", "Подсказка: время восхода и заката рассчитывается по вашей сохранённой геозоне."),
                        fontSize = 12.sp, color = Color(0xFFE0F2FE), modifier = Modifier.padding(12.dp)
                    )
                }
            }

            SectionCard(title = t4("1. Trigger", "1. Trigger", "1. Tetikleyici", "1. Триггер"), cardDark = cardDark, borderDark = borderDark) {
                val rows = triggerOptions.chunked(((triggerOptions.size + 1) / 2).coerceAtLeast(1))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { trItem ->
                                val sel = trItem == selectedTrigger
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (sel) blueAccent.copy(alpha = 0.22f) else Color(0xFF111827),
                                    border = BorderStroke(1.dp, if (sel) blueAccent else borderDark),
                                    modifier = Modifier.weight(1f).clickable { selectedTrigger = trItem }
                                ) {
                                    Text(triggerLabel(trItem, lang), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) Color.White else Color(0xFFCBD5E1), modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp))
                                }
                            }
                        }
                    }
                }
            }

SectionCard(title = t4("2. Bedingungen", "2. Conditions", "2. Koşullar", "2. Условия"), cardDark = cardDark, borderDark = borderDark) {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
conditionOptions.chunked(2).forEach { pair ->
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
pair.forEach { (key, label) ->
val active = isConditionActive(conditions, key)
Surface(
shape = RoundedCornerShape(12.dp),
color = if (active) Color(0xFF10B981).copy(alpha = 0.28f) else Color(0xFF111827),
border = BorderStroke(1.5.dp, if (active) Color(0xFF34D399) else borderDark),
modifier = Modifier.weight(1f).clickable { conditions = toggleCondition(conditions, key) }
) {
Text(conditionLabel(key, lang, label), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) Color(0xFFECFDF5) else Color(0xFFCBD5E1), modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp))
}
}
}
}
}
}
            SectionCard(title = t4("3. Optional", "3. Optional", "3. İsteğe bağlı", "3. Дополнительно"), cardDark = cardDark, borderDark = borderDark) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t4("Wochentage", "Days of week", "Haftanın günleri", "Дни недели"), fontSize = 12.sp, color = Color(0xFF94A3B8))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        dayKeys.forEach { dayKey ->
                            val sel = selectedDays.contains(dayKey)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) blueAccent.copy(alpha = 0.24f) else Color(0xFF111827),
                                border = BorderStroke(1.dp, if (sel) blueAccent else borderDark),
                                modifier = Modifier.weight(1f).clickable { selectedDays = if (sel) selectedDays - dayKey else selectedDays + dayKey }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                    Text(dayShortLabel(dayKey, lang), fontSize = 11.5.sp, color = Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(t4("Endzeit", "End time", "Bitiş saati", "Время окончания"), fontSize = 12.sp, color = Color(0xFF94A3B8))
                        Text(endTime ?: t4("Keine gesetzt", "None set", "Ayarlanmadı", "Не задано"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (endTime != null) blueAccent else Color(0xFF64748B))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(null to t4("Keine", "None", "Yok", "Нет"), "22:00" to "22:00", "23:30" to "23:30").forEach { (valTime, label) ->
                            val sel = endTime == valTime
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) blueAccent.copy(alpha = 0.24f) else Color(0xFF111827),
                                border = BorderStroke(1.dp, if (sel) blueAccent else borderDark),
                                modifier = Modifier.clickable { endTime = valTime }
                            ) {
                                Text(label, fontSize = 12.sp, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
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
                                TimePickerDialog(context, { _, h, m -> endTime = "%02d:%02d".format(h, m) }, parts?.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.HOUR_OF_DAY), parts?.getOrNull(1)?.toIntOrNull() ?: cal.get(Calendar.MINUTE), true).show()
                            }
                        ) {
                            Text(if (isCustom) endTime!! else t4("Frei…", "Custom…", "Özel…", "Своё…"), fontSize = 12.sp, color = if (isCustom) Color(0xFF34D399) else blueAccent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }

                    GeofenceDistanceStepper(radiusMeters = geofenceRadius, lang = lang, onRadiusChange = { geofenceRadius = it.coerceIn(100, 5000) })
                }
            }

            SectionCard(title = t4("4. Aktionen", "4. Actions", "4. Eylemler", "4. Действия"), cardDark = cardDark, borderDark = borderDark) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.forEach { slot ->
                        Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF111827), border = BorderStroke(1.dp, borderDark), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(slotLabel(slot, lang), fontSize = 13.sp, color = Color.White)
                                Text(t4("Entfernen", "Remove", "Kaldır", "Удалить"), fontSize = 12.sp, color = Color(0xFFF87171), modifier = Modifier.clickable { actions = actions - slot })
                            }
                        }
                    }
                    deviceActions.forEach { dev ->
                        Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF111827), border = BorderStroke(1.dp, borderDark), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                val st = if (dev.turnOn) t4("AN", "ON", "AÇIK", "ВКЛ") else t4("AUS", "OFF", "KAPALI", "ВЫКЛ")
                                Text("${dev.deviceName} ($st)", fontSize = 13.sp, color = Color.White)
                                Text(t4("Entfernen", "Remove", "Kaldır", "Удалить"), fontSize = 12.sp, color = Color(0xFFF87171), modifier = Modifier.clickable { deviceActions = deviceActions - dev })
                            }
                        }
                    }
                    Surface(shape = RoundedCornerShape(20.dp), color = cardDark, border = BorderStroke(1.dp, borderDark), modifier = Modifier.fillMaxWidth().clickable { showAddActionDialog = true }) {
                        Text(t4("+ Aktion hinzufügen (Gerät oder Heizstrahler)", "+ Add action (device or heater)", "+ Eylem ekle (cihaz veya ısıtıcı)", "+ Добавить действие (устройство или обогреватель)"), fontSize = 13.sp, color = blueAccent, modifier = Modifier.padding(14.dp))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = borderDark, contentColor = Color.White), modifier = Modifier.weight(1f)) {
                    Text(t4("Abbrechen", "Cancel", "İptal", "Отмена"))
                }
                Button(
                    onClick = { onSave(isActive, selectedTrigger, conditions.toSet(), selectedDays, endTime, geofenceRadius, actions, deviceActions) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7), contentColor = Color.White),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(t4("Speichern", "Save", "Kaydet", "Сохранить"))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
    if (showAddActionDialog) {
        val devs = remember { MyDeviceStore.load(context) }
        AlertDialog(
            onDismissRequest = { showAddActionDialog = false },
            containerColor = cardDark, titleContentColor = Color.White, textContentColor = Color(0xFFCBD5E1),
            title = { Text(t4("Aktion hinzufügen", "Add action", "Eylem ekle", "Добавить действие"), fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ActionSlot.HEIDENFELD_ON, ActionSlot.HEIDENFELD_OFF).forEach { sl ->
                        Surface(shape = RoundedCornerShape(10.dp), color = borderDark, modifier = Modifier.fillMaxWidth().clickable { if (sl !in actions) actions = actions + sl; showAddActionDialog = false }) {
                            Text(slotLabel(sl, lang), fontSize = 13.sp, modifier = Modifier.padding(10.dp))
                        }
                    }
                    devs.forEach { d ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(d.name, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF10B981).copy(alpha = 0.22f), modifier = Modifier.clickable { deviceActions = deviceActions + DeviceRuleAction(d.id, d.name, d.switchCode, true); showAddActionDialog = false }) {
                                Text(t4("AN", "ON", "AÇIK", "ВКЛ"), fontSize = 11.sp, color = Color(0xFF10B981), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFF87171).copy(alpha = 0.22f), modifier = Modifier.clickable { deviceActions = deviceActions + DeviceRuleAction(d.id, d.name, d.switchCode, false); showAddActionDialog = false }) {
                                Text(t4("AUS", "OFF", "KAPALI", "ВЫКЛ"), fontSize = 11.sp, color = Color(0xFFF87171), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showAddActionDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = borderDark, contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                }
            }
        )
    }
}

@Composable
private fun SectionCard(title: String, cardDark: Color, borderDark: Color, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = cardDark, border = BorderStroke(1.dp, borderDark), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            content()
        }
    }
}

@Composable
private fun GeofenceDistanceStepper(radiusMeters: Int, lang: String, onRadiusChange: (Int) -> Unit) {
    fun t4(de: String, en: String, tr: String, ru: String): String = translateText(lang, de, en, tr, ru)
    var showManualDialog by remember { mutableStateOf(false) }
    var draftText by remember(radiusMeters) { mutableStateOf(radiusMeters.toString()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF111827), border = BorderStroke(1.dp, Color(0xFF1E293B)), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { draftText = radiusMeters.toString(); errorText = null; showManualDialog = true }.padding(vertical = 2.dp)) {
                Text(t4("Geofence-Radius (tippen für Eingabe)", "Geofence radius (tap to enter)", "Geofence yarıçapı (girmek için dokunun)", "Радиус геозоны (нажмите для ввода)"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFE2E8F0))
                Text("$radiusMeters m", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = CircleShape, color = Color(0xFF1E293B), modifier = Modifier.size(34.dp).clickable { onRadiusChange((radiusMeters - 100).coerceAtLeast(100)) }) { Box(contentAlignment = Alignment.Center) { Text("-", color = Color.White, fontWeight = FontWeight.Bold) } }
                Surface(shape = CircleShape, color = Color(0xFF0EA5E9).copy(alpha = 0.22f), border = BorderStroke(1.dp, Color(0xFF38BDF8)), modifier = Modifier.size(34.dp).clickable { onRadiusChange((radiusMeters + 100).coerceAtMost(5000)) }) { Box(contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontWeight = FontWeight.Bold) } }
            }
        }
    }
    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false }, containerColor = Color(0xFF0F172A), titleContentColor = Color.White, textContentColor = Color(0xFFCBD5E1),
            title = { Text(t4("Radius manuell eingeben", "Enter radius manually", "Yarıçapı manuel girin", "Введите радиус вручную"), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = draftText, onValueChange = { draftText = it.filter { ch -> ch.isDigit() }; errorText = null }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text(t4("Meter (100–5000)", "Meters (100–5000)", "Metre (100–5000)", "Метры (100–5000)")) })
                    if (errorText != null) Text(errorText!!, color = Color(0xFFF87171), fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = draftText.toIntOrNull()
                    if (p == null || p !in 100..5000) errorText = t4("Bitte 100 bis 5000 m eingeben.", "Please enter 100 to 5000 m.", "Lütfen 100 ile 5000 m girin.", "Введите от 100 до 5000 м.")
                    else { onRadiusChange(p); showManualDialog = false }
                }) { Text(t4("Übernehmen", "Apply", "Uygula", "Применить"), color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showManualDialog = false }) { Text(t4("Abbrechen", "Cancel", "İptal", "Отмена"), color = Color(0xFF94A3B8)) } }
        )
    }
}

@Composable
fun GoogleHomeRuleEditor(initialRule: Rule?, existingRules: List<Rule> = emptyList(), onSave: (Rule) -> Unit, onDelete: (() -> Unit)? = null, onCancel: () -> Unit = {}) {
    val lang = LocalAppLang.current
    val base = initialRule ?: Rule(id = java.util.UUID.randomUUID().toString(), name = translateText(lang, "Neue Routine", "New routine", "Yeni rutin", "Новый сценарий"), enabled = true, trigger = TriggerType.GEOFENCE_ENTER, hour = 8, minute = 0, days = emptySet(), actions = emptyList())
    val dayLabels = mapOf(DayOfWeek.MONDAY to "Mo", DayOfWeek.TUESDAY to "Di", DayOfWeek.WEDNESDAY to "Mi", DayOfWeek.THURSDAY to "Do", DayOfWeek.FRIDAY to "Fr", DayOfWeek.SATURDAY to "Sa", DayOfWeek.SUNDAY to "So")
    val labelToDay = dayLabels.entries.associate { (k, v) -> v to k }
    val initialConditions = buildSet {
        if (base.conditionSunrise) add("SUNRISE")
        if (base.conditionSunset) add("SUNSET")
        if (base.conditionAtHome) add("AT_HOME")
        if (base.conditionTempCold) add("TEMP_COLD")
    }
    val initialDays = base.days.mapNotNull { dayLabels[it] }.toSet()
    val initialEnd = if (base.endHour != null && base.endMinute != null) "%02d:%02d".format(base.endHour, base.endMinute) else null
    GoogleHomeRuleEditor(
        initialActive = base.enabled, initialTrigger = base.trigger, initialConditions = initialConditions, initialDays = initialDays,
        initialEndTime = initialEnd, initialGeofenceRadius = base.geofenceRadiusMeters, initialActions = base.actions, initialDeviceActions = base.deviceActions, onDismiss = onCancel,
        onSave = { active, trigger, savedConditions, savedDays, endTime, geofenceRadius, actions, deviceActions ->
            val dup = existingRules.any { it.id != base.id && it.name.equals(base.name, ignoreCase = true) }
            val upper = savedConditions.map { it.uppercase() }.toSet()
            val endParts = endTime?.split(":")
            onSave(base.copy(name = if (dup) "${base.name} (Kopie)" else base.name, enabled = active, trigger = trigger, days = savedDays.mapNotNull { labelToDay[it] }.toSet(), actions = actions, deviceActions = deviceActions, conditionSunrise = upper.contains("SUNRISE"), conditionSunset = upper.contains("SUNSET"), conditionAtHome = upper.contains("AT_HOME"), conditionTempCold = upper.contains("TEMP_COLD"), endHour = endParts?.getOrNull(0)?.toIntOrNull(), endMinute = endParts?.getOrNull(1)?.toIntOrNull(), geofenceRadiusMeters = geofenceRadius))
        }
    )
    val _unusedDelete = onDelete
}

private fun slotLabel(slot: ActionSlot, lang: String): String = when (slot) {
    ActionSlot.HEIDENFELD_ON -> translateText(lang, "Heizstrahler an", "Heater on", "Isıtıcı açık", "Обогреватель вкл")
ActionSlot.HEIDENFELD_OFF -> translateText(lang, "Heizstrahler aus", "Heater off", "Isıtıcı kapalı", "Обогреватель выкл")
else -> slot.titleDe
}
private fun dayShortLabel(deKey: String, lang: String): String = when (deKey) {
"Mo" -> translateText(lang, "Mo", "Mon", "Pzt", "Пн"); "Di" -> translateText(lang, "Di", "Tue", "Sal", "Вт")
"Mi" -> translateText(lang, "Mi", "Wed", "Çar", "Ср"); "Do" -> translateText(lang, "Do", "Thu", "Per", "Чт")
"Fr" -> translateText(lang, "Fr", "Fri", "Cum", "Пт"); "Sa" -> translateText(lang, "Sa", "Sat", "Cmt", "Сб")
"So" -> translateText(lang, "So", "Sun", "Paz", "Вс"); else -> deKey
}
private fun triggerLabel(trigger: TriggerType, lang: String): String = when (trigger) {
TriggerType.TIME -> translateText(lang, "Uhrzeit", "Time", "Saat", "Время")
TriggerType.SUNRISE -> translateText(lang, "Sonnenaufgang", "Sunrise", "Gün doğumu", "Восход")
TriggerType.SUNSET -> translateText(lang, "Sonnenuntergang", "Sunset", "Gün batımı", "Закат")
TriggerType.GEOFENCE_ENTER -> translateText(lang, "Ankunft", "Arrive", "Varış", "Прибытие")
TriggerType.GEOFENCE_EXIT -> translateText(lang, "Verlassen", "Leave", "Ayrılış", "Отъезд")
}
private fun conditionLabel(key: String, lang: String, fallbackDe: String): String = when (key.uppercase()) {
"SUNRISE" -> translateText(lang, "Sonnenaufgang", "Sunrise", "Gün doğumu", "Восход")
"SUNSET" -> translateText(lang, "Sonnenuntergang", "Sunset", "Gün batımı", "Закат")
"AT_HOME" -> translateText(lang, "Nur Zuhause", "Only at home", "Sadece evde", "Только дома")
"TEMP_COLD" -> translateText(lang, "Kalt (< 15 °C)", "Cold (< 15 °C)", "Soğuk (< 15 °C)", "Холодно (< 15 °C)")
else -> fallbackDe
}
private fun isConditionActive(conditions: Set<String>, key: String): Boolean = conditions.any { it.equals(key, ignoreCase = true) }
private fun toggleCondition(conditions: Set<String>, key: String): Set<String> = if (isConditionActive(conditions, key)) conditions.filterNot { it.equals(key, ignoreCase = true) }.toSet() else conditions + key
