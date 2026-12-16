package de.pr.camp

import androidx.activity.compose.rememberLauncherForActivityResult
import java.text.SimpleDateFormat
import java.util.Date

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.google.android.gms.location.LocationServices
import java.util.Locale

@Composable
fun SettingsScreen(
    themeMode: String,
    lang: String,
    onThemeMode: (String) -> Unit,
    onLang: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val tiles = LocalTileTokens.current
    val en = lang == "en"
    var homeText by remember { mutableStateOf(homeDescription(context)) }
    var status by remember { mutableStateOf<String?>(null) }

    val backgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        status = if (granted) {
            if (en) "Background location allowed." else "Hintergrund-Standort erlaubt."
        } else {
            if (en) "Set 'Allow all the time' in the app settings for automatic arrival/departure."
            else "Für automatisch Ankommen/Verlassen bitte in den App-Einstellungen 'Immer zulassen' wählen."
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val erlaubt = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (!erlaubt) {
            status = if (en) "Location permission denied." else "Standort-Erlaubnis verweigert."
        } else {
            saveCurrentLocation(context, en) { msg ->
                status = msg
                homeText = homeDescription(context)
            }
            if (Build.VERSION.SDK_INT >= 29) {
                backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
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
                text = tr("Einstellungen", "Settings"),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        SettingsCard(tr("Sprache", "Language")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(selected = lang == "de", label = "Deutsch") { onLang("de") }
                ChoiceChip(selected = lang == "en", label = "English") { onLang("en") }
            }
        }

        SettingsCard(tr("Design", "Theme")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(selected = themeMode == "system", label = tr("System", "System")) { onThemeMode("system") }
                ChoiceChip(selected = themeMode == "light", label = tr("Hell", "Light")) { onThemeMode("light") }
                ChoiceChip(selected = themeMode == "dark", label = tr("Dunkel", "Dark")) { onThemeMode("dark") }
            }
        }

        SettingsCard(tr("Zuhause (Geofence)", "Home (geofence)")) {
            Text(
                text = if (homeText.isNotBlank()) {
                    tr("Gespeichert: ", "Saved: ") + homeText
                } else {
                    tr("Noch kein Zuhause gespeichert.", "No home saved yet.")
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = tr(
                    "Stelle dich auf den Platz und tippe auf den Knopf. Der Radius ist 100 m.",
                    "Stand on the pitch and tap the button. Radius is 100 m."
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    locationLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(tr("Aktuellen Standort als Zuhause speichern", "Save current location as home"))
            }
            status?.let {
                Text(text = it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
        }

        SettingsCard(tr("Benachrichtigungen", "Notifications")) {
            Text(
                text = tr(
                    "Damit Meldungen oben als Banner erscheinen, muss der Kanal „Cockpit Aktionen“ auf Pop-up stehen.",
                    "To show banners at the top, the channel 'Cockpit Aktionen' must allow pop-ups."
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedAction(tr("Benachrichtigungs-Einstellungen öffnen", "Open notification settings")) {
                openNotificationSettings(context)
            }
        }

        SettingsCard(tr("Akku", "Battery")) {
            Text(
                text = tr(
                    "Stelle die App unter Akku auf „Nicht optimiert“, damit die Automatik im Hintergrund läuft.",
                    "Set the app to 'Not optimized' in battery settings so automations run in the background."
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedAction(tr("App-Einstellungen öffnen", "Open app settings")) {
                openAppSettings(context)
            }
        }

        val exportLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri != null) {
                CampBackupManager.writeToUri(context, uri).onSuccess { cnt ->
                    android.widget.Toast.makeText(context, (if (en) "Backup saved ($cnt sections)" else "Backup gespeichert ($cnt Bereiche)"), android.widget.Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    android.widget.Toast.makeText(context, "Fehler: ${err.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
        val importLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                CampBackupManager.restoreFromUri(context, uri).onSuccess { cnt ->
                    android.widget.Toast.makeText(context, (if (en) "Backup restored ($cnt sections) – restart app" else "Backup wiederhergestellt ($cnt Bereiche) – App neu starten"), android.widget.Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    android.widget.Toast.makeText(context, "Fehler: ${err.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }

        SettingsCard(tr("Backup & Soll-Zustand", "Backup & Factory Preset")) {
            Text(
                text = tr(
                    "Speichert deine aktuellen Einstellungen unsichtbar direkt in der App als festen Soll-Zustand.",
                    "Saves your current setup invisibly inside the app as your personal restore preset."
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedAction(tr("Soll-Zustand intern sichern", "Save internal preset")) {
                CampBackupManager.saveInternal(context).onSuccess { cnt ->
                    android.widget.Toast.makeText(context, if (en) "Internal preset saved ($cnt sections)" else "Soll-Zustand intern gesichert ($cnt Bereiche)", android.widget.Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    android.widget.Toast.makeText(context, "Fehler: ${err.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
            OutlinedAction(tr("Auf Soll-Zustand zurücksetzen", "Restore internal preset")) {
                CampBackupManager.restoreInternal(context).onSuccess { cnt ->
                    android.widget.Toast.makeText(context, if (en) "Preset restored ($cnt sections) – restart app" else "Soll-Zustand wiederhergestellt ($cnt Bereiche) – App neu starten", android.widget.Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    android.widget.Toast.makeText(context, "${err.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
            OutlinedAction(tr("Backup-Datei speichern", "Save backup file")) {
                val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.GERMANY).format(Date())
                exportLauncher.launch("Camp_Backup_$stamp.json")
            }
            OutlinedAction(tr("Backup-Datei laden", "Load backup file")) {
                importLauncher.launch(arrayOf("application/json", "*/*"))
            }
            OutlinedAction(tr("Widget auf Startbildschirm legen", "Pin widget to home screen")) {
                if (Build.VERSION.SDK_INT >= 26) {
                    val mgr = context.getSystemService(android.appwidget.AppWidgetManager::class.java)
                    val provider = android.content.ComponentName(context, CampStatusWidget::class.java)
                    if (mgr != null && mgr.isRequestPinAppWidgetSupported) {
                        mgr.requestPinAppWidget(provider, null, null)
                    } else {
                        android.widget.Toast.makeText(context, if (en) "Add 'Camp' in launcher widgets" else "Bitte 'Camp' in der Widget-Liste auswählen", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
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
private fun ChoiceChip(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        )
    )
}
@Composable
private fun OutlinedAction(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(label)
    }
}
private fun homeDescription(context: Context): String {
    val home = HomeFence.load(context) ?: return ""
    return String.format(Locale.US, "%.5f, %.5f", home.first, home.second) +
            " • ${home.third.toInt()} m"
}
@SuppressLint("MissingPermission")
private fun saveCurrentLocation(context: Context, en: Boolean, onDone: (String) -> Unit) {
    LocationServices.getFusedLocationProviderClient(context).lastLocation
        .addOnSuccessListener { loc ->
            if (loc == null) {
                onDone(
                    if (en) "No location yet. Open Google Maps once and try again."
                    else "Noch kein Standort. Öffne einmal Google Maps und versuche es erneut."
                )
            } else {
                HomeFence.save(context, loc.latitude, loc.longitude, 200f)
                val ok = HomeFence.register(context)
                onDone(
                    if (en) {
                        if (ok) "Home saved." else "Saved, but the geofence could not start."
                    } else {
                        if (ok) "Zuhause gespeichert." else "Gespeichert, aber der Geofence konnte nicht starten."
                    }
                )
            }
        }
        .addOnFailureListener {
            onDone(if (en) "Location could not be read." else "Standort konnte nicht gelesen werden.")
        }
}
private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= 26) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData("package:${context.packageName}".toUri())
    }
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData("package:${context.packageName}".toUri())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}