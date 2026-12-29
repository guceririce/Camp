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
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.time.Duration.Companion.seconds

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: android.content.Intent) { super.onNewIntent(intent); setIntent(intent); if (intent.getBooleanExtra("open_log", false)) AppNotifier.openLogOnStart = true }
    override fun onCreate(savedInstanceState: Bundle?) { if (intent?.getBooleanExtra("open_log", false) == true) AppNotifier.openLogOnStart = true
        super.onCreate(savedInstanceState)
        ThermostatScheduler.schedule(this)
        AutomationEngine.scheduleTimeChecks(this)
        AppNotifier.createChannel(this)
        AppNotifier.requestPermissionIfNeeded(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT
            ), navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT
            )
        )
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        setContent {
            AppRoot()
        }
    }

}


private fun loadFavList(ctx: Context): List<String> {
    val p = ctx.getSharedPreferences("camp_favs", Context.MODE_PRIVATE)
    val raw = p.getString("fav_list", null)
    if (!raw.isNullOrBlank()) return raw.split(",").filter { it.isNotBlank() }
    return listOf(p.getString("slot_1", "hub2") ?: "hub2", p.getString("slot_2", "heidenfeld") ?: "heidenfeld").distinct()
}
private fun saveFavList(ctx: Context, list: List<String>) {
    ctx.getSharedPreferences("camp_favs", Context.MODE_PRIVATE).edit().putString("fav_list", list.joinToString(",")).apply()
}
enum class Screen { COCKPIT, RULES, SETTINGS }
enum class SmartThingsTab { HOME, DEVICES, ROUTINES, MENU }

enum class ControlActionType {
    HEIDENFELD_ON, HEIDENFELD_OFF, INNER_LIGHT, OUTER_LIGHT
}

data class SmartAppItem(
    val name: String, val roleDe: String, val packageNames: List<String>, val accent: Color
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
                onOpenSettings = { screen = Screen.SETTINGS })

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
                onBack = { screen = Screen.COCKPIT })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val lang = LocalAppLang.current
    val tiles = LocalTileTokens.current

    fun l(de: String, eng: String): String = translateText(lang, de, eng)

    var activeTab by remember { mutableStateOf(SmartThingsTab.HOME) }
    var config by remember { mutableStateOf(CockpitConfigStore.load(context)) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }
    LaunchedEffect(AppNotifier.openLogOnStart) { if (AppNotifier.openLogOnStart) { showLog = true; AppNotifier.openLogOnStart = false } }
    var show3DSheet by remember { mutableStateOf(false) }
    var showSiteProjects by remember { mutableStateOf(false) }
    var favList by remember { mutableStateOf(loadFavList(context)) }

    var showFavDialog by remember { mutableStateOf(false) }
    val favOn = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }

    var tempReading by remember {
        mutableStateOf(CockpitConfigStore.loadCachedTemperature(context, config.tempDeviceName))
    }
    var isRefreshingTemp by remember { mutableStateOf(false) }
    var tempError by remember { mutableStateOf<String?>(null) }

    var innerLightOn by remember { mutableStateOf(false) }
    var outerLightOn by remember { mutableStateOf(false) }
    var heidenfeldOn by remember { mutableStateOf(false) }
    var lastActionFeedback by remember { mutableStateOf<String?>(null) }
    var modeState by remember { mutableStateOf(CampModeStore.current(context)) }
    var nightWindow by remember { mutableStateOf(CampModeStore.loadNightWindow(context)) }


    val apps = remember(tiles.warmAccent) {
        listOf(
            SmartAppItem(
                "SmartLife", "Heidenfeld IR/RF", listOf("com.tuya.smartlife"), SmartThingsVivid.Blue
            ), SmartAppItem(
                "Google Home",
                "Hub & Szenen",
                listOf("com.google.android.apps.chromecast.app"),
                SmartThingsVivid.Emerald
            ), SmartAppItem(
                "SmartThings",
                "Smarthome",
                listOf("com.samsung.android.oneconnect"),
                SmartThingsVivid.Cyan
            ), SmartAppItem(
                "SwitchBot",
                "Schalter & Bot",
                listOf("com.theswitchbot.switchbot"),
                SmartThingsVivid.Coral
            ), SmartAppItem(
                "WiseMirror",
                "Spiegel-App",
                listOf("com.smartteam.smartmirror", "com.sagetech.mirroringapp"),
                SmartThingsVivid.Violet
            ), SmartAppItem(
                "EseeCloud",
                "Kamera Außen",
                listOf("com.juanvision.eseecloud30"),
                SmartThingsVivid.BlueBright
            ), SmartAppItem(
                "cam720",
                "Kamera Innen/Hof",
                listOf("com.jooan.qiaoanzhilian.fmr.gp"),
                SmartThingsVivid.Violet
            ), SmartAppItem(
                "MTCam HD", "Rückfahrkamera", listOf("com.rt.mtcamhd"), SmartThingsVivid.Cyan
            ), SmartAppItem(
                "LotusLamp X", "LED Streifen", listOf("com.szelk.ledlamppro", "com.szelk.ledlamp"), tiles.warmAccent
            ), SmartAppItem(
                "Tether", "Wohnwagen WLAN", listOf("com.tplink.tether"), SmartThingsVivid.Emerald
            )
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
                lastActionFeedback =
                    "${slot.titleDe}: " + l("keine Aktion hinterlegt", "no action set")
                val res = snackbarHostState.showSnackbar(
                    message = "${slot.titleDe}: " + l(
                        "Noch keine Aktion belegt", "No action assigned yet"
                    ), actionLabel = l("Einrichten", "Set up"), duration = SnackbarDuration.Short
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
                        message = "${slot.titleDe}: $errMsg", duration = SnackbarDuration.Short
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
            tempError =
                err.message ?: l("SwitchBot Abruf fehlgeschlagen", "SwitchBot request failed")
        }
    }

    fun updateThermostat(transform: (ThermostatConfig) -> ThermostatConfig) {
        val updatedConfig = config.copy(thermostat = transform(config.thermostat))
        config = updatedConfig
        CockpitConfigStore.save(context, updatedConfig)
        if (updatedConfig.thermostat.enabled) {
            ThermostatScheduler.schedule(context)
            val immediate = androidx.work.OneTimeWorkRequestBuilder<ThermostatWorker>()
                .setConstraints(
                    androidx.work.Constraints.Builder()
                        .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                        .build()
                )
                .build()
            androidx.work.WorkManager.getInstance(context).enqueueUniqueWork(
                "thermostat_immediate_tick",
                androidx.work.ExistingWorkPolicy.REPLACE,
                immediate
            )
        }
    }
    LaunchedEffect(config.switchBotToken, config.switchBotSecret, config.tempDeviceId) {
        if (config.isTemperatureConfigured) {
            while (true) {
                refreshTemperature()
                delay(60.seconds)
            }
        }
    }
    val screenModifier = if (isDark) {
        val darkBrush =
            if (activeTab == SmartThingsTab.DEVICES || activeTab == SmartThingsTab.ROUTINES) {
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF192B32), Color(0xFF101920), SmartThingsVivid.DarkBg)
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E151D), SmartThingsVivid.DarkBg)
                )
            }
        Modifier.background(darkBrush)
    } else {
        Modifier.background(Color.Black.copy(alpha = 0.08f))

    }
    val cardBg = tiles.cardOff
    val activeCardBg = tiles.cardOn
    val textMain = MaterialTheme.colorScheme.onSurface
    val textSub = MaterialTheme.colorScheme.onSurfaceVariant
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            VividBottomNavBar(
                activeTab = activeTab, isDark = isDark, lang = lang, onSelect = { activeTab = it })
        },
        modifier = Modifier
            .fillMaxSize()
            .then(screenModifier)
    ) { innerPadding ->
        var pullRefreshing by remember { mutableStateOf(false) }
        var pullOffset by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(pullRefreshing) {
            if (pullRefreshing) {
                try {
                    refreshTemperature()
                    Toast.makeText(context, "Aktualisiert", Toast.LENGTH_SHORT).show()
                } finally {
                    kotlinx.coroutines.delay(1950L)
                    pullRefreshing = false
                    pullOffset = 0f
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (pullRefreshing) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF151C24),
                    border = BorderStroke(1.dp, SmartThingsVivid.BlueBright.copy(alpha = 0.55f)),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(8.dp).size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = SmartThingsVivid.BlueBright
                    )
                }
            }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = if (pullRefreshing) 115f else pullOffset }
                .pointerInput(activeTab) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                        var switched = false
                        var pulled = false
                        while (!switched && !pulled) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val dx = ch.position.x - down.position.x
                            val dy = ch.position.y - down.position.y
                            if (dy > 95f && kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.5f && down.position.y < 1400f && !pullRefreshing) {
                                pulled = true
                                pullRefreshing = true
                                ch.consume()
                                break
                            }
                            if (kotlin.math.abs(dx) > 75f && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.4f && !ch.isConsumed) {
                                val order = SmartThingsTab.entries
                                val cur = order.indexOf(activeTab)
                                if (dx < 0 && cur < order.lastIndex) {
                                    activeTab = order[cur + 1]
                                    switched = true
                                    ch.consume()
                                } else if (dx > 0 && cur > 0) {
                                    activeTab = order[cur - 1]
                                    switched = true
                                    ch.consume()
                                }
                            }
                        }
                    }
                },
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                VividTopBar(
                    title = l("Wohnwagen", "Caravan"),
                    onTitleClick = { show3DSheet = true },
                    onAddClick = { showSettingsDialog = true },
                    onSettingsClick = onOpenSettings
                )
            }
            when (activeTab) {
                SmartThingsTab.HOME -> {
                    item {
                        val (activeMode, isManualMode) = modeState
                        val modeAccent = when (activeMode) {
                            CampMode.HOME -> SmartThingsVivid.Emerald
                            CampMode.AWAY -> SmartThingsVivid.BlueBright
                            CampMode.NIGHT -> SmartThingsVivid.Violet
                        }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, tiles.borderOff),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CustomStatusPill(
                                        slot = 1, modifier = Modifier.weight(1f), config = config, tempReading = tempReading,
                                        cardBg = activeCardBg, defaultAccent = tiles.warmAccent,
                                        onRefreshTemp = { if (config.isTemperatureConfigured && !isRefreshingTemp) scope.launch { refreshTemperature(); Toast.makeText(context, "Aktualisiert", Toast.LENGTH_SHORT).show() } }
                                    )
                                    CustomStatusPill(
                                        slot = 2, modifier = Modifier.weight(1f), config = config, tempReading = tempReading,
                                        cardBg = activeCardBg, defaultAccent = SmartThingsVivid.BlueBright,
                                        onRefreshTemp = { if (config.isTemperatureConfigured && !isRefreshingTemp) scope.launch { refreshTemperature(); Toast.makeText(context, "Aktualisiert", Toast.LENGTH_SHORT).show() } }
                                    )
                                    StatusBarPill(
                                        modifier = Modifier.weight(1f), label = activeMode.labelFor(lang),
                                        sublabel = if (isManualMode) l("Manuell", "Manual") else "Auto",
                                        accent = modeAccent, cardBg = activeCardBg,
                                        onClick = {
                                            val next = activeMode.next(); CampModeStore.setManual(context, next); modeState = CampModeStore.current(context)
                                            if (config.thermostat.enabled) { ThermostatStateStore.clear(context); androidx.work.WorkManager.getInstance(context).enqueue(androidx.work.OneTimeWorkRequestBuilder<ThermostatWorker>().build()) }
                                        },
                                        onLongClick = {
                                            CampModeStore.clearManual(context); modeState = CampModeStore.current(context)
                                            if (config.thermostat.enabled) { ThermostatStateStore.clear(context); androidx.work.WorkManager.getInstance(context).enqueue(androidx.work.OneTimeWorkRequestBuilder<ThermostatWorker>().build()) }
                                        }
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(text = l("Favoriten", "Favorites"), style = MaterialTheme.typography.titleMedium, color = textMain, modifier = Modifier.padding(start = 2.dp))
                                    Icon(imageVector = Icons.Rounded.Settings, contentDescription = null, tint = textSub, modifier = Modifier.size(18.dp).clickable { showFavDialog = true })
                                }
                                val myDevs = remember(showSettingsDialog, showFavDialog) { MyDeviceStore.load(context) }
                                LaunchedEffect(favList, myDevs) {
                                    favList.filter { it.startsWith("dev:") }.forEach { k ->
                                        val d = myDevs.firstOrNull { "dev:${it.id}" == k } ?: return@forEach
                                        TuyaCloudClient.deviceStatus(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, d.id).onSuccess { m -> m[d.switchCode]?.lowercase()?.let { favOn[d.id] = (it == "true") } }
                                    }
                                }
                                favList.chunked(2).forEach { pair ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        pair.forEach { key ->
                                            when {
                                                key == "heidenfeld" -> {
                                                    val tg = { applyAction(if (heidenfeldOn) ControlActionType.HEIDENFELD_OFF else ControlActionType.HEIDENFELD_ON) }
                                                    VividDeviceCard(modifier = Modifier.weight(1f), title = "Heidenfeld HF110", status = if (heidenfeldOn) l("An", "On") else l("Aus", "Off"), isActive = heidenfeldOn, icon = Icons.Rounded.WbSunny, accent = SmartThingsVivid.Coral, cardBg = if (isDark) Color(0xFF162032) else Color.White.copy(alpha = 0.65f), activeCardBg = activeCardBg, titleColor = textMain, subColor = textSub, onToggle = tg, onLongClick = { showFavDialog = true }, onClick = tg)
                                                }
                                                key.startsWith("dev:") && myDevs.any { "dev:${it.id}" == key } -> {
                                                    val d = myDevs.first { "dev:${it.id}" == key }
                                                    val isOn = favOn[d.id] ?: false
                                                    val tg = { scope.launch { val nxt = !isOn; TuyaCloudClient.switchDevice(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, d.id, d.switchCode, nxt).onSuccess { favOn[d.id] = nxt } } }
                                                    VividDeviceCard(modifier = Modifier.weight(1f), title = d.name, status = if (isOn) l("An", "On") else l("Aus", "Off"), isActive = isOn, icon = Icons.Rounded.Bolt, accent = SmartThingsVivid.BlueBright, cardBg = if (isDark) Color(0xFF162032) else Color.White.copy(alpha = 0.65f), activeCardBg = activeCardBg, titleColor = textMain, subColor = textSub, onToggle = { tg() }, onLongClick = { showFavDialog = true }, onClick = { tg() })
                                                }
                                                else -> VividDeviceCard(modifier = Modifier.weight(1f), title = "Hub 2 Sensor", status = tempReading?.let { val h = it.humidity?.let { hum -> " • $hum%" } ?: ""; String.format(Locale.GERMANY, "%.1f °C%s", it.temperatureCelsius, h) } ?: (tempError ?: l("Einrichten", "Set up")), isActive = tempReading != null, icon = Icons.Rounded.Thermostat, accent = SmartThingsVivid.Cyan, cardBg = if (isDark) Color(0xFF162032) else Color.White.copy(alpha = 0.65f), activeCardBg = activeCardBg, titleColor = textMain, subColor = textSub, onLongClick = { showFavDialog = true }, onClick = { if (config.isTemperatureConfigured) scope.launch { refreshTemperature() } else showSettingsDialog = true })
                                            }
                                        }
                                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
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

                    item {
                        PowerMeterCard(
                            config = config,
                            card = cardBg,
                            txt = textMain,
                            sub = textSub,
                            accent = SmartThingsVivid.BlueBright
                        )
                    }
                    item {
                        Text(
                            text = l("Kameras & WiseMirror", "Cameras & WiseMirror"),
                            style = MaterialTheme.typography.titleMedium,
                            color = textMain,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            camAndMirror.chunked(2).forEach { pair ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    pair.forEach { itemApp ->
                                        VividAppCard(modifier = Modifier.weight(1f), app = itemApp, cardBg = cardBg, subColor = textSub) {
                                            openFirstInstalledApp(context, itemApp.packageNames, itemApp.name)
                                        }
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                SmartThingsTab.DEVICES -> {
                    item {
                        Text(
                            text = l("Wohnraum & Klima", "Living area & climate"),
                            style = MaterialTheme.typography.titleMedium,
                            color = textMain,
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
                                    String.format(
                                        Locale.GERMANY,
                                        "%.1f °C%s",
                                        it.temperatureCelsius,
                                        h
                                    )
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
                                        scope.launch { refreshTemperature(); Toast.makeText(context, "Aktualisiert", Toast.LENGTH_SHORT).show() }
                                    } else {
                                        showSettingsDialog = true
                                    }
                                }
                            )
                            val toggleHeidenfeld = {
                                applyAction(
                                    if (heidenfeldOn) ControlActionType.HEIDENFELD_OFF else ControlActionType.HEIDENFELD_ON
                                )
                            }
                            VividDeviceCard(
                                modifier = Modifier.weight(1f),
                                title = "Heidenfeld HF110",
                                status = if (heidenfeldOn) l("An", "On") else l("Aus", "Off"),
                                isActive = heidenfeldOn,
                                icon = Icons.Rounded.WbSunny,
                                accent = SmartThingsVivid.Coral,
                                cardBg = cardBg,
                                activeCardBg = activeCardBg,
                                titleColor = textMain,
                                subColor = textSub,
                                onToggle = toggleHeidenfeld,
                                onClick = toggleHeidenfeld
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
                        PowerMeterCard(
                            config = config,
                            card = cardBg,
                            txt = textMain,
                            sub = textSub,
                            accent = SmartThingsVivid.BlueBright
                        )
                    }

                    item {
                        SmartDevicesCard(
                            config = config,
                            card = cardBg,
                            txt = textMain,
                            sub = textSub,
                            accent = SmartThingsVivid.BlueBright
                        )
                        NetworkMonitorCard(config = config, card = LocalTileTokens.current.cardOff, txt = Color.White, sub = Color(0xFF94A3B8), accent = SmartThingsVivid.BlueBright)
                    }

                    item {
                        SmartScenesCard(
                            config = config,
                            card = cardBg,
                            txt = textMain,
                            sub = textSub,
                            accent = tiles.warmAccent
                        )
                    }
                }

                SmartThingsTab.ROUTINES -> {
                    item {
                        Text(
                            text = l("Heizung & Zeitfenster", "Heating & schedule"),
                            style = MaterialTheme.typography.titleMedium,
                            color = textMain,
                            modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 2.dp)
                        )
                    }
                    item {
                        val thermo = config.thermostat
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = if (thermo.enabled) activeCardBg else cardBg,
                            border = BorderStroke(
                                1.dp,
                                if (thermo.enabled) tiles.borderOn
                                else Color.White.copy(alpha = 0.18f)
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
                                            style = MaterialTheme.typography.titleMedium,
                                            color = textMain
                                        )
                                        Text(
                                            text = l("Zielbereich ", "Target range ") +
                                                formatTemp(thermo.minTempCelsius) + " – " +
                                                formatTemp(thermo.maxTempCelsius),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (thermo.enabled) SmartThingsVivid.Emerald else textSub
                                        )
                                    }
                                    Switch(
                                        checked = thermo.enabled,
                                        onCheckedChange = { enabled ->
                                            updateThermostat { it.copy(enabled = enabled) }
                                            if (enabled) {
                                                ThermostatStateStore.clear(context)
                                                androidx.work.WorkManager.getInstance(context).enqueue(
                                                    androidx.work.OneTimeWorkRequestBuilder<ThermostatWorker>().build()
                                                )
                                            } else if (ThermostatStateStore.lastSentSlot(context) == ActionSlot.HEIDENFELD_ON) {
                                                ThermostatStateStore.clear(context)
                                                applyAction(ControlActionType.HEIDENFELD_OFF)
                                            }
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = SmartThingsVivid.Blue,
                                            uncheckedThumbColor = Color.White,
                                            uncheckedTrackColor = Color(0xFF475569),
                                            uncheckedBorderColor = Color(0xFF94A3B8)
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
                                        inner = if (thermo.enabled) cardBg else activeCardBg,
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
                                        accent = tiles.warmAccent,
                                        inner = if (thermo.enabled) cardBg else activeCardBg,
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ThresholdStepperCard(
                                        modifier = Modifier.weight(1f),
                                        label = l("Nacht ab", "Night from"),
                                        valueText = String.format(Locale.GERMANY, "%02d:%02d", nightWindow.startHour, nightWindow.startMinute),
                                        accent = SmartThingsVivid.Violet,
                                        inner = if (thermo.enabled) cardBg else activeCardBg,
                                        sub = textSub,
                                        onMinus = {
                                            val next = nightWindow.copy(startHour = (nightWindow.startHour + 23) % 24)
                                            nightWindow = next
                                            CampModeStore.saveNightWindow(context, next)
                                            modeState = CampModeStore.current(context)
                                            if (config.thermostat.enabled) {
                                                ThermostatStateStore.clear(context)
                                                androidx.work.WorkManager.getInstance(context).enqueue(androidx.work.OneTimeWorkRequestBuilder<ThermostatWorker>().build())
                                            }
                                        },
                                        onPlus = {
                                            val next = nightWindow.copy(startHour = (nightWindow.startHour + 1) % 24)
                                            nightWindow = next
                                            CampModeStore.saveNightWindow(context, next)
                                            modeState = CampModeStore.current(context)
                                            if (config.thermostat.enabled) {
                                                ThermostatStateStore.clear(context)
                                                androidx.work.WorkManager.getInstance(context).enqueue(androidx.work.OneTimeWorkRequestBuilder<ThermostatWorker>().build())
                                            }
                                        }
                                    )
ThresholdStepperCard(
modifier = Modifier.weight(1f),
label = l("Nacht bis", "Night until"),
valueText = String.format(Locale.GERMANY, "%02d:%02d", nightWindow.endHour, nightWindow.endMinute),
accent = SmartThingsVivid.Cyan,
inner = if (thermo.enabled) cardBg else activeCardBg,
sub = textSub,
onMinus = {
val next = nightWindow.copy(endHour = (nightWindow.endHour + 23) % 24)
nightWindow = next
CampModeStore.saveNightWindow(context, next)
modeState = CampModeStore.current(context)
if (config.thermostat.enabled) {
ThermostatStateStore.clear(context)
androidx.work.WorkManager.getInstance(context).enqueue(androidx.work.OneTimeWorkRequestBuilder<ThermostatWorker>().build())
}
},
onPlus = {
val next = nightWindow.copy(endHour = (nightWindow.endHour + 1) % 24)
nightWindow = next
CampModeStore.saveNightWindow(context, next)
modeState = CampModeStore.current(context)
if (config.thermostat.enabled) {
ThermostatStateStore.clear(context)
androidx.work.WorkManager.getInstance(context).enqueue(androidx.work.OneTimeWorkRequestBuilder<ThermostatWorker>().build())
}
}
)
}
}
}
}
item {
Text(
text = l("Regeln & Protokoll", "Rules & history"),
style = MaterialTheme.typography.titleMedium,
color = textMain,
modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 2.dp)
)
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
isActive = false,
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
isActive = false,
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
}                SmartThingsTab.MENU -> {
                    item {
                        VividMenuCard(
                            title = translateText(lang, "Platz-Projekte & Einkauf", "Site projects & shopping", "Kamp Projeleri ve Al\u0131\u015fveri\u015f", "\u041f\u0440\u043e\u0435\u043a\u0442\u044b \u0443\u0447\u0430\u0441\u0442\u043a\u0430 \u0438 \u043f\u043e\u043a\u0443\u043f\u043a\u0438"),
                            subtitle = translateText(lang, "Aufgaben, Ma\u00dfe & Baumarkt-Liste f\u00fcr deinen Platz", "Tasks, dimensions & shopping list", "Kamp yeriniz i\u00e7in g\u00f6revler, \u00f6l\u00e7\u00fcler ve liste", "\u0417\u0430\u0434\u0430\u0447\u0438, \u0440\u0430\u0437\u043c\u0435\u0440\u044b \u0438 \u0441\u043f\u0438\u0441\u043e\u043a \u043f\u043e\u043a\u0443\u043f\u043e\u043a"),
                            accent = SmartThingsVivid.BlueBright, cardBg = cardBg, titleColor = textMain, subColor = textSub,
                            onClick = { showSiteProjects = true }
                        )
                    }
                    item {
                        VividMenuCard(
                            title = translateText(lang, "SwitchBot & Tuya Cloud", "SwitchBot & Tuya Cloud", "SwitchBot ve Tuya Bulut", "SwitchBot \u0438 \u043e\u0431\u043b\u0430\u043a\u043e Tuya"),
                            subtitle = translateText(lang, "API-Keys, Sensor-ID und Schalter-Aktionen verwalten", "Manage API keys, sensor ID and switch actions", "API anahtarlar\u0131n\u0131, sens\u00f6r kimli\u011fini ve eylemleri y\u00f6netin", "\u0423\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435 API-\u043a\u043b\u044e\u0447\u0430\u043c\u0438, ID \u0434\u0430\u0442\u0447\u0438\u043a\u0430 \u0438 \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u044f\u043c\u0438"),
                            accent = SmartThingsVivid.BlueBright, cardBg = cardBg, titleColor = textMain, subColor = textSub,
                            onClick = { showSettingsDialog = true }
                        )
                    }
                    item {
                        Text(
                            text = l("Smart-Home-Apps", "Smart home apps"),
                            style = MaterialTheme.typography.titleMedium,
                            color = textMain,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            apps.chunked(5).forEach { rowApps ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowApps.forEach { itemApp ->
                                        CompactAppTile(
                                            modifier = Modifier.weight(1f),
                                            app = itemApp,
                                            cardBg = cardBg
                                        ) {
                                            openFirstInstalledApp(
                                                context,
                                                itemApp.packageNames,
                                                itemApp.name
                                            )
                                        }
                                    }
                                    repeat(5 - rowApps.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                }
            }
        }
        if (showFavDialog) {
            val devs = remember { MyDeviceStore.load(context) }
            var draft by remember(favList) { mutableStateOf(favList) }
            val allItems = listOf("hub2" to "Hub 2 Sensor", "heidenfeld" to "Heidenfeld HF110") + devs.map { "dev:${it.id}" to it.name }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showFavDialog = false },
                containerColor = cardBg,
                title = { Text(l("Favoriten", "Favorites"), color = textMain) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        allItems.forEach { (k, lbl) ->
                            val sel = k in draft
                            Surface(
                                shape = CircleShape,
                                color = if (sel) SmartThingsVivid.Blue.copy(alpha = 0.24f) else if (isDark) Color(0xFF162032) else Color.Black.copy(alpha = 0.05f),
                                border = BorderStroke(1.dp, if (sel) SmartThingsVivid.BlueBright else SmartThingsVivid.BlueBright.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth().clip(CircleShape).clickable {
                                    draft = if (sel && draft.size > 1) draft - k else if (!sel) draft + k else draft
                                }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(lbl, color = textMain, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                                    if (sel) Icon(Icons.Rounded.Check, contentDescription = null, tint = SmartThingsVivid.BlueBright, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                },
                dismissButton = {
                    androidx.compose.material3.Button(onClick = { showFavDialog = false }, colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color(0xFFCBD5E1)), shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                    }
                },
                confirmButton = {
                    androidx.compose.material3.Button(onClick = { saveFavList(context, draft); favList = draft; showFavDialog = false }, colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = SmartThingsVivid.BlueBright, contentColor = Color(0xFF0F172A)), shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Rounded.Check, contentDescription = "Save", modifier = Modifier.size(20.dp))
                    }
                }
            )
        }
        if (show3DSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { show3DSheet = false },
                sheetState = sheetState,
                containerColor = cardBg,
                contentColor = textMain
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = l("Wohnwagen • 3D-Ansicht", "Caravan • 3D view"), modifier = Modifier.clickable { show3DSheet = false; showSiteProjects = true },
                        style = MaterialTheme.typography.titleMedium,
                        color = textMain
                    )
                    Text(
                        text = l("3D-Platzansicht · Ziehen zum Drehen", "3D site view · Drag to rotate"),
                        style = MaterialTheme.typography.labelMedium,
                        color = textSub
                    )
                    Site3DView(
                        solids = campSolids(),
                        hotspots = campHotspots(heidenfeldOn, innerLightOn, outerLightOn),
                        onHotspotTap = { id ->
                            if (id == "heidenfeld") {
                                applyAction(
                                    if (heidenfeldOn) ControlActionType.HEIDENFELD_OFF else ControlActionType.HEIDENFELD_ON
                                )
                            }
                        }
                    )
                }
            }
        }

        if (showSiteProjects) {
            SiteProjectsFullScreen(onBack = { showSiteProjects = false })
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
                        scope.launch { refreshTemperature(); Toast.makeText(context, "Aktualisiert", Toast.LENGTH_SHORT).show() }
                    }
                },
                onTestAction = { slot, binding, draftConfig ->
                    executeBinding(
                        context,
                        slot,
                        binding,
                        draftConfig
                    ).fold(
                        onSuccess = { msg -> "OK: $msg" },
                        onFailure = { err -> "Fehler: ${err.message}" })
                })
        }
        }
    }

}

@Composable
private fun VividTopBar(
    title: String, onTitleClick: () -> Unit, onAddClick: () -> Unit, onSettingsClick: () -> Unit
) {
    val tiles = LocalTileTokens.current
    val pillBg = tiles.cardOff
    val fg = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = pillBg,
            border = BorderStroke(1.dp, SmartThingsVivid.BlueBright.copy(alpha = 0.35f)),
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onTitleClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = fg
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Surface(
            shape = CircleShape, color = pillBg, border = BorderStroke(1.dp, tiles.borderOff)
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
                        .clickable { onAddClick() }, contentAlignment = Alignment.Center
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
                        .clickable { onSettingsClick() }, contentAlignment = Alignment.Center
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
    onToggle: (() -> Unit)? = null, onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val tiles = LocalTileTokens.current
    val shape = RoundedCornerShape(22.dp)
    Surface(
        shape = shape, color = if (isActive) activeCardBg else cardBg, border = BorderStroke(
            width = 1.dp, color = if (isActive) tiles.borderOn else tiles.borderOff
        ), modifier = modifier
            .height(118.dp)
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) accent.copy(alpha = 0.22f)
                            else subColor.copy(alpha = 0.12f)
                        ), contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isActive) accent else subColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (onToggle != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isActive) tiles.powerBgOn else tiles.powerBgOff)
                            .clickable(onClick = onToggle), contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = if (isActive) tiles.powerIconOn else tiles.powerIconOff,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isActive) accent else subColor,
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
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = subColor
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f)), contentAlignment = Alignment.Center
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
    activeTab: SmartThingsTab, isDark: Boolean, lang: String, onSelect: (SmartThingsTab) -> Unit
) {
    val tiles = LocalTileTokens.current
    val barBg = if (isDark) Color(0xFF151C24).copy(alpha = 0.96f) else tiles.cardOff
    val selectedBg = SmartThingsVivid.Blue.copy(alpha = if (isDark) 0.28f else 0.14f)
    val activeColor = SmartThingsVivid.BlueBright
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
    val tabs = listOf(
        Triple(SmartThingsTab.HOME, translateText(lang, "Start", "Home"), Icons.Outlined.Home),
        Triple(SmartThingsTab.DEVICES, translateText(lang, "Geräte", "Devices"), Icons.Outlined.DevicesOther),
        Triple(SmartThingsTab.ROUTINES, translateText(lang, "Routinen", "Routines"), Icons.Outlined.PlayCircleOutline),
        Triple(SmartThingsTab.MENU, translateText(lang, "Menü", "Menu"), Icons.Outlined.Menu)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = barBg,
            border = BorderStroke(1.dp, tiles.borderOff),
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
    context: Context, slot: ActionSlot, binding: ActionBinding, activeConfig: CockpitConfig
): Result<String> {
    return when (binding.type) {
        ActionTargetType.NONE -> Result.failure(IllegalStateException("Nicht eingerichtet"))
        ActionTargetType.SMARTLIFE_DEVICE -> TuyaCloudClient.switchDevice(
            region = activeConfig.tuyaRegion,
            clientId = activeConfig.tuyaClientId,
            secret = activeConfig.tuyaClientSecret,
            deviceId = binding.target,
            code = binding.commandOrMethod.ifBlank { "switch_1" },
            on = slot.defaultCommand == "turnOn"
        )
        ActionTargetType.SMARTLIFE_DEVICE -> TuyaCloudClient.switchDevice(
            region = activeConfig.tuyaRegion,
            clientId = activeConfig.tuyaClientId,
            secret = activeConfig.tuyaClientSecret,
            deviceId = binding.target,
            code = binding.commandOrMethod.ifBlank { "switch_1" },
            on = slot.defaultCommand == "turnOn"
        )
        ActionTargetType.SMARTLIFE_CLOUD_SCENE -> {
            val first = TuyaCloudClient.triggerScene(
                region = activeConfig.tuyaRegion,
                clientId = activeConfig.tuyaClientId,
                secret = activeConfig.tuyaClientSecret,
                homeId = activeConfig.tuyaHomeId,
                sceneId = binding.target,
                isV2Rule = binding.commandOrMethod == "v2"
            )
            first
        }

        ActionTargetType.WEBHOOK -> SwitchBotClient.sendWebhook(
            url = binding.target, method = binding.commandOrMethod.ifBlank { "POST" })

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
                label = binding.label.ifBlank { binding.target })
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
            .clip(CircleShape)
            .background(inner)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = sub,
            maxLines = 1
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmallRoundButton(
                text = "-", containerColor = accent.copy(alpha = 0.18f), onClick = onMinus
            )
            Text(
                text = valueText, style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold, fontSize = 15.sp
                ), color = accent
            )
            SmallRoundButton(
                text = "+", containerColor = accent.copy(alpha = 0.18f), onClick = onPlus
            )
        }
    }
}

@Composable
private fun SmallRoundButton(
    text: String, isLoading: Boolean = false, containerColor: Color, onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(enabled = !isLoading) { onClick() }, contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp
            )
        } else {
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }
    }
}

@Composable
private fun VividAppCard(
    modifier: Modifier = Modifier,
    app: SmartAppItem, cardBg: Color, subColor: Color, onClick: () -> Unit
) {
    Surface(
        modifier = modifier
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
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = app.roleDe,
                style = MaterialTheme.typography.labelMedium,
                color = subColor,
                maxLines = 1
            )
        }
    }
}

private fun formatTemp(value: Double): String =
    String.format(Locale.GERMANY, "%.1f °C", value)

fun openFirstInstalledApp(
    context: Context,
    packageNames: List<String>,
    label: String
): Boolean {
    val pm = context.packageManager
    val intent = packageNames.firstNotNullOfOrNull { pkg -> pm.getLaunchIntentForPackage(pkg) }
    return if (intent != null) {
        context.startActivity(intent)
        true
    } else {
        Toast.makeText(context, "$label nicht installiert", Toast.LENGTH_SHORT).show()
        false
    }
}

@Composable
private fun CompactAppTile(
    modifier: Modifier = Modifier,
    app: SmartAppItem,
    cardBg: Color,
    onClick: () -> Unit
) {
    val tiles = LocalTileTokens.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, tiles.borderOff)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(app.accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = app.name.take(2).uppercase(),
                    color = app.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
            Text(
                text = app.name,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun StatusBarPill(
    modifier: Modifier = Modifier,
    label: String,
    sublabel: String,
    accent: Color,
    cardBg: Color,
    isLoading: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = cardBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier
            .height(52.dp)
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = accent
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
