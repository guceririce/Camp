$ErrorActionPreference = "Stop"
$dir = Join-Path (Get-Location) "app\src\main\java\de\pr\camp"
if (-not (Test-Path $dir)) { Write-Host "Bitte im Projektordner starten (der Ordner mit 'app' drin)."; exit 1 }
$script:fails = 0
$utf8 = New-Object System.Text.UTF8Encoding($false)

function Patch-File([string]$file, [string]$old, [string]$new) {
    $path = Join-Path $dir $file
    if (-not (Test-Path $path)) { Write-Host "FEHLT: $file"; $script:fails++; return }
    $raw = [IO.File]::ReadAllText($path)
    $crlf = $raw.Contains("`r`n")
    $t = $raw.Replace("`r`n", "`n")
    $o = $old.Replace("`r`n", "`n")
    $n = $new.Replace("`r`n", "`n")
    $idx = $t.IndexOf($o, [StringComparison]::Ordinal)
    if ($idx -lt 0) { Write-Host "NICHT GEFUNDEN: $file"; $script:fails++; return }
    if ($t.IndexOf($o, $idx + 1, [StringComparison]::Ordinal) -ge 0) { Write-Host "MEHRFACH: $file"; $script:fails++; return }
    $t = $t.Substring(0, $idx) + $n + $t.Substring($idx + $o.Length)
    if ($crlf) { $t = $t.Replace("`n", "`r`n") }
    [IO.File]::WriteAllText($path, $t, $utf8)
    Write-Host "OK: $file"
}

# 1) Bedingungen und Radius speichern
Patch-File "AutomationModels.kt" @'
                .put("sunOffsetMinutes", r.sunOffsetMinutes)
'@ @'
                .put("sunOffsetMinutes", r.sunOffsetMinutes)
                .put("conditionSunrise", r.conditionSunrise)
                .put("conditionSunset", r.conditionSunset)
                .put("geofenceRadiusMeters", r.geofenceRadiusMeters)
'@

# 2) Bedingungen und Radius laden
Patch-File "AutomationModels.kt" @'
                        sunOffsetMinutes = o.optInt("sunOffsetMinutes", 0),
'@ @'
                        sunOffsetMinutes = o.optInt("sunOffsetMinutes", 0),
                        conditionSunrise = o.optBoolean("conditionSunrise", false),
                        conditionSunset = o.optBoolean("conditionSunset", false),
                        geofenceRadiusMeters = o.optInt("geofenceRadiusMeters", 100),
'@

# 3) Schlüssel der Anzeige korrigieren
Patch-File "CustomPills.kt" 'getString("rules", "")' 'getString("list", "")'

# 4) Zeitroutine nur als erledigt merken, wenn alles geklappt hat
Patch-File "AutomationEngine.kt" @'
            if (isDue(rule, now, last, lat, lon)) {
                prefs.edit { putString("last_${rule.id}", now.toLocalDate().toString()) }
                fire(context, rule)
            }
'@ @'
            if (isDue(rule, now, last, lat, lon)) {
                val ok = fire(context, rule)
                if (ok) {
                    prefs.edit { putString("last_${rule.id}", now.toLocalDate().toString()) }
                }
            }
'@
Patch-File "AutomationEngine.kt" @'
    suspend fun fire(context: Context, rule: Rule) {
        if (rule.actions.isEmpty() && rule.deviceActions.isEmpty()) return
'@ @'
    suspend fun fire(context: Context, rule: Rule): Boolean {
        if (rule.actions.isEmpty() && rule.deviceActions.isEmpty()) return true
'@
Patch-File "AutomationEngine.kt" @'
        val ok = results.all { it.second.isSuccess }
        AppLog.add(context, "Regel: ${rule.name}", text, ok)
        AppNotifier.show(context, rule.name, text)
    }
'@ @'
        val ok = results.all { it.second.isSuccess }
        AppLog.add(context, "Regel: ${rule.name}", text, ok)
        AppNotifier.show(context, rule.name, text)
        return ok
    }
'@

# 5) Wochentage nicht mehr auf alle Tage zurücksetzen
Patch-File "GoogleHomeRuleEditor.kt" '                            days = days.ifEmpty { DayOfWeek.entries.toSet() },' '                            days = days,'

# 6) Editor-Wrapper: Tage, Bedingungen, Endzeit, Radius übernehmen
$ghPath = Join-Path $dir "GoogleHomeRuleEditor.kt"
$ghRaw = [IO.File]::ReadAllText($ghPath)
$ghCrlf = $ghRaw.Contains("`r`n")
$gh = $ghRaw.Replace("`r`n", "`n")
$startMarker = "    GoogleHomeRuleEditor(`n        initialActive = base.enabled,"
$endMarker = "    // Falls onDelete gesetzt ist"
$a = $gh.IndexOf($startMarker, [StringComparison]::Ordinal)
$b = $gh.IndexOf($endMarker, [StringComparison]::Ordinal)
if ($a -lt 0 -or $b -lt 0 -or $b -le $a) {
    Write-Host "NICHT GEFUNDEN: Editor-Wrapper"; $script:fails++
} else {
    $wrapper = @'
    val dayLabels = mapOf(
        DayOfWeek.MONDAY to "Mo",
        DayOfWeek.TUESDAY to "Di",
        DayOfWeek.WEDNESDAY to "Mi",
        DayOfWeek.THURSDAY to "Do",
        DayOfWeek.FRIDAY to "Fr",
        DayOfWeek.SATURDAY to "Sa",
        DayOfWeek.SUNDAY to "So"
    )
    val labelToDay = dayLabels.entries.associate { (k, v) -> v to k }

    val initialConditions = buildSet {
        if (base.conditionSunrise) add("SUNRISE")
        if (base.conditionSunset) add("SUNSET")
    }
    val initialDays = base.days.mapNotNull { dayLabels[it] }.toSet()
    val initialEnd = if (base.endHour != null && base.endMinute != null) {
        "%02d:%02d".format(base.endHour, base.endMinute)
    } else null

    GoogleHomeRuleEditor(
        initialActive = base.enabled,
        initialTrigger = base.trigger,
        initialConditions = initialConditions,
        initialDays = initialDays,
        initialEndTime = initialEnd,
        initialGeofenceRadius = base.geofenceRadiusMeters,
        initialActions = base.actions,
        initialDeviceActions = base.deviceActions,
        onDismiss = onCancel,
        onSave = { active, trigger, savedConditions, savedDays, endTime, geofenceRadius, actions, deviceActions ->
            val duplicateName = existingRules.any { it.id != base.id && it.name.equals(base.name, ignoreCase = true) }
            val nextName = if (duplicateName) "${base.name} (Kopie)" else base.name
            val upper = savedConditions.map { it.uppercase() }.toSet()
            val endParts = endTime?.split(":")
            onSave(
                base.copy(
                    name = nextName,
                    enabled = active,
                    trigger = trigger,
                    days = savedDays.mapNotNull { labelToDay[it] }.toSet(),
                    actions = actions,
                    deviceActions = deviceActions,
                    conditionSunrise = upper.contains("SUNRISE"),
                    conditionSunset = upper.contains("SUNSET"),
                    endHour = endParts?.getOrNull(0)?.toIntOrNull(),
                    endMinute = endParts?.getOrNull(1)?.toIntOrNull(),
                    geofenceRadiusMeters = geofenceRadius
                )
            )
        }
    )
'@
    $wrapper = $wrapper.Replace("`r`n", "`n")
    $gh = $gh.Substring(0, $a) + $wrapper + "`n" + $gh.Substring($b)
    if (-not $gh.Contains("import java.time.DayOfWeek")) {
        $gh = ([regex]::new("(?m)^import ")).Replace($gh, "import java.time.DayOfWeek`nimport ", 1)
    }
    if ($ghCrlf) { $gh = $gh.Replace("`n", "`r`n") }
    [IO.File]::WriteAllText($ghPath, $gh, $utf8)
    Write-Host "OK: GoogleHomeRuleEditor.kt (Wrapper)"
}

# 7) Neuer Button-Typ: Smart-Life-Gerät mit Geräte-ID
Patch-File "CockpitConfig.kt" '    SMARTLIFE_CLOUD_SCENE("Smart Life Szene (Cloud)"),' @'
    SMARTLIFE_CLOUD_SCENE("Smart Life Szene (Cloud)"),
    SMARTLIFE_DEVICE("Smart-Life-Gerät (Schalter)"),
'@
Patch-File "ActionRunner.kt" '                        ActionTargetType.SMARTLIFE_CLOUD_SCENE -> {' @'
                        ActionTargetType.SMARTLIFE_DEVICE -> TuyaCloudClient.switchDevice(
                            region = config.tuyaRegion,
                            clientId = config.tuyaClientId,
                            secret = config.tuyaClientSecret,
                            deviceId = binding.target,
                            code = binding.commandOrMethod.ifBlank { "switch_1" },
                            on = slot.defaultCommand == "turnOn"
                        )
                        ActionTargetType.SMARTLIFE_CLOUD_SCENE -> {
'@
Patch-File "MainActivity.kt" '        ActionTargetType.SMARTLIFE_CLOUD_SCENE -> {' @'
        ActionTargetType.SMARTLIFE_DEVICE -> TuyaCloudClient.switchDevice(
            region = activeConfig.tuyaRegion,
            clientId = activeConfig.tuyaClientId,
            secret = activeConfig.tuyaClientSecret,
            deviceId = binding.target,
            code = binding.commandOrMethod.ifBlank { "switch_1" },
            on = slot.defaultCommand == "turnOn"
        )
        ActionTargetType.SMARTLIFE_CLOUD_SCENE -> {
'@
Patch-File "CockpitSettingsDialog.kt" @'
                            ActionTargetType.SMARTLIFE_CLOUD_SCENE,
                            ActionTargetType.LAUNCH_APP
'@ @'
                            ActionTargetType.SMARTLIFE_CLOUD_SCENE,
                            ActionTargetType.SMARTLIFE_DEVICE,
                            ActionTargetType.LAUNCH_APP
'@
Patch-File "CockpitSettingsDialog.kt" '                                            ActionTargetType.SMARTLIFE_CLOUD_SCENE -> {' @'
                                            ActionTargetType.SMARTLIFE_DEVICE -> {
                                                OutlinedTextField(
                                                    value = binding.target,
                                                    onValueChange = { id ->
                                                        actionsMap = actionsMap + (slot to binding.copy(target = id))
                                                    },
                                                    label = { Text("Smart-Life Geräte-ID") },
                                                    singleLine = true,
                                                    colors = textFieldColors,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                OutlinedTextField(
                                                    value = binding.commandOrMethod,
                                                    onValueChange = { code ->
                                                        actionsMap = actionsMap + (slot to binding.copy(commandOrMethod = code))
                                                    },
                                                    label = { Text("Schalter-Code (leer = switch_1)") },
                                                    singleLine = true,
                                                    colors = textFieldColors,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            ActionTargetType.SMARTLIFE_CLOUD_SCENE -> {
'@

Write-Host ""
if ($script:fails -eq 0) { Write-Host "Fertig. Alle Änderungen wurden angewendet. Jetzt in Android Studio: Build -> Clean Project, dann Rebuild." }
else { Write-Host "$($script:fails) Stelle(n) nicht angewendet. Bitte die Zeilen mit NICHT GEFUNDEN oder MEHRFACH hier schicken." }