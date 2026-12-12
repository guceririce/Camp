package de.pr.camp

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import kotlin.math.*

data class Solid(
    val name: String,
    val x: Float, val y: Float, val z: Float,
    val w: Float, val h: Float, val d: Float,
    val color: Color,
    val isGround: Boolean = false,
    val label: String? = null,
    val movable: Boolean = false,
    val kind: String = "box"
)

data class Hotspot(val id: String, val label: String, val x: Float, val y: Float, val z: Float, val isOn: Boolean)

object CampEditorStore {
    private const val PREFS = "camp_3d_v5"
    fun load(context: Context): List<Solid> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return campSolids().map { s ->
            if (!s.movable) s else s.copy(
                x = prefs.getFloat(s.name + "_x", s.x),
                z = prefs.getFloat(s.name + "_z", s.z),
                w = prefs.getFloat(s.name + "_w", s.w),
                d = prefs.getFloat(s.name + "_d", s.d)
            )
        }
    }
    fun save(context: Context, list: List<Solid>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit(commit = true) {
            list.filter { it.movable }.forEach { s ->
                putFloat(s.name + "_x", s.x)
                putFloat(s.name + "_z", s.z)
                putFloat(s.name + "_w", s.w)
                putFloat(s.name + "_d", s.d)
            }
        }
    }
    fun reset(context: Context): List<Solid> {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit(commit = true) { clear() }
        return campSolids()
    }
}
fun campSolids(): List<Solid> = listOf(
    Solid("Rasen", 0f, -0.06f, 0f, 13.2f, 0.06f, 10.2f, Color(0xFF162B20), isGround = true),
    Solid("ZaunHinten", 0f, 0f, -5.0f, 13.2f, 1.1f, 0.12f, Color(0xFF6B4423)),
    Solid("ZaunLinks", -6.55f, 0f, 0f, 0.12f, 1.1f, 10.0f, Color(0xFF6B4423)),
    Solid("ZaunRechts", 6.55f, 0f, 0f, 0.12f, 1.1f, 10.0f, Color(0xFF6B4423)),
    Solid("ZaunVorne", 0f, 0f, 5.0f, 13.2f, 0.95f, 0.12f, Color(0xFF6B4423)),
    Solid("Plattenweg", 5.55f, 0f, 0.2f, 1.1f, 0.04f, 8.0f, Color(0xFF475569), isGround = true, label = "Weg", movable = true),
    Solid("Schuppen", -4.9f, 0f, -3.4f, 2.5f, 1.95f, 2.2f, Color(0xFF1E6B52), label = "Schuppen", movable = true),
    Solid("SchuppenTuer", -4.9f, 0f, -2.22f, 0.95f, 1.80f, 0.14f, Color(0xFFE2E8F0), label = "Tür", movable = true),
    Solid("Moebelbox", -4.9f, 0f, -0.4f, 1.50f, 1.00f, 0.85f, Color(0xFF8B5E34), label = "Möbelbox", movable = true),
    Solid("Wowa", -0.3f, 0.15f, -3.4f, 5.8f, 1.95f, 2.3f, Color(0xFFE7DFC8), label = "Wowa", movable = true),
    Solid("Vorzelt", -0.3f, 0.05f, -0.95f, 5.8f, 1.85f, 2.6f, Color(0xFF3B4D6B), label = "Vorzelt", movable = true),
    Solid("Pavillon", 4.9f, 0.05f, 2.0f, 3.0f, 2.10f, 3.0f, Color(0xFFD6C7B2), label = "Pavillon 3x3", movable = true),
    Solid("Waschbecken", 2.1f, 0.10f, 0.8f, 1.50f, 0.88f, 0.60f, Color(0xFF94A3B8), label = "Waschbecken", movable = true),
    Solid("Kirschbaum4m", -5.5f, 0f, -4.2f, 1.4f, 4.0f, 1.4f, Color(0xFF15803D), movable = true, kind = "tree"),
    Solid("Kirschbaum2m", 5.6f, 0f, -4.3f, 1.0f, 2.0f, 1.0f, Color(0xFF16A34A), movable = true, kind = "tree"),
    Solid("Hecke1", -3.2f, 0f, -4.6f, 0.30f, 1.5f, 0.30f, Color(0xFF166534), movable = true, kind = "hedge"),
    Solid("Hecke2", -2.5f, 0f, -4.6f, 0.30f, 1.5f, 0.30f, Color(0xFF166534), movable = true, kind = "hedge"),
    Solid("Hecke3", -1.8f, 0f, -4.6f, 0.30f, 1.5f, 0.30f, Color(0xFF166534), movable = true, kind = "hedge"),
    Solid("Hecke4", -1.1f, 0f, -4.6f, 0.30f, 1.5f, 0.30f, Color(0xFF166534), movable = true, kind = "hedge"),
    Solid("Hecke5", -0.4f, 0f, -4.6f, 0.30f, 1.5f, 0.30f, Color(0xFF166534), movable = true, kind = "hedge"),
    Solid("Hecke6", 0.3f, 0f, -4.6f, 0.30f, 1.5f, 0.30f, Color(0xFF166534), movable = true, kind = "hedge")
)

fun campHotspots(heidenfeldOn: Boolean, innerLightOn: Boolean, outerLightOn: Boolean): List<Hotspot> = emptyList()
@Composable
fun Site3DView(
    solids: List<Solid>,
    hotspots: List<Hotspot>,
    onHotspotTap: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var items by remember { mutableStateOf(CampEditorStore.load(context)) }
    var editMode by remember { mutableStateOf(true) }
    var selectedName by remember { mutableStateOf<String?>("Wowa") }
    var yaw by remember { mutableFloatStateOf(0.0f) }
    var pitch by remember { mutableFloatStateOf(0.68f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    val measurer = rememberTextMeasurer()
    val blueAccent = Color(0xFF38BDF8)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = RoundedCornerShape(10.dp), color = if (editMode) blueAccent.copy(alpha = 0.25f) else Color(0xFF1E293B), border = BorderStroke(1.dp, if (editMode) blueAccent else Color(0xFF334155)), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { editMode = true }) {
                    Text("Schieben (2D)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                }
                Surface(shape = RoundedCornerShape(10.dp), color = if (!editMode) blueAccent.copy(alpha = 0.25f) else Color(0xFF1E293B), border = BorderStroke(1.dp, if (!editMode) blueAccent else Color(0xFF334155)), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { editMode = false }) {
                    Text("3D Ansicht", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF1E293B), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { items = CampEditorStore.reset(context) }) {
                    Text("Reset", fontSize = 11.sp, color = Color(0xFF94A3B8), modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp))
                }
                if (!editMode) {
                    Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF1E293B), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { yaw = 0.0f; pitch = 0.68f; zoom = 1.0f }) {
                        Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Zentrieren", tint = blueAccent, modifier = Modifier.padding(6.dp).size(18.dp))
                    }
                }
            }
        }

        val selItem = items.firstOrNull { it.name == selectedName && it.movable }
        if (editMode && selItem != null) {
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF131C2E)).padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Aktiv: ${selItem.label ?: selItem.name}", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = blueAccent)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF1E293B), modifier = Modifier.clickable {
                        items = items.map { if (it.name == selItem.name) it.copy(w = it.d, d = it.w) else it }
                        CampEditorStore.save(context, items)
                    }) { Text("↻ 90°", fontSize = 11.sp, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF1E293B), modifier = Modifier.clickable {
                        items = items.map { if (it.name == selItem.name) it.copy(w = (it.w + 0.2f).coerceAtMost(8f), d = (it.d + 0.2f).coerceAtMost(8f)) else it }
                        CampEditorStore.save(context, items)
                    }) { Text("+", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)) }
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF1E293B), modifier = Modifier.clickable {
                        items = items.map { if (it.name == selItem.name) it.copy(w = (it.w - 0.2f).coerceAtLeast(0.2f), d = (it.d - 0.2f).coerceAtLeast(0.2f)) else it }
                        CampEditorStore.save(context, items)
                    }) { Text("−", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)) }
                }
            }
        }
        Canvas(
            modifier = Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF0A101D)).border(1.dp, Color(0xFF1E293B), RoundedCornerShape(18.dp))
                .pointerInput(editMode) {
                    detectTapGestures { tap ->
                        if (!editMode) return@detectTapGestures
                        val sc = min(size.width, size.height) / 14.5f
                        val wx = (tap.x - size.width / 2f) / sc
                        val wz = (tap.y - size.height / 2f) / sc
                        val hit = items.lastOrNull { it.movable && wx in (it.x - max(it.w / 2f, 0.35f))..(it.x + max(it.w / 2f, 0.35f)) && wz in (it.z - max(it.d / 2f, 0.35f))..(it.z + max(it.d / 2f, 0.35f)) }
                        if (hit != null) selectedName = hit.name
                    }
                }
                .pointerInput(editMode, selectedName) {
                    detectDragGestures(
                        onDragStart = { start ->
                            if (editMode) {
                                val sc = min(size.width, size.height) / 14.5f
                                val wx = (start.x - size.width / 2f) / sc
                                val wz = (start.y - size.height / 2f) / sc
                                val hit = items.lastOrNull { it.movable && wx in (it.x - max(it.w / 2f, 0.35f))..(it.x + max(it.w / 2f, 0.35f)) && wz in (it.z - max(it.d / 2f, 0.35f))..(it.z + max(it.d / 2f, 0.35f)) }
                                if (hit != null) selectedName = hit.name
                            }
                        },
                        onDrag = { _, drag ->
                            if (editMode) {
                                val sc = min(size.width, size.height) / 14.5f
                                val cur = selectedName ?: return@detectDragGestures
                                items = items.map {
                                    if (it.name == cur && it.movable) it.copy(x = (it.x + drag.x / sc).coerceIn(-6.2f, 6.2f), z = (it.z + drag.y / sc).coerceIn(-4.7f, 4.7f)) else it
                                }
                                CampEditorStore.save(context, items)
                            } else {
                                yaw -= drag.x * 0.008f; pitch = (pitch + drag.y * 0.006f).coerceIn(0.25f, 1.35f)
                            }
                        }
                    )
                }
        ) {
            val cy = cos(yaw); val sy = sin(yaw); val sp = sin(pitch); val cp = cos(pitch)
            val sc = min(size.width, size.height) / 14.5f * (if (editMode) 1.0f else zoom)
            fun proj(x: Float, y: Float, z: Float): Pair<Offset, Float> {
                if (editMode) return Offset(size.width / 2f + x * sc, size.height / 2f + z * sc) to z
                val xr = x * cy - z * sy; val zr = x * sy + z * cy
                return Offset(size.width / 2f + xr * sc, size.height * 0.54f + (zr * sp - y * cp) * sc) to (zr * cp + y * sp)
            }
            fun shade(c: Color, f: Float): Color = Color((c.red * f).coerceIn(0f, 1f), (c.green * f).coerceIn(0f, 1f), (c.blue * f).coerceIn(0f, 1f), c.alpha)
            val faceDefs = listOf(listOf(4, 5, 6, 7) to 1.0f, listOf(3, 2, 6, 7) to 0.82f, listOf(0, 1, 5, 4) to 0.75f, listOf(1, 2, 6, 5) to 0.66f, listOf(0, 3, 7, 4) to 0.66f)
            fun drawBox3D(x: Float, y: Float, z: Float, w: Float, h: Float, d: Float, col: Color, highlight: Boolean) {
                val x0 = x - w / 2f; val x1 = x + w / 2f; val y0 = y; val y1 = y + h; val z0 = z - d / 2f; val z1 = z + d / 2f
                val pts = listOf(proj(x0, y0, z0).first, proj(x1, y0, z0).first, proj(x1, y0, z1).first, proj(x0, y0, z1).first, proj(x0, y1, z0).first, proj(x1, y1, z0).first, proj(x1, y1, z1).first, proj(x0, y1, z1).first)
                if (editMode) {
                    val p = Path().apply { moveTo(pts[4].x, pts[4].y); lineTo(pts[5].x, pts[5].y); lineTo(pts[6].x, pts[6].y); lineTo(pts[7].x, pts[7].y); close() }
                    drawPath(p, col); drawPath(p, if (highlight) blueAccent else Color(0x88000000), style = Stroke(width = if (highlight) 3f else 1.2f))
                } else {
                    faceDefs.forEach { (idxList, factor) ->
                        val path = Path().apply { idxList.forEachIndexed { k, idx -> if (k == 0) moveTo(pts[idx].x, pts[idx].y) else lineTo(pts[idx].x, pts[idx].y) }; close() }
                        drawPath(path, shade(col, factor)); drawPath(path, Color(0x55000000), style = Stroke(width = 1.1f))
                    }
                }
            }
            val ordered = items.sortedBy { if (it.isGround) -1000f else if (editMode) it.y else proj(it.x, it.y + it.h / 2f, it.z).second }
            ordered.forEach { b ->
                val isSel = editMode && b.name == selectedName
                if (b.kind == "tree") {
                    val trunkTop = proj(b.x, b.h * 0.48f, b.z).first; val trunkBot = proj(b.x, 0f, b.z).first
                    drawLine(Color(0xFF5C3A21), start = trunkBot, end = trunkTop, strokeWidth = (b.w * 7f).coerceIn(6f, 16f))
                    val rBase = (b.w * sc * 0.56f).coerceAtLeast(16f)
                    drawCircle(Color(0xFF14532D), radius = rBase, center = Offset(trunkTop.x, trunkTop.y + 4f))
                    drawCircle(b.color, radius = rBase * 0.92f, center = trunkTop)
                    drawCircle(Color(0xFF22C55E), radius = rBase * 0.62f, center = Offset(trunkTop.x - rBase * 0.18f, trunkTop.y - rBase * 0.18f))
                    drawCircle(Color(0xFFEF4444), radius = 3.2f, center = Offset(trunkTop.x - rBase * 0.35f, trunkTop.y + rBase * 0.12f))
                    drawCircle(Color(0xFFEF4444), radius = 3.2f, center = Offset(trunkTop.x + rBase * 0.28f, trunkTop.y - rBase * 0.08f))
                    if (isSel) drawCircle(blueAccent, radius = rBase + 3f, center = trunkTop, style = Stroke(width = 2.5f))
                } else if (b.kind == "hedge") {
                    val hp = proj(b.x, b.h * 0.5f, b.z).first; val hr = (b.w * sc * 0.65f).coerceAtLeast(9f)
                    drawCircle(Color(0xFF14532D), radius = hr, center = Offset(hp.x, hp.y + 2f))
                    drawCircle(Color(0xFF16A34A), radius = hr * 0.85f, center = Offset(hp.x - 1.5f, hp.y - 1.5f))
                    if (isSel) drawCircle(blueAccent, radius = hr + 2.5f, center = hp, style = Stroke(width = 2.2f))
                } else {
                    drawBox3D(b.x, b.y, b.z, b.w, b.h, b.d, b.color, isSel)
                }
                b.label?.let { lbl ->
                    val lp = proj(b.x, b.y + b.h + 0.1f, b.z).first
                    drawText(textMeasurer = measurer, text = lbl, topLeft = Offset(lp.x - 16f, lp.y - 8f), style = TextStyle(color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}