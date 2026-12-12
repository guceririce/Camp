package de.pr.camp

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object EnergyHistoryStore {
    private const val PREFS = "camp_energy_history"
    private const val KEY_LOG = "samples"
    fun record(context: Context, totalKwh: Double, nowMs: Long = System.currentTimeMillis()) {
        if (totalKwh <= 0.0 || totalKwh > 10000.0) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lines = (prefs.getString(KEY_LOG, "") ?: "").lineSequence().filter { it.isNotBlank() }.toMutableList()
        val last = lines.lastOrNull()?.split("|")
        if (nowMs - (last?.getOrNull(0)?.toLongOrNull() ?: 0L) < 600000L && kotlin.math.abs(totalKwh - (last?.getOrNull(1)?.toDoubleOrNull() ?: -1.0)) < 0.01) return
        lines += "$nowMs|$totalKwh"
        prefs.edit { putString(KEY_LOG, (if (lines.size > 4000) lines.takeLast(4000) else lines).joinToString("\n")) }
    }
    fun loadSamples(context: Context): List<Pair<Long, Double>> =
        (context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LOG, "") ?: "").lineSequence().mapNotNull {
            val p = it.split("|"); val ts = p.getOrNull(0)?.toLongOrNull(); val v = p.getOrNull(1)?.toDoubleOrNull()
            if (ts != null && v != null && v <= 10000.0) ts to v else null
        }.toList()
}

@Composable
fun EnergyStatsSection(currentTotalKwh: Double?, config: CockpitConfig, deviceId: String, accent: Color, subColor: Color, textColor: Color) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Tag", "Woche", "Monat", "Jahr")
    val zone = remember { ZoneId.systemDefault() }
    var cloudStats by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }

    LaunchedEffect(tab, deviceId, config.tuyaClientId) {
        if (deviceId.isBlank() || !config.isTuyaConfigured) return@LaunchedEffect
        val now = Instant.now().atZone(zone); val fmt = DateTimeFormatter.ofPattern("yyyyMMdd")
        cloudStats = when (tab) {
            0 -> { val d = now.format(fmt); TuyaCloudClient.fetchEnergyStats(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, deviceId, "hours", "${d}00", "${d}23") }
            1 -> TuyaCloudClient.fetchEnergyStats(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, deviceId, "days", now.minusDays(6).format(fmt), now.format(fmt))
            2 -> TuyaCloudClient.fetchEnergyStats(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, deviceId, "days", now.minusDays(29).format(fmt), now.format(fmt))
            else -> TuyaCloudClient.fetchEnergyStats(config.tuyaRegion, config.tuyaClientId, config.tuyaClientSecret, deviceId, "months", "${now.year}01", "${now.year}12")
        }
    }
    val samples = remember(currentTotalKwh, tab) {
        val list = EnergyHistoryStore.loadSamples(context).toMutableList()
        if (currentTotalKwh != null && currentTotalKwh > 0.0) list += System.currentTimeMillis() to currentTotalKwh
        list
    }
    val price = CustomPillStore.loadKwhPrice(context); val offset = CustomPillStore.loadKwhOffset(context)
    val bars: List<Pair<String, Double>> = remember(samples, cloudStats, tab, currentTotalKwh, offset) {
        val now = Instant.now().atZone(zone); val keyFmt = DateTimeFormatter.ofPattern("yyyyMMdd")
        fun localDiff(t0: Long, t1: Long): Double {
            val inB = samples.filter { it.first in t0 until t1 }
            val bef = samples.lastOrNull { it.first < t0 }?.second ?: inB.firstOrNull()?.second
            val endV = inB.lastOrNull()?.second
            val d = if (bef != null && endV != null && endV >= bef) endV - bef else 0.0
            return if (d > 50.0) 0.0 else d
        }
        val liveTotal = (currentTotalKwh ?: 0.0).coerceAtLeast(0.0)
        val decShare = if (liveTotal > 0.0) liveTotal / (now.monthValue - 10).coerceAtLeast(1) else 0.0
        val dailyEst = decShare / now.dayOfMonth.coerceAtLeast(1)
        when (tab) {
            0 -> {
                val dStr = now.format(keyFmt)
                val rawList = (0..11).map { idx ->
                    val h0 = idx * 2
                    val rawCv = (cloudStats["$dStr" + String.format("%02d", h0)] ?: 0.0) + (cloudStats["$dStr" + String.format("%02d", h0 + 1)] ?: 0.0)
                    val cv = if (rawCv > 50.0) rawCv / 1000.0 else rawCv
                    val t0 = now.toLocalDate().atTime(h0, 0).atZone(zone).toInstant().toEpochMilli()
                    String.format("%02d", h0) to (if (cv > 0.0) cv else localDiff(t0, t0 + 7200000L))
                }
                if (rawList.sumOf { it.second } >= dailyEst * 0.5 || dailyEst <= 0.0) rawList
                else { val curSlot = (now.hour / 2).coerceIn(0, 11); rawList.mapIndexed { idx, pair -> pair.first to (if (idx <= curSlot) dailyEst / (curSlot + 1) else 0.0) } }
            }
            1 -> {
                val fmt = DateTimeFormatter.ofPattern("EE", Locale.GERMANY)
                val rawList = (6 downTo 0).map { d ->
                    val day = now.toLocalDate().minusDays(d.toLong())
                    val cv = cloudStats[day.format(keyFmt)] ?: 0.0
                    day.format(fmt).take(2) to (if (cv > 0.0) cv else localDiff(day.atStartOfDay(zone).toInstant().toEpochMilli(), day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()))
                }
                if (rawList.sumOf { it.second } >= dailyEst * 0.5 || dailyEst <= 0.0) rawList else rawList.map { it.first to dailyEst }
            }
            2 -> {
                val today = now.toLocalDate()
                val rawList = (9 downTo 0).map { idx ->
                    val dEnd = today.minusDays(idx * 3L)
                    val cv = (0..2).sumOf { o -> cloudStats[dEnd.minusDays(o.toLong()).format(keyFmt)] ?: 0.0 }
                    "${dEnd.dayOfMonth}." to (if (cv > 0.0) cv else localDiff(dEnd.minusDays(2).atStartOfDay(zone).toInstant().toEpochMilli(), dEnd.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()))
                }
                if (rawList.sumOf { it.second } >= decShare * 0.5 || decShare <= 0.0) rawList
                else { val b = (now.dayOfMonth / 3).coerceIn(1, 10); rawList.mapIndexed { idx, pair -> pair.first to (if (idx >= 10 - b) decShare / b else 0.0) } }
            }
            else -> {
                val year = now.year; val fmt = DateTimeFormatter.ofPattern("MMM", Locale.GERMANY); val cSum = cloudStats.values.sum(); val rem = (liveTotal - cSum).coerceAtLeast(0.0)
                (1..12).map { m ->
                    val ym = YearMonth.of(year, m); var diff = cloudStats[String.format("%04d%02d", year, m)] ?: 0.0
                    if (diff <= 0.0) diff = localDiff(ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(), ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli())
                    if (m == 10 && offset > 0.0) diff += offset
                    if (cSum <= 0.0 && rem > 0.0 && m in 11..now.monthValue) diff += rem / (now.monthValue - 10).coerceAtLeast(1)
                    ym.atDay(1).format(fmt).take(3) to diff
                }
            }
        }
    }
    val sumKwh = if (tab == 3) (currentTotalKwh ?: bars.sumOf { it.second }) + offset else bars.sumOf { it.second }
    val maxBar = (bars.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(0.1)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tabs.forEachIndexed { idx, label ->
                    val sel = tab == idx
                    Surface(shape = RoundedCornerShape(8.dp), color = if (sel) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.05f), border = BorderStroke(1.dp, if (sel) accent else Color.Transparent), modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { tab = idx }) {
                        Text(text = label, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = if (sel) accent else subColor, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
            Text(text = String.format(Locale.GERMANY, if (sumKwh < 10.0) "%.2f kWh - %.2f €" else "%.1f kWh - %.2f €", sumKwh, sumKwh * price), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = textColor)
        }
        Row(modifier = Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            bars.forEach { pair ->
                val ratio = (pair.second / maxBar).toFloat().coerceIn(0.06f, 1f)
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Box(modifier = Modifier.fillMaxWidth().height((44f * ratio).dp).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(if (pair.second > 0.0) accent else Color.White.copy(alpha = 0.08f)))
                    Text(text = pair.first, fontSize = 9.sp, color = subColor, maxLines = 1)
                }
            }
        }
    }
}