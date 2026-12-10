package de.pr.camp

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.seconds

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThermostatScheduler.schedule(this)
        AutomationEngine.scheduleTimeChecks(this)
        AppNotifier.createChannel(this)
        AppNotifier.requestPermissionIfNeeded(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        setContent {
            AppRoot()
        }
    }
}

enum class Screen { COCKPIT, RULES, SETTINGS }
enum class SmartThingsTab { HOME, DEVICES, ROUTINES, MENU }

enum class ControlActionType {
    HEIDENFELD_ON,
    HEIDENFELD_OFF,
    INNER_LIGHT,
    OUTER_LIGHT
}

data class SmartAppItem(
    val name: String,
    val roleDe: String,
    val packageNames: List<String>,
    val accent: Color
)

@Composable
fun AppRoot() {
    val context = LocalContext.current
    var themeMode by remember { mutableStateOf(AppSettings.themeMode(context)) }
    var lang by remember { mutableStateOf(AppSettings.language(context)) }
    var screen by remember { mutableStateOf(Screen.COCKPIT) }

    val isDark = when (themeMode.lowercase()) {
        "dark", "dunkel" -> true
        "light", "hell" -> false
        else -> isSystemInDarkTheme()
    }

    val cycleThemeMode = {
        val nextMode = if (isDark) "light" else "dark"
        themeMode = nextMode
        AppSettings.setThemeMode(context, nextMode)
    }

    CampTheme(themeMode = themeMode, lang = lang) {
        when (screen) {
            Screen.COCKPIT -> CockpitScreen(
                isDark = isDark,
                onCycleThemeMode = cycleThemeMode,
                onOpenRules = { screen = Screen.RULES },
                onOpenSettings = { screen = Screen.SETTINGS }
            )
            Screen.RULES -> RulesScreen(onBack = { screen = Screen.COCKPIT })
            Screen.SETTINGS -> SettingsScreen(
                themeMode = themeMode,
                lang = lang,
                onThemeMode = { mode ->
                    themeMode = mode
                    AppSettings.setThemeMode(context, mode)
                },
                onLang = { code ->
                    lang = code
                    AppSettings.setLanguage(context, code)
                },
                onBack = { screen = Screen.COCKPIT }
            )
        }
    }
}

@Composable
fun CockpitScreen(
    isDark: Boolean,
    onCycleThemeMode: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val en = LocalAppLang.current == "en"

    fun l(de: String, eng: String): String = if (en) eng else de

    var activeTab by remember { mutableStateOf(SmartThingsTab.HOME) }
    var config by remember { mutableStateOf(CockpitConfigStore.load(context)) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }

    var tempReading by remember {
        mutableStateOf(CockpitConfigStore.loadCachedTemperature(context, config.tempDeviceName))
    }
    var isRefreshingTemp by remember { mutableStateOf(false) }
    var tempError by remember { mutableStateOf<String?>(null) }

    var innerLightOn by remember { mutableStateOf(false) }
    var outerLightOn by remember { mutableStateOf(false) }
    var heidenfeldOn by remember { mutableStateOf(false) }
    var lastActionFeedback by remember { mutableStateOf<String?>(null) }

    val apps = remember {
        listOf(
            SmartAppItem("SmartLife", "Heidenfeld IR/RF", listOf("com.tuya.smartlife"), SmartThingsVivid.Blue),
            SmartAppItem("Google Home", "Hub & Szenen", listOf("com.google.android.apps.chromecast.app"), SmartThingsVivid.Emerald),
            SmartAppItem("SmartThings", "Smarthome", listOf("com.samsung.android.oneconnect"), SmartThingsVivid.Cyan),
            SmartAppItem("SwitchBot", "Schalter & Bot", listOf("com.theswitchbot.switchbot"), SmartThingsVivid.Coral),
            SmartAppItem("WiseMirror", "Spiegel-App", listOf("com.smartteam.smartmirror", "com.sagetech.mirroringapp"), SmartThingsVivid.Violet),
            SmartAppItem("EseeCloud", "Kamera Außen", listOf("com.juanvision.eseecloud30"), SmartThingsVivid.BlueBright),
            SmartAppItem("cam720", "Kamera Innen/Hof", listOf("com.jooan.qiaoanzhilian.fmr.gp"), SmartThingsVivid.Violet),
            SmartAppItem("MTCam HD", "Rückfahrkamera", listOf("com.rt.mtcamhd"), SmartThingsVivid.Cyan),
            SmartAppItem("LotusLamp X", "LED Streifen", listOf("com.szelk.ledlamp"), SmartThingsVivid.Amber),
            SmartAppItem("Tether", "Wohnwagen WLAN", listOf("com.tplink.tether"), SmartThingsVivid.Emerald)
        )
    }

    val camAndMirror = remember(apps) {
        apps.filter { it.name in listOf("EseeCloud", "cam720", "MTCam HD", "WiseMirror") }
    }

    fun applyAction(action: ControlActionType) {
        val slot: ActionSlot = when (action) {
            ControlActionType.HEIDENFELD_ON -> {
                heidenfeldOn = true
                ActionSlot.HEIDENFELD_ON
            }
            ControlActionType.HEIDENFELD_OFF -> {
                heidenfeldOn = false
                ActionSlot.HEIDENFELD_OFF
            }
            ControlActionType.INNER_LIGHT -> {
                innerLightOn = !innerLightOn
                if (innerLightOn) ActionSlot.INNER_LIGHT_ON else ActionSlot.INNER_LIGHT_OFF
            }
            ControlActionType.OUTER_LIGHT -> {
                outerLightOn = !outerLightOn
                if (outerLightOn) ActionSlot.OUTER_LIGHT_ON else ActionSlot.OUTER_LIGHT_OFF
            }
        }

        val binding = config.actions[slot] ?: ActionBinding()
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            if (!binding.isConfigured) {
                lastActionFeedback = "${slot.titleDe}: " + l("keine Aktion hinterlegt", "no action set")
                val res = snackbarHostState.showSnackbar(
                    message = "${slot.titleDe}: " + l("Noch keine Aktion belegt", "No action assigned yet"),
                    actionLabel = l("Einrichten", "Set up"),
                    duration = SnackbarDuration.Short
                )
                if (res == SnackbarResult.ActionPerformed) {
                    showSettingsDialog = true
                }
            } else {
                lastActionFeedback = "${slot.titleDe}: " + l("wird ausgeführt...", "running...")
                val result = executeBinding(context, slot, binding, config)
                result.onSuccess { msg ->
                    lastActionFeedback = "${slot.titleDe}: $msg"
                    AppLog.add(context, "Manuell", "${slot.titleDe}: $msg", ok = true)
                    AppNotifier.show(context, "Cockpit", "${slot.titleDe}: $msg")
                }.onFailure { err ->
                    val errMsg = err.message ?: "Fehler"
                    lastActionFeedback = "${slot.titleDe}: $errMsg"
                    AppLog.add(context, "Manuell", "${slot.titleDe}: $errMsg", ok = false)
                    AppNotifier.show(context, "Cockpit", "${slot.titleDe}: $errMsg")
                    snackbarHostState.showSnackbar(
                        message = "${slot.titleDe}: $errMsg",
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    suspend fun refreshTemperature() {
        if (!config.isTemperatureConfigured) {
            tempError = null
            return
        }
        isRefreshingTemp = true
        tempError = null
        val result = SwitchBotClient.fetchDeviceTemperature(
            token = config.switchBotToken,
            secret = config.switchBotSecret,
            deviceId = config.tempDeviceId,
            deviceName = config.tempDeviceName
        )
        isRefreshingTemp = false
        result.onSuccess { reading ->
            tempReading = reading
            CockpitConfigStore.saveCachedTemperature(context, reading)
        }.onFailure { err ->
            tempError = err.message ?: l("SwitchBot Abruf fehlgeschlagen", "SwitchBot request failed")
        }
    }

    fun updateThermostat(transform: (ThermostatConfig) -> ThermostatConfig) {
        val updatedConfig = config.copy(thermostat = transform(config.thermostat))
        config = updatedConfig
        CockpitConfigStore.save(context, updatedConfig)
    }

    LaunchedEffect(config.switchBotToken, config.switchBotSecret, config.tempDeviceId) {
        if (config.isTemperatureConfigured) {
            while (true) {
                refreshTemperature()
                delay(60.seconds)
            }
        }
    }

    // Dunkelmodus bleibt wie gehabt; Hellmodus nutzt einen transparenten Hintergrund
    val screenModifier = if (isDark) {
        val darkBrush = if (activeTab == SmartThingsTab.DEVICES || activeTab == SmartThingsTab.ROUTINES) {
            Brush.verticalGradient(
                colors = listOf(Color(0xFF1F383D), Color(0xFF15242A), Color(0xFF0B1015))
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(Color(0xFF0C1219), Color(0xFF070A0E), Color(0xFF090D12))
            )
        }
        Modifier.background(darkBrush)
    } else {
        Modifier.background(Color.Transparent)
    }

    val cardBg = if (isDark) SmartThingsVivid.DarkCard else SmartThingsVivid.LightCard
    val activeCardBg = if (isDark) SmartThingsVivid.DarkCardActive else SmartThingsVivid.LightCardActive
    val textMain = MaterialTheme.colorScheme.onSurface
    val textSub = MaterialTheme.colorScheme.onSurfaceVariant

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            VividBottomNavBar(
                activeTab = activeTab,
                isDark = isDark,
                en = en,
                onSelect = { activeTab = it }
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .then(screenModifier)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
        ) {
            item {
                VividTopBar(
                    title = l("Wohnwagen", "Caravan"),
                    isDark = isDark,
                    onAddClick = { showSettingsDialog = true },
                    onSettingsClick = onOpenSettings
                )
            }

            when (activeTab) {
                SmartThingsTab.HOME -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = cardBg,
                                border = BorderStroke(1.dp, SmartThingsVivid.Amber.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable {
                                    if (config.isTemperatureConfigured) {
                                        scope.launch { refreshTemperature() }
                                    } else {
                                        showSettingsDialog = true
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(SmartThingsVivid.Amber.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Thermostat,
                                            contentDescription = null,
                                            tint = SmartThingsVivid.Amber,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = tempReading?.let {
                                            String.format(Locale.GERMANY, "%.1f°C", it.temperatureCelsius)
                                        } ?: "--,-°C",
                                        color = textMain,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    tempReading?.humidity?.let { hum ->
                                        Text(
                                            text = "$hum%",
                                            color = SmartThingsVivid.Cyan,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VividStatusPill(
                                    label = if (heidenfeldOn) l("Heizung AN", "Heater ON") else l("Heizung AUS", "Heater OFF"),
                                    accent = if (heidenfeldOn) SmartThingsVivid.Coral else SmartThingsVivid.BlueBright,
                                    containerColor = cardBg
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = cardBg,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clickable {
                                            if (config.isTemperatureConfigured) {
                                                scope.launch { refreshTemperature() }
                                            } else {
                                                showSettingsDialog = true
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isRefreshingTemp) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = SmartThingsVivid.BlueBright
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                tint = SmartThingsVivid.BlueBright,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Site3DView(
                                    solids = campSolids(),
                                    hotspots = campHotspots(heidenfeldOn, innerLightOn, outerLightOn),
                                    onHotspotTap = { id ->
                                        when (id) {
                                            "heidenfeld" -> applyAction(
                                                if (heidenfeldOn) ControlActionType.HEIDENFELD_OFF else ControlActionType.HEIDENFELD_ON
                                            )
                                            "inner_light" -> applyAction(ControlActionType.INNER_LIGHT)
                                            "outer_light" -> applyAction(ControlActionType.OUTER_LIGHT)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VividMetricCard(
                                modifier = Modifier.weight(1f),
                                title = l("Maße & Gewicht", "Size & weight"),
                                badge = "7,12 m",
                                lines = listOf(
                                    l("2,32 m B × 2,57 m H", "2.32 m W × 2.57 m H"),
                                    l("Zul. Gesamt: 1.500 kg", "Max. weight: 1,500 kg")
                                ),
                                icon = Icons.Rounded.Straighten,
                                accent = SmartThingsVivid.BlueBright,
                                containerColor = cardBg,
                                titleColor = textMain,
                                subColor = textSub
                            )
                            VividMetricCard(
                                modifier = Modifier.weight(1f),
                                title = l("Elektrik & Strom", "Electrics & power"),
                                badge = "100 Ah",
                                lines = listOf(
                                    "LiFePO4 • 200 W Solar",
                                    l("1000 W WR • 230 V / 16 A", "1000 W Inv • 230 V / 16 A")
                                ),
                                icon = Icons.Rounded.Bolt,
                                accent = SmartThingsVivid.Amber,
                                containerColor = cardBg,
                                titleColor = textMain,
                                subColor = textSub
                            )
                        }
                    }

                    item {
                        Text(
                            text = l("Kameras & WiseMirror", "Cameras & WiseMirror"),
                            color = textMain,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(camAndMirror) { itemApp ->
                                VividAppCard(app = itemApp, cardBg = cardBg, subColor = textSub) {
                                    openFirstInstalledApp(context, itemApp.packageNames, itemApp.name)
                                }
                            }
                        }
                    }
                }

                SmartThingsTab.DEVICES -> {
                    item {
                        Text(
                            text = l("Wohnraum & Klima", "Living area & climate"),
                            color = textMain,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VividDeviceCard(
                                modifier = Modifier.weight(1f),
                                title = "Hub 2 Sensor",
                                status = tempReading?.let {
                                    val h = it.humidity?.let { hum -> " • $hum%" } ?: ""
                                    String.format(Locale.GERMANY, "%.1f °C%s", it.temperatureCelsius, h)
                                } ?: (tempError ?: l("Einrichten", "Set up")),
                                isActive = tempReading != null,
                                icon = Icons.Rounded.Thermostat,
                                accent = SmartThingsVivid.Cyan,
                                cardBg = cardBg,
                                activeCardBg = activeCardBg,
                                titleColor = textMain,
                                subColor = textSub,
                                onClick = {
                                    if (config.isTemperatureConfigured) {
                                        scope.launch { refreshTemperature() }
                                    } else {
                                        showSettingsDialog = true
                                    }
                                }
                            )
                            VividDeviceCard(
                                modifier = Modifier.weight(1f),
                                title = "Heidenfeld HF110",
                                status = if (heidenfeldOn) l("Eingeschaltet", "On") else l("Ausgeschaltet", "Off"),
                                isActive = heidenfeldOn,
                                icon = Icons.Rounded.WbSunny,
                                accent = SmartThingsVivid.Coral,
                                cardBg = cardBg,
                                activeCardBg = activeCardBg,
                                titleColor = textMain,
                                subColor = textSub,
                                onClick = {
                                    applyAction(
                                        if (heidenfeldOn) ControlActionType.HEIDENFELD_OFF else ControlActionType.HEIDENFELD_ON
                                    )
                                }
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VividDeviceCard(
                                modifier = Modifier.weight(1f),
                                title = l("Innenlicht", "Inner light"),
                                status = if (innerLightOn) l("Eingeschaltet", "On") else l("Ausgeschaltet", "Off"),
                                isActive = innerLightOn,
                                icon = Icons.Rounded.Lightbulb,
                                accent = SmartThingsVivid.Amber,
                                cardBg = cardBg,
                                activeCardBg = activeCardBg,
                                titleColor = textMain,
                                subColor = textSub,
                                onClick = { applyAction(ControlActionType.INNER_LIGHT) }
                            )
                            VividDeviceCard(
                                modifier = Modifier.weight(1f),
                                title = l("Außenlicht", "Outer light"),
                                status = if (outerLightOn) l("Eingeschaltet", "On") else l("Ausgeschaltet", "Off"),
                                isActive = outerLightOn,
                                icon = Icons.Rounded.NightlightRound,
                                accent = SmartThingsVivid.Violet,
                                cardBg = cardBg,
                                activeCardBg = activeCardBg,
                                titleColor = textMain,
                                subColor = textSub,
                                onClick = { applyAction(ControlActionType.OUTER_LIGHT) }
                            )
                        }
                    }

                    lastActionFeedback?.let { msg ->
                        item {
                            VividStatusPill(
                                label = msg,
                                accent = SmartThingsVivid.BlueBright,
                                containerColor = cardBg
                            )
                        }
                    }

                    item {
                        SmartDevicesCard(
                            config = config,
                            card = cardBg,
                            txt = textMain,
                            sub = textSub,
                            accent = SmartThingsVivid.BlueBright
                        )
                    }
                }

                SmartThingsTab.ROUTINES -> {
                    item {
                        Text(
                            text = l("Manuelle Routinen", "Manually run routines"),
                            color = textMain,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VividDeviceCard(
                                modifier = Modifier.weight(1f),
                                title = "Heidenfeld on",
                                status = l("Jetzt starten", "Run now"),
                                isActive = true,
                                icon = Icons.Rounded.WbSunny,
                                accent = SmartThingsVivid.Amber,
                                cardBg = cardBg,
                                activeCardBg = activeCardBg,
                                titleColor = textMain,
                                subColor = textSub,
                                onClick = { applyAction(ControlActionType.HEIDENFELD_ON) }
                            )
                            VividDeviceCard(
                                modifier = Modifier.weight(1f),
                                title = "Heidenfeld off",
                                status = l("Jetzt starten", "Run now"),
                                isActive = true,
                                icon = Icons.Rounded.NightlightRound,
                                accent = SmartThingsVivid.Violet,
                                cardBg = cardBg,
                                activeCardBg = activeCardBg,
                                titleColor = textMain,
                                subColor = textSub,
                                onClick = { applyAction(ControlActionType.HEIDENFELD_OFF) }
                            )
                        }
                    }

                    item {
                        Text(
                            text = l("Automatische Routinen", "Automatic routines"),
                            color = textMain,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }

                    item {
                        val thermo = config.thermostat
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = cardBg,
                            border = BorderStroke(
                                1.dp,
                                if (thermo.enabled) SmartThingsVivid.Emerald.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = l("Temperatur-Automatik", "Temperature automation"),
                                            color = textMain,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            text = l("EIN < ", "ON < ") + formatTemp(thermo.minTempCelsius) +
                                                    l(" • AUS > ", " • OFF > ") + formatTemp(thermo.maxTempCelsius),
                                            color = if (thermo.enabled) SmartThingsVivid.Emerald else textSub,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Switch(
                                        checked = thermo.enabled,
                                        onCheckedChange = { enabled ->
                                            updateThermostat { it.copy(enabled = enabled) }
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = SmartThingsVivid.Blue
                                        )
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ThresholdStepperCard(
                                        modifier = Modifier.weight(1f),
                                        label = l("EIN unter", "ON below"),
                                        valueText = formatTemp(thermo.minTempCelsius),
                                        accent = SmartThingsVivid.BlueBright,
                                        inner = activeCardBg,
                                        sub = textSub,
                                        onMinus = {
                                            updateThermostat {
                                                it.copy(minTempCelsius = (it.minTempCelsius - 0.5).coerceAtLeast(0.0))
                                            }
                                        },
                                        onPlus = {
                                            updateThermostat {
                                                it.copy(minTempCelsius = (it.minTempCelsius + 0.5).coerceAtMost(it.maxTempCelsius - 0.5))
                                            }
                                        }
                                    )
                                    ThresholdStepperCard(
                                        modifier = Modifier.weight(1f),
                                        label = l("AUS ab", "OFF from"),
                                        valueText = formatTemp(thermo.maxTempCelsius),
                                        accent = SmartThingsVivid.Amber,
                                        inner = activeCardBg,
                                        sub = textSub,
                                        onMinus = {
                                            updateThermostat {
                                                it.copy(maxTempCelsius = (it.maxTempCelsius - 0.5).coerceAtLeast(it.minTempCelsius + 0.5))
                                            }
                                        },
                                        onPlus = {
                                            updateThermostat {
                                                it.copy(maxTempCelsius = (it.maxTempCelsius + 0.5).coerceAtMost(35.0))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VividDeviceCard(
                                modifier = Modifier.weight(1f),
                                title = l("Regeln", "Rules"),
                                status = l("Zeit & Ort", "Time & location"),
                                isActive = true,
                                icon = Icons.Outlined.PlayCircleOutline,
                                accent = SmartThingsVivid.BlueBright,
                                cardBg = cardBg,
                                activeCardBg = activeCardBg,
                                titleColor = textMain,
                                subColor = textSub,
                                onClick = onOpenRules
                            )
                            VividDeviceCard(
                                modifier = Modifier.weight(1f),
                                title = l("Verlauf", "History"),
                                status = l("Protokoll öffnen", "Open log"),
                                isActive = true,
                                icon = Icons.Rounded.Refresh,
                                accent = SmartThingsVivid.Emerald,
                                cardBg = cardBg,
                                activeCardBg = activeCardBg,
                                titleColor = textMain,
                                subColor = textSub,
                                onClick = { showLog = true }
                            )
                        }
                    }
                }

                SmartThingsTab.MENU -> {
                    item {
                        val modeHint = if (isDark) {
                            l("Dunkelmodus aktiv • Tippen für transparenten Hellmodus", "Dark mode active • Tap for transparent light mode")
                        } else {
                            l("Transparenter Hellmodus aktiv • Tippen für Dunkelmodus", "Transparent light mode active • Tap for dark mode")
                        }
                        VividMenuCard(
                            title = if (isDark) l("Dunkelmodus", "Dark mode") else l("Transparenter Modus", "Transparent mode"),
                            subtitle = modeHint,
                            accent = SmartThingsVivid.Cyan,
                            cardBg = cardBg,
                            titleColor = textMain,
                            subColor = textSub,
                            onClick = onCycleThemeMode
                        )
                    }
                    item {
                        VividMenuCard(
                            title = l("SwitchBot & Tuya Cloud", "SwitchBot & Tuya Cloud"),
                            subtitle = l(
                                "API-Keys, Sensor-ID und Schalter-Aktionen verwalten",
                                "Manage API keys, sensor ID and switch actions"
                            ),
                            accent = SmartThingsVivid.BlueBright,
                            cardBg = cardBg,
                            titleColor = textMain,
                            subColor = textSub,
                            onClick = { showSettingsDialog = true }
                        )
                    }
                    item {
                        VividMenuCard(
                            title = l("Regeln & Automationen", "Rules & automations"),
                            subtitle = l(
                                "Zeitpläne und Geofence-Aktionen für den Wohnwagen",
                                "Schedules and geofence actions for your caravan"
                            ),
                            accent = SmartThingsVivid.Amber,
                            cardBg = cardBg,
                            titleColor = textMain,
                            subColor = textSub,
                            onClick = onOpenRules
                        )
                    }
                    item {
                        Text(
                            text = l("Smart-Home-Apps", "Smart home apps"),
                            color = textMain,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(apps) { itemApp ->
                                VividAppCard(app = itemApp, cardBg = cardBg, subColor = textSub) {
                                    openFirstInstalledApp(context, itemApp.packageNames, itemApp.name)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLog) {
        LogDialog(onDismiss = { showLog = false })
    }

    if (showSettingsDialog) {
        CockpitSettingsDialog(
            initialConfig = config,
            availableApps = apps,
            onDismiss = { showSettingsDialog = false },
            onSave = { newConfig ->
                config = newConfig
                CockpitConfigStore.save(context, newConfig)
                showSettingsDialog = false
                if (newConfig.isTemperatureConfigured) {
                    scope.launch { refreshTemperature() }
                }
            },
            onTestAction = { slot, binding, draftConfig ->
                executeBinding(context, slot, binding, draftConfig).fold(
                    onSuccess = { msg -> "OK: $msg" },
                    onFailure = { err -> "Fehler: ${err.message}" }
                )
            }
        )
    }
}

@Composable
private fun VividTopBar(
    title: String,
    isDark: Boolean,
    onAddClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val pillBg = if (isDark) Color(0xFF171E27) else Color.White.copy(alpha = 0.72f)
    val fg = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = pillBg,
            border = BorderStroke(1.dp, SmartThingsVivid.BlueBright.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(SmartThingsVivid.Blue.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Home,
                        contentDescription = null,
                        tint = SmartThingsVivid.BlueBright,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = title,
                    color = fg,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = pillBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(SmartThingsVivid.Blue.copy(alpha = 0.16f))
                        .clickable { onAddClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = SmartThingsVivid.BlueBright,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { onSettingsClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VividStatusPill(
    label: String,
    accent: Color,
    containerColor: Color
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = label,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VividDeviceCard(
    modifier: Modifier = Modifier,
    title: String,
    status: String,
    isActive: Boolean,
    icon: ImageVector,
    accent: Color,
    cardBg: Color,
    activeCardBg: Color,
    titleColor: Color,
    subColor: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(94.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        color = if (isActive) activeCardBg else cardBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    color = titleColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = status,
                    color = if (isActive) accent else subColor,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isActive) 0.24f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun VividMetricCard(
    modifier: Modifier = Modifier,
    title: String,
    badge: String,
    lines: List<String>,
    icon: ImageVector,
    accent: Color,
    containerColor: Color,
    titleColor: Color,
    subColor: Color
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = badge,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            Text(
                text = title,
                color = titleColor,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1
            )
            lines.forEach { line ->
                Text(
                    text = line,
                    color = subColor,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun VividMenuCard(
    title: String,
    subtitle: String,
    accent: Color,
    cardBg: Color,
    titleColor: Color,
    subColor: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = titleColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = subColor,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun VividBottomNavBar(
    activeTab: SmartThingsTab,
    isDark: Boolean,
    en: Boolean,
    onSelect: (SmartThingsTab) -> Unit
) {
    val barBg = if (isDark) Color(0xFF151C24).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.85f)
    val selectedBg = SmartThingsVivid.Blue.copy(alpha = if (isDark) 0.28f else 0.16f)
    val activeColor = SmartThingsVivid.BlueBright
    val inactiveColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

    val tabs = listOf(
        Triple(SmartThingsTab.HOME, "Home", Icons.Outlined.Home),
        Triple(SmartThingsTab.DEVICES, if (en) "Devices" else "Geräte", Icons.Outlined.DevicesOther),
        Triple(SmartThingsTab.ROUTINES, if (en) "Routines" else "Routinen", Icons.Outlined.PlayCircleOutline),
        Triple(SmartThingsTab.MENU, if (en) "Menu" else "Menü", Icons.Outlined.Menu)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = barBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = if (isDark) 10.dp else 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { (tab, label, icon) ->
                    val selected = tab == activeTab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) selectedBg else Color.Transparent)
                            .clickable { onSelect(tab) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) activeColor else inactiveColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = label,
                            color = if (selected) activeColor else inactiveColor,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

suspend fun executeBinding(
    context: Context,
    slot: ActionSlot,
    binding: ActionBinding,
    activeConfig: CockpitConfig
): Result<String> {
    return when (binding.type) {
        ActionTargetType.NONE -> Result.failure(IllegalStateException("Nicht eingerichtet"))
        ActionTargetType.SMARTLIFE_CLOUD_SCENE -> TuyaCloudClient.triggerScene(
            region = activeConfig.tuyaRegion,
            clientId = activeConfig.tuyaClientId,
            secret = activeConfig.tuyaClientSecret,
            homeId = activeConfig.tuyaHomeId,
            sceneId = binding.target,
            isV2Rule = binding.commandOrMethod == "v2"
        )
        ActionTargetType.WEBHOOK -> SwitchBotClient.sendWebhook(
            url = binding.target,
            method = binding.commandOrMethod.ifBlank { "POST" }
        )
        ActionTargetType.SWITCHBOT_DEVICE -> SwitchBotClient.sendDeviceCommand(
            token = activeConfig.switchBotToken,
            secret = activeConfig.switchBotSecret,
            deviceId = binding.target,
            command = binding.commandOrMethod.ifBlank { slot.defaultCommand },
            commandType = "command"
        )
        ActionTargetType.SWITCHBOT_IR -> SwitchBotClient.sendDeviceCommand(
            token = activeConfig.switchBotToken,
            secret = activeConfig.switchBotSecret,
            deviceId = binding.target,
            command = binding.commandOrMethod.ifBlank { slot.defaultCommand },
            commandType = "command"
        )
        ActionTargetType.SWITCHBOT_SCENE -> SwitchBotClient.executeScene(
            token = activeConfig.switchBotToken,
            secret = activeConfig.switchBotSecret,
            sceneId = binding.target
        )
        ActionTargetType.LAUNCH_APP -> {
            val ok = openFirstInstalledApp(
                context = context,
                packageNames = listOf(binding.target),
                label = binding.label.ifBlank { binding.target }
            )
            if (ok) {
                Result.success("${binding.label.ifBlank { "App" }} geöffnet")
            } else {
                Result.failure(IllegalStateException("${binding.label.ifBlank { binding.target }} nicht installiert"))
            }
        }
    }
}

@Composable
private fun ThresholdStepperCard(
    modifier: Modifier = Modifier,
    label: String,
    valueText: String,
    accent: Color,
    inner: Color,
    sub: Color,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(inner)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = label, color = sub, fontSize = 11.sp, maxLines = 1)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmallRoundButton(text = "-", containerColor = accent.copy(alpha = 0.18f), onClick = onMinus)
            Text(text = valueText, color = accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            SmallRoundButton(text = "+", containerColor = accent.copy(alpha = 0.18f), onClick = onPlus)
        }
    }
}

@Composable
private fun SmallRoundButton(
    text: String,
    isLoading: Boolean = false,
    containerColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(enabled = !isLoading) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp
            )
        } else {
            Text(text = text, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun VividAppCard(
    app: SmartAppItem,
    cardBg: Color,
    subColor: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(132.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, app.accent.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(app.accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = app.name.take(2).uppercase(),
                    color = app.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = app.name,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1
            )
            Text(
                text = app.roleDe,
                color = subColor,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

private fun formatTemp(value: Double): String =
    String.format(Locale.GERMANY, "%.1f °C", value)

fun openFirstInstalledApp(context: Context, packageNames: List<String>, label: String): Boolean {
    val pm = context.packageManager
    val intent = packageNames
        .mapNotNull { pkg -> pm.getLaunchIntentForPackage(pkg) }
        .firstOrNull()

    return if (intent != null) {
        context.startActivity(intent)
        true
    } else {
        Toast.makeText(context, "$label nicht installiert", Toast.LENGTH_SHORT).show()
        false
    }
}
