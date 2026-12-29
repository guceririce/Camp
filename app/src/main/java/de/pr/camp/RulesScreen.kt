package de.pr.camp

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

private enum class RuleFilter { ALL, TIME, SUN, GEOFENCE }

@Composable
fun RulesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tiles = LocalTileTokens.current
    val lang = LocalAppLang.current
    fun t4(de: String, en: String, tr: String, ru: String): String = translateText(lang, de, en, tr, ru)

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
    val sunriseMin = remember(home) { SunCalc.minuteOfDay(now, home?.first ?: 52.42, home?.second ?: 13.82, sunrise = true) }
    val sunsetMin = remember(home) { SunCalc.minuteOfDay(now, home?.first ?: 52.42, home?.second ?: 13.82, sunrise = false) }

    val filtered = rules.filter { rule ->
        when (filter) {
            RuleFilter.ALL -> true
            RuleFilter.TIME -> rule.trigger == TriggerType.TIME
            RuleFilter.SUN -> rule.trigger == TriggerType.SUNRISE || rule.trigger == TriggerType.SUNSET
            RuleFilter.GEOFENCE -> rule.trigger == TriggerType.GEOFENCE_ENTER || rule.trigger == TriggerType.GEOFENCE_EXIT
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = CircleShape, color = tiles.cardOff, border = BorderStroke(1.dp, tiles.borderOff), modifier = Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onBack)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t4("Zurück", "Back", "Geri", "Назад"), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp)) }
                }
                Column {
                    Text(t4("Automationen", "Automations", "Otomasyonlar", "Автоматизация"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                    Text("${rules.count { it.enabled }} ${t4("aktiv", "active", "aktif", "акт.")} • ${savedDevices.size} ${t4("Plugs", "plugs", "priz", "розеток")}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(shape = CircleShape, color = SmartThingsVivid.Blue, modifier = Modifier.size(42.dp).clip(CircleShape).clickable { editing = null; showEditor = true }) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, contentDescription = t4("Neue Regel", "New rule", "Yeni kural", "Новое правило"), tint = Color.White, modifier = Modifier.size(22.dp)) }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipOption(filter == RuleFilter.ALL, t4("Alle", "All", "Tümü", "Все")) { filter = RuleFilter.ALL }
            ChipOption(filter == RuleFilter.TIME, t4("Zeit", "Time", "Saat", "Время")) { filter = RuleFilter.TIME }
            ChipOption(filter == RuleFilter.SUN, t4("Sonne", "Sun", "Güneş", "Солнце")) { filter = RuleFilter.SUN }
            ChipOption(filter == RuleFilter.GEOFENCE, "Geofence") { filter = RuleFilter.GEOFENCE }
        }

        GeminiRuleCard(onRuleCreated = { newRule -> val updated = rules + newRule; rules = updated; RuleStore.save(context, updated) })

        feedback?.let { msg ->
            Surface(shape = RoundedCornerShape(14.dp), color = tiles.cardOn, border = BorderStroke(1.dp, tiles.borderOn), modifier = Modifier.fillMaxWidth()) {
                Text(msg, style = MaterialTheme.typography.labelMedium, color = SmartThingsVivid.BlueBright, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            item {
                Surface(shape = RoundedCornerShape(20.dp), color = tiles.cardOff, border = BorderStroke(1.dp, tiles.borderOff), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(t4("Aufgang ", "Sunrise ", "Gün doğumu ", "Восход ") + formatMinute(sunriseMin), style = MaterialTheme.typography.labelMedium, color = SmartThingsVivid.Cyan)
                        Text(t4("Untergang ", "Sunset ", "Gün batımı ", "Закат ") + formatMinute(sunsetMin), style = MaterialTheme.typography.labelMedium, color = tiles.warmAccent)
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = tiles.cardOff, border = BorderStroke(1.dp, tiles.borderOff)) {
                        Text(t4("Noch keine Regeln. Tippe oben rechts auf +.", "No rules yet. Tap + at the top right.", "Henüz kural yok. Sa�� üstteki + düğmesine dokunun.", "Правил пока нет. Нажмите + вверху справа."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                    }
                }
            } else {
                items(filtered, key = { it.id }) { rule ->
                    RuleCard(
                        rule = rule,
                        lang = lang,
                        onEdit = { editing = rule; showEditor = true },
                        onRunNow = {
                            scope.launch {
                                feedback = t4("Starte: ", "Running: ", "Başlatılıyor: ", "Запуск: ") + rule.name
                                AutomationEngine.fire(context, rule)
                                feedback = t4("Ausgeführt: ", "Executed: ", "Çalıştırıldı: ", "Выполнено: ") + rule.name
                            }
                        },
                        onToggle = { on -> persist(rules.map { if (it.id == rule.id) it.copy(enabled = on) else it }) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleCard(rule: Rule, lang: String, onEdit: () -> Unit, onRunNow: () -> Unit, onToggle: (Boolean) -> Unit) {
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
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(onClick = onEdit),
        shape = RoundedCornerShape(22.dp),
        color = if (rule.enabled) tiles.cardOn else tiles.cardOff,
        border = BorderStroke(1.dp, if (rule.enabled) tiles.borderOn else tiles.borderOff)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = if (rule.enabled) 0.2f else 0.1f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = if (rule.enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(rule.name, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ruleSummary(rule, lang), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(tiles.powerBgOff).clickable(onClick = onRunNow), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Switch(checked = rule.enabled, onCheckedChange = onToggle, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = SmartThingsVivid.Blue))
        }
    }
}

@Composable
private fun ChipOption(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, fontSize = 12.sp) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary))
}

private fun formatMinute(min: Int?): String = min?.let { String.format(Locale.GERMANY, "%02d:%02d", it / 60, it % 60) } ?: "--:--"

private fun ruleSummary(rule: Rule, lang: String): String {
    val whenPart = when (rule.trigger) {
        TriggerType.TIME -> String.format(Locale.GERMANY, "%02d:%02d", rule.hour, rule.minute)
        TriggerType.SUNRISE -> translateText(lang, "Aufgang", "Sunrise", "Gün doğumu", "Восход") + formatOffset(rule.sunOffsetMinutes)
        TriggerType.SUNSET -> translateText(lang, "Untergang", "Sunset", "Gün batımı", "Закат") + formatOffset(rule.sunOffsetMinutes)
        TriggerType.GEOFENCE_ENTER -> translateText(lang, "Ankunft Zuhause", "Arrive home", "Eve varış", "Прибытие домой")
        TriggerType.GEOFENCE_EXIT -> translateText(lang, "Verlassen Zuhause", "Leave home", "Evden ayrılış", "Отъезд из дома")
    }
    val endPart = if (rule.endHour != null && rule.endMinute != null) {
        String.format(Locale.GERMANY, " – %02d:%02d", rule.endHour, rule.endMinute)
    } else ""
    val onStr = translateText(lang, "an", "on", "açık", "ркл")
    val offStr = translateText(lang, "aus", "off", "kapalı", "тыкл")
    val targets = buildList {
        addAll(rule.actions.map { when (it) { ActionSlot.HEIDENFELD_ON -> translateText(lang, "Heizstrahler an", "Heater on", "Isıtıcı açık", "ўбогреватель вкл"); ActionSlot.HEIDENFELD_OFF -> translateText(lang, "Heizstrahler aus", "Heater off", "Isıtıcı kapalı", "ўбогреватель выкл"); else -> it.titleDe } })
        addAll(rule.deviceActions.map { "${it.deviceName} ${if (it.turnOn) onStr else offStr}" })
    }.joinToString(", ")
    return "$whenPart$endPart • ${targets.ifBlank { "-" }}"
}

private fun formatOffset(off: Int): String = when {
    off > 0 -> " +$off min"
    off < 0 -> " $off min"
    else -> ""
}
