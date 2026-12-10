package de.pr.camp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.util.UUID

/** Regelliste mit Editor: Zeit, Wochentage, Zuhause ankommen/verlassen und Aktionen. */
@Composable
fun RulesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val en = LocalAppLang.current == "en"
    var rules by remember { mutableStateOf(RuleStore.load(context)) }
    var editing by remember { mutableStateOf<Rule?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    fun persist(list: List<Rule>) {
        rules = list
        RuleStore.save(context, list)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("Regeln", "Rules"),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            TextButton(onClick = onBack) {
                Text(tr("Zurück", "Back"))
            }
        }

        Button(
            onClick = {
                editing = null
                showEditor = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(tr("+ Neue Regel", "+ New rule"))
        }

        if (rules.isEmpty()) {
            Text(
                text = tr(
                    "Noch keine Regeln. Beispiel: „Heidenfeld um 18:00 an“ oder „Heidenfeld an, wenn ich ankomme“.",
                    "No rules yet. Example: 'Heater on at 18:00' or 'Heater on when I arrive'."
                ),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(rules, key = { it.id }) { rule ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            editing = rule
                            showEditor = true
                        },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rule.name,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = summary(rule, en),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { on ->
                                persist(rules.map { if (it.id == rule.id) it.copy(enabled = on) else it })
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        RuleEditorDialog(
            initial = editing,
            onDismiss = { showEditor = false },
            onSave = { rule ->
                val exists = rules.any { it.id == rule.id }
                persist(if (exists) rules.map { if (it.id == rule.id) rule else it } else rules + rule)
                showEditor = false
            },
            onDelete = { id ->
                persist(rules.filter { it.id != id })
                showEditor = false
            }
        )
    }
}

private fun triggerLabel(trigger: TriggerType, en: Boolean): String = when (trigger) {
    TriggerType.TIME -> if (en) "Time" else "Zeit"
    TriggerType.GEOFENCE_ENTER -> if (en) "Arrive home" else "Zuhause ankommen"
    TriggerType.GEOFENCE_EXIT -> if (en) "Leave home" else "Zuhause verlassen"
}

private fun dayLabel(day: DayOfWeek, en: Boolean): String = when (day) {
    DayOfWeek.MONDAY -> if (en) "Mon" else "Mo"
    DayOfWeek.TUESDAY -> if (en) "Tue" else "Di"
    DayOfWeek.WEDNESDAY -> if (en) "Wed" else "Mi"
    DayOfWeek.THURSDAY -> if (en) "Thu" else "Do"
    DayOfWeek.FRIDAY -> if (en) "Fri" else "Fr"
    DayOfWeek.SATURDAY -> if (en) "Sat" else "Sa"
    DayOfWeek.SUNDAY -> if (en) "Sun" else "So"
}

private fun summary(rule: Rule, en: Boolean): String {
    val wann = if (rule.trigger == TriggerType.TIME) {
        String.format("%s %02d:%02d", triggerLabel(rule.trigger, en), rule.hour, rule.minute)
    } else {
        triggerLabel(rule.trigger, en)
    }
    val tage = if (rule.days.size == 7) {
        if (en) "every day" else "jeden Tag"
    } else {
        rule.days.sortedBy { it.value }.joinToString(" ") { dayLabel(it, en) }
    }
    val aktionen = rule.actions.joinToString(", ") { it.titleDe }.ifBlank { if (en) "no action" else "keine Aktion" }
    return "$wann • $tage • $aktionen"
}

@Composable
private fun RuleEditorDialog(
    initial: Rule?,
    onDismiss: () -> Unit,
    onSave: (Rule) -> Unit,
    onDelete: (String) -> Unit
) {
    val en = LocalAppLang.current == "en"
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var trigger by remember { mutableStateOf(initial?.trigger ?: TriggerType.TIME) }
    var hour by remember { mutableStateOf(initial?.hour ?: 18) }
    var minute by remember { mutableStateOf(initial?.minute ?: 0) }
    var days by remember { mutableStateOf(initial?.days ?: DayOfWeek.values().toSet()) }
    var actions by remember { mutableStateOf(initial?.actions?.toSet() ?: emptySet<ActionSlot>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (initial == null) tr("Neue Regel", "New rule") else tr("Regel bearbeiten", "Edit rule"),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr("Name", "Name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(tr("Auslöser", "Trigger"), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TriggerType.values().forEach { t ->
                        ChipOption(selected = trigger == t, label = triggerLabel(t, en)) { trigger = t }
                    }
                }

                if (trigger == TriggerType.TIME) {
                    Text(tr("Uhrzeit", "Time"), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StepButton("-") { hour = (hour + 23) % 24 }
                        Text(String.format("%02d", hour), fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface)
                        StepButton("+") { hour = (hour + 1) % 24 }
                        Text(":", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface)
                        StepButton("-") { minute = (minute + 55) % 60 }
                        Text(String.format("%02d", minute), fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface)
                        StepButton("+") { minute = (minute + 5) % 60 }
                    }
                }

                Text(tr("Wochentage", "Days"), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DayOfWeek.values().forEach { d ->
                        ChipOption(selected = d in days, label = dayLabel(d, en)) {
                            days = if (d in days) days - d else days + d
                        }
                    }
                }

                Text(tr("Aktionen", "Actions"), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionSlot.values().forEach { slot ->
                        ChipOption(selected = slot in actions, label = slot.titleDe) {
                            actions = if (slot in actions) actions - slot else actions + slot
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        Rule(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            name = name.trim().ifBlank { if (en) "New rule" else "Neue Regel" },
                            enabled = initial?.enabled ?: true,
                            trigger = trigger,
                            hour = hour,
                            minute = minute,
                            days = if (days.isEmpty()) DayOfWeek.values().toSet() else days,
                            actions = ActionSlot.values().filter { it in actions }
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(tr("Speichern", "Save"))
            }
        },
        dismissButton = {
            Row {
                if (initial != null) {
                    TextButton(onClick = { onDelete(initial.id) }) {
                        Text(tr("Löschen", "Delete"), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(tr("Abbrechen", "Cancel"))
                }
            }
        }
    )
}

@Composable
private fun ChipOption(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.background
        )
    )
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.width(44.dp)
    ) {
        Text(label)
    }
}
