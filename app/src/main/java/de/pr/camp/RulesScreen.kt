package de.pr.camp

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.UUID

private enum class RuleFilter { ALL, TIME, SUN, GEOFENCE }

@Composable
fun RulesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tiles = LocalTileTokens.current
    val en = LocalAppLang.current == "en"
    fun l(de: String, eng: String): String = if (en) eng else de

    var rules by remember { mutableStateOf(RuleStore.load(context)) }
    val savedDevices = remember { MyDeviceStore.load(context) }
    var filter by remember { mutableStateOf(RuleFilter.ALL) }
    var editing by remember { mutableStateOf<Rule?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    fun persist(list: List<Rule>) {
        rules = list
        RuleStore.save(context, list)
    }

    if (showEditor) {
        GoogleHomeRuleEditor(
            initialRule = editing,
            onSave = { rule ->
                val exists = rules.any { it.id == rule.id }
                persist(if (exists) rules.map { if (it.id == rule.id) rule else it } else rules + rule)
                showEditor = false
            },
            onDelete = editing?.let { ed -> { persist(rules.filter { it.id != ed.id }); showEditor = false } },
            onCancel = { showEditor = false }
        )
        return
    }
    BackHandler(onBack = onBack)

    val home = remember { HomeFence.load(context) }
    val now = remember { ZonedDateTime.now(ZoneId.systemDefault()) }
    val sunriseMin = remember(home) {
        SunCalc.minuteOfDay(now, home?.first ?: 52.42, home?.second ?: 13.82, sunrise = true)
    }
    val sunsetMin = remember(home) {
        SunCalc.minuteOfDay(now, home?.first ?: 52.42, home?.second ?: 13.82, sunrise = false)
    }

    val filtered = rules.filter { rule ->
        when (filter) {
            RuleFilter.ALL -> true
            RuleFilter.TIME -> rule.trigger == TriggerType.TIME
            RuleFilter.SUN -> rule.trigger == TriggerType.SUNRISE || rule.trigger == TriggerType.SUNSET
            RuleFilter.GEOFENCE -> rule.trigger == TriggerType.GEOFENCE_ENTER || rule.trigger == TriggerType.GEOFENCE_EXIT
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = tiles.cardOff,
                    border = BorderStroke(1.dp, tiles.borderOff),
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr("Zurück", "Back"),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = tr("Automationen", "Automations"),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = l(
                            "${rules.count { it.enabled }} aktiv • ${savedDevices.size} Plugs",
                            "${rules.count { it.enabled }} active • ${savedDevices.size} plugs"
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = SmartThingsVivid.Blue,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable {
                        editing = null
                        showEditor = true
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = tr("Neue Regel", "New rule"),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChipOption(filter == RuleFilter.ALL, l("Alle", "All")) { filter = RuleFilter.ALL }
            ChipOption(filter == RuleFilter.TIME, l("Zeit", "Time")) { filter = RuleFilter.TIME }
            ChipOption(filter == RuleFilter.SUN, l("Sonne", "Sun")) { filter = RuleFilter.SUN }
            ChipOption(filter == RuleFilter.GEOFENCE, "Geofence") { filter = RuleFilter.GEOFENCE }
        }

        GeminiRuleCard(
            onRuleCreated = { newRule ->
                val updated = rules + newRule
                rules = updated
                RuleStore.save(context, updated)
            }
        )

        feedback?.let { msg ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = tiles.cardOn,
                border = BorderStroke(1.dp, tiles.borderOn),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = SmartThingsVivid.BlueBright,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = tiles.cardOff,
                    border = BorderStroke(1.dp, tiles.borderOff),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = l("Aufgang ", "Sunrise ") + formatMinute(sunriseMin),
                            style = MaterialTheme.typography.labelMedium,
                            color = SmartThingsVivid.Cyan
                        )
                        Text(
                            text = l("Untergang ", "Sunset ") + formatMinute(sunsetMin),
                            style = MaterialTheme.typography.labelMedium,
                            color = tiles.warmAccent
                        )
                    }
                }
            }
            item {
                HeidenfeldScenesCard()
            }
            if (filtered.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = tiles.cardOff,
                        border = BorderStroke(1.dp, tiles.borderOff)
                    ) {
                        Text(
                            text = l(
                                "Noch keine Regeln. Tippe oben rechts auf +.",
                                "No rules yet. Tap + at the top right."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { rule ->
                    RuleCard(
                        rule = rule,
                        en = en,
                        onEdit = {
                            editing = rule
                            showEditor = true
                        },
                        onRunNow = {
                            scope.launch {
                                feedback = l("Starte: ", "Running: ") + rule.name
                                AutomationEngine.fire(context, rule)
                                feedback = l("Ausgeführt: ", "Executed: ") + rule.name
                            }
                        },
                        onToggle = { on ->
                            persist(rules.map { if (it.id == rule.id) it.copy(enabled = on) else it })
                        }
                    )
                }
            }
        }
    }
}
@Composable
private fun RuleEditorPage(
    initial: Rule?,
    devices: List<MyDevice>,
    onBack: () -> Unit,
    onSave: (Rule) -> Unit,
    onDelete: (String) -> Unit
) {
    val context = LocalContext.current
    val tiles = LocalTileTokens.current
    val en = LocalAppLang.current == "en"
    fun l(de: String, eng: String): String = if (en) eng else de
    val weekdays = setOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY
    )
    val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    val sunOffsets = listOf(-30, -15, 0, 15, 30)
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var trigger by remember { mutableStateOf(initial?.trigger ?: TriggerType.TIME) }
    var hour by remember { mutableIntStateOf(initial?.hour ?: 18) }
    var minute by remember { mutableIntStateOf(initial?.minute ?: 0) }
    var sunOffset by remember { mutableIntStateOf(initial?.sunOffsetMinutes ?: 0) }
    var hasEnd by remember { mutableStateOf(initial?.endHour != null && initial.endMinute != null) }
    var endHour by remember { mutableIntStateOf(initial?.endHour ?: 22) }
    var endMinute by remember { mutableIntStateOf(initial?.endMinute ?: 0) }
    var startDate by remember { mutableStateOf(initial?.startDate ?: "") }
    var endDate by remember { mutableStateOf(initial?.endDate ?: "") }
    var days by remember { mutableStateOf(initial?.days ?: DayOfWeek.entries.toSet()) }
    var actions by remember { mutableStateOf(initial?.actions?.toSet() ?: emptySet()) }
    var deviceStates by remember {
        mutableStateOf<Map<String, Boolean>>(
            initial?.deviceActions?.associate { it.deviceId to it.turnOn } ?: emptyMap()
        )
    }
    fun openDatePicker(current: String, onPicked: (String) -> Unit) {
        val base = runCatching { LocalDate.parse(current) }.getOrElse { LocalDate.now() }
        DatePickerDialog(
            context,
            { _, y, m, d ->
                onPicked(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d))
            },
            base.year,
            base.monthValue - 1,
            base.dayOfMonth
        ).show()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = tiles.cardOff,
                    border = BorderStroke(1.dp, tiles.borderOff),
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr("Zurück", "Back"),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = if (initial == null) tr(
                        "Neue Regel",
                        "New rule"
                    ) else tr("Regel bearbeiten", "Edit rule"),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            if (initial != null) {
                TextButton(onClick = { onDelete(initial.id) }) {
                    Text(tr("Löschen", "Delete"), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EditorSection(l("1. Name", "1. Name")) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr("Regelname", "Rule name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            EditorSection(l("2. Startbedingung", "2. Start condition")) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TriggerType.entries.forEach { t ->
                        ChipOption(selected = trigger == t, label = triggerLabel(t, en)) {
                            trigger = t
                        }
                    }
                }
                if (trigger == TriggerType.TIME) {
                    TimePickerRow(
                        label = l("Startzeit", "Start time"),
                        hour = hour,
                        minute = minute,
                        onHour = { hour = it },
                        onMinute = { minute = it }
                    )
                }
                if (trigger == TriggerType.SUNRISE || trigger == TriggerType.SUNSET) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        sunOffsets.forEach { off ->
                            val lbl = when {
                                off > 0 -> "+$off min"
                                off < 0 -> "$off min"
                                else -> "0 min"
                            }
                            ChipOption(selected = sunOffset == off, label = lbl) { sunOffset = off }
                        }
                    }
                }
            }
            EditorSection(l("3. Ende, Tage & Datum", "3. End, days & dates")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = l("Endzeit für Geräte", "End time for devices"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = hasEnd,
                        onCheckedChange = { hasEnd = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = SmartThingsVivid.Blue
                        )
                    )
                }
                if (hasEnd) {
                    TimePickerRow(
                        label = l("Endzeit", "End time"),
                        hour = endHour,
                        minute = endMinute,
                        onHour = { endHour = it },
                        onMinute = { endMinute = it }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { openDatePicker(startDate) { startDate = it } },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(startDate.ifBlank { l("Startdatum", "Start date") }, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { openDatePicker(endDate) { endDate = it } },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(endDate.ifBlank { l("Enddatum", "End date") }, fontSize = 12.sp)
                    }
                }
                if (startDate.isNotBlank() || endDate.isNotBlank()) {
                    TextButton(onClick = {
                        startDate = ""
                        endDate = ""
                    }) {
                        Text(l("Datumsfilter löschen", "Clear date filter"), fontSize = 12.sp)
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ChipOption(days.size == 7, l("Täglich", "Every day")) {
                        days = DayOfWeek.entries.toSet()
                    }
                    ChipOption(days == weekdays, l("Mo–Fr", "Mon–Fri")) { days = weekdays }
                    ChipOption(days == weekend, l("Sa–So", "Sat–Sun")) { days = weekend }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DayOfWeek.entries.forEach { d ->
                        ChipOption(selected = d in days, label = dayLabel(d, en)) {
                            days = if (d in days) days - d else days + d
                        }
                    }
                }
            }
            EditorSection(l("4. Dann ausführen", "4. Then run")) {
                val visibleSlots = ActionSlot.entries.filter {
                    it == ActionSlot.HEIDENFELD_ON || it == ActionSlot.HEIDENFELD_OFF || it in actions
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    visibleSlots.forEach { slot ->
                        ChipOption(selected = slot in actions, label = slot.titleDe) {
                            actions = if (slot in actions) actions - slot else actions + slot
                        }
                    }
                }
                devices.forEach { dev ->
                    val chosen = deviceStates[dev.id]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dev.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ChipOption(chosen == true, l("An", "On")) {
                                deviceStates =
                                    if (chosen == true) deviceStates - dev.id else deviceStates + (dev.id to true)
                            }
                            ChipOption(chosen == false, l("Aus", "Off")) {
                                deviceStates =
                                    if (chosen == false) deviceStates - dev.id else deviceStates + (dev.id to false)
                            }
                        }
                    }
                }
            }
        }
        Button(
            onClick = {
                val chosenDevices = devices.mapNotNull { dev ->
                    val turnOn = deviceStates[dev.id] ?: return@mapNotNull null
                    DeviceRuleAction(dev.id, dev.name, dev.switchCode, turnOn)
                }
                onSave(
                    Rule(
                        id = initial?.id ?: UUID.randomUUID().toString(),
                        name = name.trim().ifBlank { l("Neue Regel", "New rule") },
                        enabled = initial?.enabled ?: true,
                        trigger = trigger,
                        hour = hour,
                        minute = minute,
                        days = days.ifEmpty { DayOfWeek.entries.toSet() },
                        actions = ActionSlot.entries.filter { it in actions },
                        sunOffsetMinutes = sunOffset,
                        deviceActions = chosenDevices,
                        endHour = if (hasEnd) endHour else null,
                        endMinute = if (hasEnd) endMinute else null,
                        startDate = startDate.trim(),
                        endDate = endDate.trim()
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(tr("Speichern", "Save"))
        }
    }
}
@Composable
private fun EditorSection(title: String, content: @Composable () -> Unit) {
    val tiles = LocalTileTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = tiles.cardOff,
        border = BorderStroke(1.dp, tiles.borderOff)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}
@Composable
private fun TimePickerRow(
    label: String,
    hour: Int,
    minute: Int,
    onHour: (Int) -> Unit,
    onMinute: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StepButton("-") { onHour((hour + 23) % 24) }
            Text(
                text = String.format(Locale.GERMANY, "%02d:%02d", hour, minute),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 16.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            StepButton("+") { onHour((hour + 1) % 24) }
            StepButton("+1") { onMinute((minute + 1) % 60) }
            StepButton("+5") { onMinute((minute + 5) % 60) }
        }
    }
}
@Composable
private fun HeidenfeldScenesCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tiles = LocalTileTokens.current
    val en = LocalAppLang.current == "en"
    fun l(de: String, eng: String): String = if (en) eng else de

    var config by remember { mutableStateOf(CockpitConfigStore.load(context)) }
    var expanded by remember { mutableStateOf(false) }
    var scenes by remember { mutableStateOf<List<TuyaScene>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = tiles.cardOff,
        border = BorderStroke(1.dp, tiles.borderOff),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Heidenfeld IR/RF",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = l("Smart-Life-Szenen für EIN / AUS", "Smart Life scenes for ON / OFF"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (expanded) "▲" else "▼",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }

            if (expanded) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            status = null
                            TuyaCloudClient.fetchSmartLifeScenes(
                                region = config.tuyaRegion,
                                clientId = config.tuyaClientId,
                                secret = config.tuyaClientSecret,
                                uidOrDeviceOrHomeId = config.tuyaUserOrDeviceId.ifBlank { config.tuyaHomeId }
                            ).onSuccess { res ->
                                scenes = res.scenes
                                val updated = config.copy(tuyaHomeId = res.homeId)
                                config = updated
                                CockpitConfigStore.save(context, updated)
                                status = l("${res.scenes.size} Szenen geladen", "${res.scenes.size} scenes loaded")
                            }.onFailure { err ->
                                status = err.message
                            }
                        }
                    },
                    enabled = config.isTuyaConfigured,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(l("Szenen laden", "Load scenes"), fontSize = 12.sp)
                }

                listOf(ActionSlot.HEIDENFELD_ON, ActionSlot.HEIDENFELD_OFF).forEach { slot ->
                    val current = config.actions[slot] ?: ActionBinding()
                    Text(
                        text = "${slot.titleDe}: ${current.label.ifBlank { l("nicht belegt", "unset") }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (scenes.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            scenes.forEach { scene ->
                                ChipOption(
                                    selected = current.target == scene.sceneId,
                                    label = scene.name
                                ) {
                                    val binding = ActionBinding(
                                        type = ActionTargetType.SMARTLIFE_CLOUD_SCENE,
                                        target = scene.sceneId,
                                        commandOrMethod = if (scene.isV2Rule) "v2" else "v1",
                                        label = scene.name
                                    )
                                    val updated = config.copy(
                                        tuyaHomeId = scene.homeId,
                                        actions = config.actions + (slot to binding)
                                    )
                                    config = updated
                                    CockpitConfigStore.save(context, updated)
                                }
                            }
                        }
                    }
                }

                status?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium,
                        color = SmartThingsVivid.BlueBright
                    )
                }
            }
        }
    }
}


@Composable
private fun RuleCard(
    rule: Rule,
    en: Boolean,
    onEdit: () -> Unit,
    onRunNow: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    val tiles = LocalTileTokens.current
    val accent = when (rule.trigger) {
        TriggerType.TIME -> SmartThingsVivid.BlueBright
        TriggerType.SUNRISE, TriggerType.SUNSET -> tiles.warmAccent
        TriggerType.GEOFENCE_ENTER, TriggerType.GEOFENCE_EXIT -> SmartThingsVivid.Emerald
    }
    val icon = when (rule.trigger) {
        TriggerType.TIME -> Icons.Rounded.Schedule
        TriggerType.SUNRISE, TriggerType.SUNSET -> Icons.Rounded.WbTwilight
        TriggerType.GEOFENCE_ENTER, TriggerType.GEOFENCE_EXIT -> Icons.Rounded.LocationOn
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(22.dp),
        color = if (rule.enabled) tiles.cardOn else tiles.cardOff,
        border = BorderStroke(1.dp, if (rule.enabled) tiles.borderOn else tiles.borderOff)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (rule.enabled) 0.2f else 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (rule.enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = rule.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = ruleSummary(rule, en),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tiles.powerBgOff)
                    .clickable(onClick = onRunNow),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = SmartThingsVivid.Blue
                )
            )
        }
    }
}

@Composable
private fun ChipOption(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        )
    )
}

@Composable
private fun StepButton(text: String, onClick: () -> Unit) {
    val tiles = LocalTileTokens.current
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(tiles.powerBgOff)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp
        )
    }
}

private fun formatMinute(min: Int?): String =
    min?.let { String.format(Locale.GERMANY, "%02d:%02d", it / 60, it % 60) } ?: "--:--"

private fun triggerLabel(t: TriggerType, en: Boolean): String = when (t) {
    TriggerType.TIME -> if (en) "Time" else "Uhrzeit"
    TriggerType.SUNRISE -> if (en) "Sunrise" else "Sonnenaufgang"
    TriggerType.SUNSET -> if (en) "Sunset" else "Sonnenuntergang"
    TriggerType.GEOFENCE_ENTER -> if (en) "Arrive" else "Ankunft"
    TriggerType.GEOFENCE_EXIT -> if (en) "Leave" else "Verlassen"
}

private fun dayLabel(d: DayOfWeek, en: Boolean): String = when (d) {
    DayOfWeek.MONDAY -> if (en) "Mon" else "Mo"
    DayOfWeek.TUESDAY -> if (en) "Tue" else "Di"
    DayOfWeek.WEDNESDAY -> if (en) "Wed" else "Mi"
    DayOfWeek.THURSDAY -> if (en) "Thu" else "Do"
    DayOfWeek.FRIDAY -> if (en) "Fri" else "Fr"
    DayOfWeek.SATURDAY -> if (en) "Sat" else "Sa"
    DayOfWeek.SUNDAY -> if (en) "Sun" else "So"
}

private fun ruleSummary(rule: Rule, en: Boolean): String {
    val whenPart = when (rule.trigger) {
        TriggerType.TIME -> String.format(Locale.GERMANY, "%02d:%02d", rule.hour, rule.minute)
        TriggerType.SUNRISE -> (if (en) "Sunrise" else "Aufgang") + formatOffset(rule.sunOffsetMinutes)
        TriggerType.SUNSET -> (if (en) "Sunset" else "Untergang") + formatOffset(rule.sunOffsetMinutes)
        TriggerType.GEOFENCE_ENTER -> if (en) "Arrive home" else "Ankunft Zuhause"
        TriggerType.GEOFENCE_EXIT -> if (en) "Leave home" else "Verlassen Zuhause"
    }
    val endPart = if (rule.endHour != null && rule.endMinute != null) {
        String.format(Locale.GERMANY, " – %02d:%02d", rule.endHour, rule.endMinute)
    } else ""
    val targets = buildList {
        addAll(rule.actions.map { it.titleDe })
        addAll(rule.deviceActions.map { "${it.deviceName} ${if (it.turnOn) "an" else "aus"}" })
    }.joinToString(", ")
    return "$whenPart$endPart • ${targets.ifBlank { "-" }}"
}

private fun formatOffset(off: Int): String = when {
    off > 0 -> " +$off min"
    off < 0 -> " $off min"
    else -> ""
}