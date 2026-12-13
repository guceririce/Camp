package de.pr.camp

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import kotlin.math.*

data class Solid(
    val name: String,
    val title: String,
    val x: Float, val y: Float, val z: Float,
    val w: Float, val h: Float, val d: Float,
    val color: Color,
    val isGround: Boolean = false,
    val isRoof: Boolean = false,
    val movable: Boolean = true,
    val kind: String = "box", val rot: Int = 0
)

data class Hotspot(val id: String, val label: String, val x: Float, val y: Float, val z: Float, val isOn: Boolean)

object CampEditorStore {
    private const val PREFS = "camp_st_map_v5"
    private const val KEY = "items_json"

    fun load(context: Context): List<Solid> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return campSolids()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Solid(
                    name = o.getString("name"),
                    title = o.getString("title"),
                    x = o.getDouble("x").toFloat(),
                    y = o.getDouble("y").toFloat(),
                    z = o.getDouble("z").toFloat(),
                    w = o.getDouble("w").toFloat(),
                    h = o.getDouble("h").toFloat(),
                    d = o.getDouble("d").toFloat(),
                    color = Color(o.getLong("color").toULong()),
                    isGround = o.optBoolean("isGround", false),
                    isRoof = o.optBoolean("isRoof", false),
                    movable = o.optBoolean("movable", true),
                    kind = o.optString("kind", "box")
                )
            }
        }.getOrElse { campSolids() }
    }

    fun save(context: Context, list: List<Solid>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject()
                    .put("name", s.name).put("title", s.title)
                    .put("x", s.x.toDouble()).put("y", s.y.toDouble()).put("z", s.z.toDouble())
                    .put("w", s.w.toDouble()).put("h", s.h.toDouble()).put("d", s.d.toDouble())
                    .put("color", s.color.value.toLong())
                    .put("isGround", s.isGround).put("isRoof", s.isRoof)
                    .put("movable", s.movable).put("kind", s.kind)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit(commit = true) { putString(KEY, arr.toString()) }
    }

    fun reset(context: Context): List<Solid> {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit(commit = true) { clear() }
        return campSolids()
    }
}

fun campSolids(): List<Solid> = listOf(
    Solid("Parzelle", "Parzelle (80 m²)", 0f, -0.04f, 0f, 10.0f, 0.04f, 8.0f, Color(0xFF12212E), isGround = true, movable = true),
    Solid("ZaunHinten", "Holzzaun", 0f, 0f, -4.0f, 10.0f, 1.00f, 0.10f, Color(0xFF6B4423), movable = false),
    Solid("ZaunLinks", "Holzzaun", -5.0f, 0f, 0f, 0.10f, 1.00f, 8.0f, Color(0xFF6B4423), movable = false),
    Solid("ZaunRechts", "Holzzaun", 5.0f, 0f, 0f, 0.10f, 1.00f, 8.0f, Color(0xFF6B4423), movable = false),
    Solid("ZaunVorne", "Holzzaun", 0f, 0f, 4.0f, 10.0f, 1.00f, 0.10f, Color(0xFF6B4423), movable = false),
    Solid("Holzzauntuer", "Holzzauntür", 5.00f, 0f, -2.80f, 0.16f, 0.90f, 1.00f, Color(0xFFD97706), movable = true, kind = "box"),
    Solid("WowaHaupt", "Wohnwagen Wohnraum", -1.90f, 0.15f, -2.55f, 3.20f, 1.95f, 1.95f, Color(0xFFE7DFC8), kind = "wowa"),
    Solid("WowaUmkleide", "Wowa Umkleidezimmer", 0.40f, 0.15f, -2.55f, 1.40f, 1.95f, 1.95f, Color(0xFFD6C7A8), kind = "umkleide"),
    Solid("VorzeltWohn", "Vorzelt Wohnecke", -1.50f, 0.02f, -0.40f, 4.00f, 2.10f, 2.30f, Color(0xFF64748B), kind = "vorzelt"),
    Solid("VorzeltKueche", "Vorzelt Küchenzeile", 1.50f, 0.02f, -0.40f, 2.00f, 1.70f, 2.30f, Color(0xFF475569), kind = "vorzelt"),
    Solid("Ueberdachung", "Überdachung (6×4 m)", -0.50f, 2.25f, -1.55f, 6.00f, 0.28f, 4.00f, Color(0xFFCBD5E1), isRoof = true, kind = "gable_roof"),
    Solid("Pavillon", "Pavillon (3×3 m)", -3.31f, 0.02f, 3.05f, 3.00f, 2.20f, 3.00f, Color(0xFFB8A9AD), kind = "pavillon"),
    Solid("Schuppen", "Geräteschuppen", 3.84f, 0f, -3.15f, 2.10f, 2.20f, 1.90f, Color(0xFF1E6B52), kind = "schuppen", rot = 3),
    Solid("Geraetebox", "Gerätebox", -1.65f, 0f, 2.40f, 1.40f, 1.10f, 0.80f, Color(0xFFD6CEB2), kind = "box_lid"),
    Solid("Waschbecken", "Waschbecken-Platte", 0.30f, 0.02f, 2.85f, 1.20f, 0.88f, 0.70f, Color(0xFF94A3B8), kind = "sink"),
    Solid("Kirschbaum4m", "Kirschbaum (4 m)", 2.20f, 0f, 2.75f, 1.35f, 4.00f, 1.35f, Color(0xFF15803D), kind = "tree"),
    Solid("Kirschbaum2m", "Kirschbaum (2 m)", -4.35f, 0f, 0.55f, 0.95f, 2.00f, 0.95f, Color(0xFF16A34A), kind = "tree"),
    Solid("Hecke1", "Hecke 1", -4.65f, 0f, -3.2f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge"),
    Solid("Hecke2", "Hecke 2", -4.65f, 0f, -2.5f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge"),
    Solid("Hecke3", "Hecke 3", -4.65f, 0f, -1.8f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge"),
    Solid("Hecke4", "Hecke 4", -4.65f, 0f, -1.1f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge"),
    Solid("Hecke5", "Hecke 5", -4.65f, 0f, -0.4f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge"),
    Solid("Hecke6", "Hecke 6", -4.65f, 0f, 0.3f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge")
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
    var editMode by remember { mutableStateOf(false) }
    var topDown2D by remember { mutableStateOf(false) }
    var showRoofs by remember { mutableStateOf(true) }
    var selectedName by remember { mutableStateOf<String?>(null) }
    var showAddCatalog by remember { mutableStateOf(false) }
    var dragMode by remember { mutableStateOf("move") }
    val currentItems by rememberUpdatedState(items)
    val currentSelected by rememberUpdatedState(selectedName)
    var yaw by remember { mutableFloatStateOf(-0.45f) }
    var pitch by remember { mutableFloatStateOf(0.64f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }

    val blueAccent = Color(0xFF38BDF8)
    val glassBg = Color(0xCC0F172A)
    val glassBorder = Color(0x33FFFFFF)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(370.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF0A101B))
                .border(1.dp, glassBorder, RoundedCornerShape(22.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(editMode, topDown2D, yaw, pitch, zoom, items, showRoofs) {
                        detectTapGestures { tap ->
                            val isFlat = editMode || topDown2D
                            val cy = cos(yaw); val sy = sin(yaw); val sp = sin(pitch); val cp = cos(pitch)
                            val sc = min(size.width, size.height) / 11.5f * (if (editMode) 1.0f else zoom)
                            fun projPt(x: Float, y: Float, z: Float): Offset {
                                if (isFlat) return Offset(size.width / 2f + x * sc, size.height / 2f + z * sc)
                                val xr = x * cy - z * sy; val zr = x * sy + z * cy
                                return Offset(size.width / 2f + xr * sc, size.height * 0.54f + (zr * sp - y * cp) * sc)
                            }
                            val candidates = items.filter { it.movable && (showRoofs || !it.isRoof) }
                            if (isFlat) {
                                val wx = (tap.x - size.width / 2f) / sc
                                val wz = (tap.y - size.height / 2f) / sc
                                val hit = candidates.lastOrNull {
                                    !it.isGround &&
                                    wx in (it.x - max(it.w / 2f, 0.35f))..(it.x + max(it.w / 2f, 0.35f)) &&
                                    wz in (it.z - max(it.d / 2f, 0.35f))..(it.z + max(it.d / 2f, 0.35f))
                                } ?: candidates.firstOrNull { it.isGround }
                                selectedName = hit?.name
                            } else {
                                val hit = candidates.filterNot { it.isGround }.minByOrNull {
                                    (projPt(it.x, it.y + it.h * 0.5f, it.z) - tap).getDistance()
                                }
                                val dist = hit?.let { (projPt(it.x, it.y + it.h * 0.5f, it.z) - tap).getDistance() } ?: 999f
                                selectedName = if (dist < 65f) hit?.name else null
                            }
                        }
                    }
                    .pointerInput(editMode, topDown2D) {
                        detectDragGestures(
                            onDragStart = { start ->
                                if (!editMode) return@detectDragGestures
                                val sc = min(size.width, size.height) / 11.5f
                                val wx = (start.x - size.width / 2f) / sc
                                val wz = (start.y - size.height / 2f) / sc
                                val sel = currentItems.firstOrNull { it.name == currentSelected && it.movable }
                                if (sel != null) {
                                    val rightHandle = Offset(size.width / 2f + (sel.x + sel.w / 2f) * sc + 22f, size.height / 2f + sel.z * sc)
                                    val bottomHandle = Offset(size.width / 2f + sel.x * sc, size.height / 2f + (sel.z + sel.d / 2f) * sc + 22f)
                                    dragMode = when {
                                        (rightHandle - start).getDistance() < 24f -> "resize_w"
                                        (bottomHandle - start).getDistance() < 24f -> "resize_d"
                                        else -> "move"
                                    }
                                    if (dragMode != "move") return@detectDragGestures
                                }
                                val hit = currentItems.lastOrNull {
                                    it.movable && !it.isGround &&
                                    wx in (it.x - max(it.w / 2f, 0.35f))..(it.x + max(it.w / 2f, 0.35f)) &&
                                    wz in (it.z - max(it.d / 2f, 0.35f))..(it.z + max(it.d / 2f, 0.35f))
                                }
                                if (hit != null) { selectedName = hit.name; dragMode = "move" }
                            },
                            onDrag = { _, drag ->
                                if (editMode) {
                                    val sc = min(size.width, size.height) / 11.5f
                                    val cur = currentSelected ?: return@detectDragGestures
                                    items = currentItems.map {
                                        if (it.name != cur || !it.movable) it else when (dragMode) {
                                            "resize_w" -> it.copy(w = (it.w + (drag.x / sc) * 2f).coerceIn(0.25f, 12f))
                                            "resize_d" -> it.copy(d = (it.d + (drag.y / sc) * 2f).coerceIn(0.25f, 12f))
                                            else -> {
                                                val maxX = if (it.kind == "tree") 5.5f else (5.0f - it.w / 2f).coerceAtLeast(0f)
                                                val maxZ = if (it.kind == "tree") 4.5f else (4.0f - it.d / 2f).coerceAtLeast(0f)
                                                it.copy(x = (it.x + drag.x / sc).coerceIn(-maxX, maxX), z = (it.z + drag.y / sc).coerceIn(-maxZ, maxZ))
                                            }
                                        }
                                    }
                                    CampEditorStore.save(context, items)
                                } else if (!topDown2D) {
                                    yaw -= drag.x * 0.007f
                                    pitch = (pitch + drag.y * 0.005f).coerceIn(0.28f, 1.32f)
                                }
                            }
                        )
                    }
            ) {
                val isFlat = editMode || topDown2D
                val cy = cos(yaw); val sy = sin(yaw); val sp = sin(pitch); val cp = cos(pitch)
                val sc = min(size.width, size.height) / 11.5f * (if (editMode) 1.0f else zoom)

                fun proj(x: Float, y: Float, z: Float): Pair<Offset, Float> {
                    if (isFlat) return Offset(size.width / 2f + x * sc, size.height / 2f + z * sc) to z
                    val xr = x * cy - z * sy; val zr = x * sy + z * cy
                    return Offset(size.width / 2f + xr * sc, size.height * 0.54f + (zr * sp - y * cp) * sc) to (zr * cp + y * sp)
                }

                if (editMode) {
                    val gridCol = Color(0x1838BDF8)
                    for (gx in -5..5) drawLine(gridCol, proj(gx.toFloat(), 0f, -4.5f).first, proj(gx.toFloat(), 0f, 4.5f).first, strokeWidth = 1f)
                    for (gz in -4..4) drawLine(gridCol, proj(-5.5f, 0f, gz.toFloat()).first, proj(5.5f, 0f, gz.toFloat()).first, strokeWidth = 1f)
                }

                fun shade(c: Color, f: Float, alpha: Float): Color =
                    Color((c.red * f).coerceIn(0f, 1f), (c.green * f).coerceIn(0f, 1f), (c.blue * f).coerceIn(0f, 1f), alpha)
                val faceDefs = listOf(listOf(4, 5, 6, 7) to 1.0f, listOf(3, 2, 6, 7) to 0.84f, listOf(0, 1, 5, 4) to 0.78f, listOf(1, 2, 6, 5) to 0.68f, listOf(0, 3, 7, 4) to 0.68f)

                fun drawGlassBox(x: Float, y: Float, z: Float, w: Float, h: Float, d: Float, col: Color, alpha: Float, highlight: Boolean) {
                    val x0 = x - w / 2f; val x1 = x + w / 2f; val y0 = y; val y1 = y + h; val z0 = z - d / 2f; val z1 = z + d / 2f
                    val pts = listOf(proj(x0, y0, z0).first, proj(x1, y0, z0).first, proj(x1, y0, z1).first, proj(x0, y0, z1).first, proj(x0, y1, z0).first, proj(x1, y1, z0).first, proj(x1, y1, z1).first, proj(x0, y1, z1).first)
                    if (isFlat) {
                        val p = Path().apply { moveTo(pts[4].x, pts[4].y); lineTo(pts[5].x, pts[5].y); lineTo(pts[6].x, pts[6].y); lineTo(pts[7].x, pts[7].y); close() }
                        drawPath(p, col.copy(alpha = alpha))
                        drawPath(p, if (highlight) blueAccent else Color(0x44FFFFFF), style = Stroke(width = if (highlight) 2.5f else 1f))
                    } else {
                        faceDefs.forEach { (idxList, factor) ->
                            val path = Path().apply { idxList.forEachIndexed { k, idx -> if (k == 0) moveTo(pts[idx].x, pts[idx].y) else lineTo(pts[idx].x, pts[idx].y) }; close() }
                            drawPath(path, shade(col, factor, alpha))
                            drawPath(path, if (highlight) blueAccent.copy(alpha = 0.85f) else Color(0x33FFFFFF), style = Stroke(width = if (highlight) 1.8f else 0.85f))
                        }
                    }
                }

                fun drawPyramidRoof(x: Float, yBase: Float, z: Float, w: Float, peakH: Float, d: Float, col: Color, alpha: Float, highlight: Boolean) {
                    val x0 = x - w / 2f; val x1 = x + w / 2f; val z0 = z - d / 2f; val z1 = z + d / 2f
                    val p0 = proj(x0, yBase, z0).first; val p1 = proj(x1, yBase, z0).first
                    val p2 = proj(x1, yBase, z1).first; val p3 = proj(x0, yBase, z1).first
                    val apex = proj(x, yBase + peakH, z).first
                    if (isFlat) {
                        val p = Path().apply { moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close() }
                        drawPath(p, col.copy(alpha = alpha))
                        drawLine(Color(0x66FFFFFF), p0, apex, 1.2f); drawLine(Color(0x66FFFFFF), p1, apex, 1.2f)
                        drawLine(Color(0x66FFFFFF), p2, apex, 1.2f); drawLine(Color(0x66FFFFFF), p3, apex, 1.2f)
                        return
                    }
                    listOf(Triple(p0, p1, 0.78f), Triple(p1, p2, 0.70f), Triple(p2, p3, 0.94f), Triple(p3, p0, 0.84f)).forEach { (a, bPt, f) ->
                        val tri = Path().apply { moveTo(a.x, a.y); lineTo(bPt.x, bPt.y); lineTo(apex.x, apex.y); close() }
                        drawPath(tri, shade(col, f, alpha))
                        drawPath(tri, if (highlight) blueAccent else Color(0x44FFFFFF), style = Stroke(width = 1.1f))
                    }
                }

                fun drawGableRoof(x: Float, yBase: Float, z: Float, w: Float, ridgeH: Float, d: Float, col: Color, alpha: Float, highlight: Boolean) {
                    val x0 = x - w / 2f; val x1 = x + w / 2f; val z0 = z - d / 2f; val z1 = z + d / 2f
                    val xRidge = x0 + w * 0.25f
                    val p0 = proj(x0, yBase, z0).first; val p1 = proj(x1, yBase, z0).first
                    val p2 = proj(x1, yBase, z1).first; val p3 = proj(x0, yBase, z1).first
                    val rBack = proj(xRidge, yBase + ridgeH, z0).first; val rFront = proj(xRidge, yBase + ridgeH, z1).first
                    if (isFlat) {
                        val p = Path().apply { moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close() }
                        drawPath(p, col.copy(alpha = alpha))
                        drawLine(Color(0x88FFFFFF), rBack, rFront, 1.8f)
                        return
                    }
                    val leftSlope = Path().apply { moveTo(p0.x, p0.y); lineTo(p3.x, p3.y); lineTo(rFront.x, rFront.y); lineTo(rBack.x, rBack.y); close() }
                    val rightSlope = Path().apply { moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(rFront.x, rFront.y); lineTo(rBack.x, rBack.y); close() }
                    val backGable = Path().apply { moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(rBack.x, rBack.y); close() }
                    val frontGable = Path().apply { moveTo(p3.x, p3.y); lineTo(p2.x, p2.y); lineTo(rFront.x, rFront.y); close() }
                    listOf(leftSlope to 0.76f, rightSlope to 0.94f, backGable to 0.80f, frontGable to 0.98f).forEach { (path, f) ->
                        drawPath(path, shade(col, f, alpha))
                        drawPath(path, if (highlight) blueAccent else Color(0x44FFFFFF), style = Stroke(width = 1.1f))
                    }
                    listOf(x0 + 0.15f to z1 - 0.15f, xRidge to z1 - 0.15f, x1 - 0.25f to z1 - 0.15f, x0 + 0.15f to z0 + 0.15f, x1 - 0.25f to z0 + 0.15f).forEach { (px, pz) ->
                        drawGlassBox(px, 0f, pz, 0.10f, yBase, 0.10f, Color(0xFF5C3A21), 0.95f, false)
                    }
                }

                val visible = items.filter { showRoofs || !it.isRoof }
                    .sortedBy { if (it.isGround) -1000f else if (isFlat) it.y else proj(it.x, it.y + it.h / 2f, it.z).second }

visible.forEach { b ->
val isSel = b.name == selectedName
val al = if (b.isGround) 0.92f else if (b.isRoof) 0.55f else 0.78f
when (b.kind) {
"tree" -> {
val top = proj(b.x, b.h * 0.48f, b.z).first; val bot = proj(b.x, 0f, b.z).first
drawLine(Color(0xFF78350F), bot, top, strokeWidth = (b.w * 6f).coerceIn(5f, 13f))
val r = (b.w * sc * 0.55f).coerceAtLeast(14f)
drawCircle(Color(0xFF14532D).copy(alpha = 0.85f), radius = r, center = Offset(top.x, top.y + 3f))
drawCircle(b.color.copy(alpha = 0.80f), radius = r * 0.88f, center = top)
drawCircle(Color(0xFFEF4444), radius = 3f, center = Offset(top.x - r * 0.3f, top.y + r * 0.1f))
drawCircle(Color(0xFFEF4444), radius = 3f, center = Offset(top.x + r * 0.25f, top.y - r * 0.1f))
if (isSel) drawCircle(blueAccent, radius = r + 3f, center = top, style = Stroke(width = 2.4f))
}
"hedge" -> {
val hp = proj(b.x, b.h * 0.5f, b.z).first; val hr = (b.w * sc * 0.65f).coerceAtLeast(8f)
drawCircle(Color(0xFF14532D).copy(alpha = 0.85f), radius = hr, center = Offset(hp.x, hp.y + 2f))
drawCircle(Color(0xFF16A34A).copy(alpha = 0.80f), radius = hr * 0.82f, center = Offset(hp.x - 1f, hp.y - 1f))
if (isSel) drawCircle(blueAccent, radius = hr + 2.2f, center = hp, style = Stroke(width = 2f))
}
"wowa" -> {
drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, b.color, al, isSel)
if (!isFlat) drawGlassBox(b.x, b.y + 0.68f, b.z, b.w + 0.04f, 0.22f, b.d + 0.04f, Color(0xFFB91C1C), 0.85f, false)
}
"umkleide" -> {
drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, b.color, al, isSel)
if (!isFlat) drawGlassBox(b.x - b.w * 0.48f, b.y + 0.1f, b.z, 0.08f, b.h * 0.88f, b.d * 0.72f, Color(0xFFB45309), 0.90f, false)
}
"schuppen" -> {
                            drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, b.color, al, isSel)
                            val frameCol = Color(0xFFE2E8F0)
                            val doorCol = Color(0xFF0F172A)
                            when (b.rot % 4) {
                                0 -> {
                                    drawGlassBox(b.x, b.y + 0.04f, b.z + b.d * 0.49f, b.w * 0.62f, b.h * 0.88f, 0.06f, frameCol, 0.95f, false)
                                    drawGlassBox(b.x, b.y + 0.04f, b.z + b.d * 0.50f, b.w * 0.52f, b.h * 0.82f, 0.06f, doorCol, 0.95f, false)
                                }
                                1 -> {
                                    drawGlassBox(b.x + b.w * 0.49f, b.y + 0.04f, b.z, 0.06f, b.h * 0.88f, b.d * 0.62f, frameCol, 0.95f, false)
                                    drawGlassBox(b.x + b.w * 0.50f, b.y + 0.04f, b.z, 0.06f, b.h * 0.82f, b.d * 0.52f, doorCol, 0.95f, false)
                                }
                                2 -> {
                                    drawGlassBox(b.x, b.y + 0.04f, b.z - b.d * 0.49f, b.w * 0.62f, b.h * 0.88f, 0.06f, frameCol, 0.95f, false)
                                    drawGlassBox(b.x, b.y + 0.04f, b.z - b.d * 0.50f, b.w * 0.52f, b.h * 0.82f, 0.06f, doorCol, 0.95f, false)
                                }
                                else -> {
                                    drawGlassBox(b.x - b.w * 0.49f, b.y + 0.04f, b.z, 0.06f, b.h * 0.88f, b.d * 0.62f, frameCol, 0.95f, false)
                                    drawGlassBox(b.x - b.w * 0.50f, b.y + 0.04f, b.z, 0.06f, b.h * 0.82f, b.d * 0.52f, doorCol, 0.95f, false)
                                }
                            }
                            if (!isFlat && showRoofs) {
                                val sx0 = b.x - (b.w + 0.16f) / 2f; val sx1 = b.x + (b.w + 0.16f) / 2f
                                val sz0 = b.z - (b.d + 0.16f) / 2f; val sz1 = b.z + (b.d + 0.16f) / 2f
                                val sp0 = proj(sx0, b.y + b.h, sz0).first; val sp1 = proj(sx1, b.y + b.h, sz0).first
                                val sp2 = proj(sx1, b.y + b.h, sz1).first; val sp3 = proj(sx0, b.y + b.h, sz1).first
                                val srBack = proj(b.x, b.y + b.h + 0.36f, sz0).first; val srFront = proj(b.x, b.y + b.h + 0.36f, sz1).first
                                val lSlope = Path().apply { moveTo(sp0.x, sp0.y); lineTo(sp3.x, sp3.y); lineTo(srFront.x, srFront.y); lineTo(srBack.x, srBack.y); close() }
                                val rSlope = Path().apply { moveTo(sp1.x, sp1.y); lineTo(sp2.x, sp2.y); lineTo(srFront.x, srFront.y); lineTo(srBack.x, srBack.y); close() }
                                val bGable = Path().apply { moveTo(sp0.x, sp0.y); lineTo(sp1.x, sp1.y); lineTo(srBack.x, srBack.y); close() }
                                val fGable = Path().apply { moveTo(sp3.x, sp3.y); lineTo(sp2.x, sp2.y); lineTo(srFront.x, srFront.y); close() }
                                listOf(lSlope to 0.84f, rSlope to 0.72f, bGable to 0.80f, fGable to 0.96f).forEach { (path, f) ->
                                    drawPath(path, shade(Color(0xFFCBD5E1), f, 0.90f))
                                    drawPath(path, Color(0x55FFFFFF), style = Stroke(width = 1f))
                                }
                            }
                        }
                        "box_lid" -> {
drawGlassBox(b.x, b.y, b.z, b.w, b.h * 0.82f, b.d, b.color, al, isSel)
if (!isFlat) drawGlassBox(b.x, b.y + b.h * 0.82f, b.z, b.w + 0.06f, b.h * 0.18f, b.d + 0.06f, Color(0xFF1E6B52), 0.88f, false)
}
"pavillon" -> {
                            drawGlassBox(b.x, 0f, b.z, b.w, 0.04f, b.d, Color(0xFF1E293B), 0.75f, isSel)
                            val hw = b.w / 2f - 0.06f; val hd = b.d / 2f - 0.06f
                            val postH = b.h - 0.25f
                            val curtainCol = Color(0xFFC8A2AA)
                            val zipCol = Color(0xFF0F172A)
                            // 4 Eckpfosten
                            listOf(-hw to -hd, hw to -hd, -hw to hd, hw to hd).forEach { (ox, oz) ->
                                drawGlassBox(b.x + ox, 0f, b.z + oz, 0.08f, postH, 0.08f, zipCol, 1.0f, false)
                            }
                            // Hinten (Z-) & Vorne (Z+): jeweils links und rechts bis zur Mitte (Reissverschluss in der Mitte!)
                            val panelW = (b.w - 0.24f) / 2f
                            val panelD = (b.d - 0.24f) / 2f
                            // Hinten (Z-) geschlossen mit Reissverschluss-Naht in der Mitte
                            drawGlassBox(b.x - panelW / 2f - 0.03f, 0.04f, b.z - hd, panelW, postH - 0.05f, 0.05f, curtainCol, 1.0f, false)
                            drawGlassBox(b.x + panelW / 2f + 0.03f, 0.04f, b.z - hd, panelW, postH - 0.05f, 0.05f, curtainCol, 1.0f, false)
                            drawGlassBox(b.x, 0.04f, b.z - hd, 0.03f, postH - 0.05f, 0.06f, zipCol, 1.0f, false)
                            // Vorne (Z+) geschlossen mit Reissverschluss-Naht in der Mitte
                            drawGlassBox(b.x - panelW / 2f - 0.03f, 0.04f, b.z + hd, panelW, postH - 0.05f, 0.05f, curtainCol, 1.0f, false)
                            drawGlassBox(b.x + panelW / 2f + 0.03f, 0.04f, b.z + hd, panelW, postH - 0.05f, 0.05f, curtainCol, 1.0f, false)
                            drawGlassBox(b.x, 0.04f, b.z + hd, 0.03f, postH - 0.05f, 0.06f, zipCol, 1.0f, false)
                            // Links (X-) geschlossen mit Reissverschluss-Naht in der Mitte
                            drawGlassBox(b.x - hw, 0.04f, b.z - panelD / 2f - 0.03f, 0.05f, postH - 0.05f, panelD, curtainCol, 1.0f, false)
                            drawGlassBox(b.x - hw, 0.04f, b.z + panelD / 2f + 0.03f, 0.05f, postH - 0.05f, panelD, curtainCol, 1.0f, false)
                            drawGlassBox(b.x - hw, 0.04f, b.z, 0.06f, postH - 0.05f, 0.03f, zipCol, 1.0f, false)
                            // Rechts (X+, Eingangsseite zum Platz): Reissverschluss in der Mitte leicht geoeffnet zum Reingehen
                            val openPanelD = panelD * 0.68f
                            drawGlassBox(b.x + hw, 0.04f, b.z - hd + openPanelD / 2f + 0.04f, 0.05f, postH - 0.05f, openPanelD, curtainCol, 1.0f, false)
                            drawGlassBox(b.x + hw, 0.04f, b.z + hd - openPanelD / 2f - 0.04f, 0.05f, postH - 0.05f, openPanelD, curtainCol, 1.0f, false)
                            if (showRoofs) drawPyramidRoof(b.x, b.y + postH, b.z, b.w + 0.18f, 0.72f, b.d + 0.18f, Color(0xFFF1F5F9), 0.88f, isSel)
                        }
"sink" -> {
drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, b.color, al, isSel)
if (!isFlat) drawGlassBox(b.x + b.w * 0.18f, b.y + b.h + 0.01f, b.z, 0.48f, 0.04f, 0.40f, Color(0xFF38BDF8), 0.85f, false)
}
"stairs" -> {
for (st in 0..3) {
val sh = b.h * (st + 1) / 4f
drawGlassBox(b.x, 0f, b.z - b.d * 0.375f + st * (b.d / 4f), b.w, sh, b.d / 4f, b.color, al, isSel)
}
}
                        "gable_roof" -> drawGableRoof(b.x, b.y, b.z, b.w, 0.65f, b.d, b.color, 0.62f, isSel)
                        else -> drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, b.color, al, isSel)
}
if (editMode && isSel && b.movable) {
val rH = Offset(size.width / 2f + (b.x + b.w / 2f) * sc, size.height / 2f + b.z * sc)
val bH = Offset(size.width / 2f + b.x * sc, size.height / 2f + (b.z + b.d / 2f) * sc)
drawCircle(Color.White, radius = 8f, center = rH); drawCircle(blueAccent, radius = 5.5f, center = rH)
drawCircle(Color.White, radius = 8f, center = bH); drawCircle(blueAccent, radius = 5.5f, center = bH)
}
}
}
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).clip(RoundedCornerShape(14.dp)).background(glassBg).border(1.dp, glassBorder, RoundedCornerShape(14.dp)).padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                if (!editMode) {
                    IconButton(onClick = { topDown2D = !topDown2D }, modifier = Modifier.size(34.dp)) {
                        Icon(if (topDown2D) Icons.Rounded.ViewInAr else Icons.Rounded.GridView, contentDescription = "2D/3D", tint = if (topDown2D) blueAccent else Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { showRoofs = !showRoofs }, modifier = Modifier.size(34.dp)) {
                        Icon(if (showRoofs) Icons.Rounded.Roofing else Icons.Rounded.Layers, contentDescription = "Dach", tint = if (!showRoofs) blueAccent else Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { yaw = -0.45f; pitch = 0.64f; zoom = 1.0f; topDown2D = false }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Zentrieren", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                } else {
                    IconButton(onClick = { showAddCatalog = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Objekt hinzufügen", tint = blueAccent, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { items = CampEditorStore.reset(context); selectedName = null }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                    }
                }
                Surface(shape = CircleShape, color = if (editMode) blueAccent else Color(0x26FFFFFF), modifier = Modifier.size(34.dp).clip(CircleShape).clickable { editMode = !editMode }) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (editMode) Icons.Rounded.Check else Icons.Rounded.Edit, contentDescription = "Bearbeiten", tint = if (editMode) Color(0xFF0F172A) else Color.White, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }

        val sel = currentItems.firstOrNull { it.name == currentSelected && it.movable }
        if (sel != null) {
            var titleTxt by remember(sel.name) { mutableStateOf(sel.title) }
            var wTxt by remember(sel.name, sel.w) { mutableStateOf(String.format(Locale.US, "%.2f", sel.w)) }
            var dTxt by remember(sel.name, sel.d) { mutableStateOf(String.format(Locale.US, "%.2f", sel.d)) }
            var hTxt by remember(sel.name, sel.h) { mutableStateOf(String.format(Locale.US, "%.2f", sel.h)) }

            Surface(shape = RoundedCornerShape(18.dp), color = glassBg, border = BorderStroke(1.dp, blueAccent.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (editMode) "SMARTTHINGS OBJEKT-EDITOR" else "EIGENSCHAFTEN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = blueAccent)
                            Text(sel.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (editMode) {
                                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF1E293B), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                    items = items.map { if (it.name == sel.name) it.copy(w = it.d, d = it.w, rot = (it.rot + 1) % 4) else it }
                                    CampEditorStore.save(context, items)
                                }) { Icon(Icons.Rounded.RotateRight, contentDescription = "90°", tint = Color.White, modifier = Modifier.padding(6.dp).size(18.dp)) }
                                if (!sel.isGround) {
                                    Surface(shape = RoundedCornerShape(10.dp), color = Color(0x26EF4444), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                        items = items.filterNot { it.name == sel.name }; selectedName = null; CampEditorStore.save(context, items)
                                    }) { Icon(Icons.Rounded.Delete, contentDescription = "Löschen", tint = Color(0xFFFCA5A5), modifier = Modifier.padding(6.dp).size(18.dp)) }
                                }
                            } else {
                                Surface(shape = RoundedCornerShape(10.dp), color = blueAccent.copy(alpha = 0.22f), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { editMode = true }) {
                                    Text("Bearbeiten", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = blueAccent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                }
                            }
                            IconButton(onClick = { selectedName = null }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Schließen", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (!editMode) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val areaStr = String.format(Locale.GERMANY, "%.1f m²", sel.w * sel.d)
                            listOf("Breite" to "${String.format(Locale.GERMANY, "%.2f", sel.w)} m", "Länge" to "${String.format(Locale.GERMANY, "%.2f", sel.d)} m", "Höhe / Fläche" to "${String.format(Locale.GERMANY, "%.2f", sel.h)} m ($areaStr)").forEach { (k, v) ->
                                Column(modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0x1AFFFFFF)).padding(9.dp)) {
                                    Text(k, fontSize = 10.sp, color = Color(0xFF94A3B8))
                                    Text(v, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(value = titleTxt, onValueChange = {
                            titleTxt = it; items = items.map { o -> if (o.name == sel.name) o.copy(title = it) else o }; CampEditorStore.save(context, items)
                        }, label = { Text("Bezeichnung") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = wTxt, onValueChange = {
                                wTxt = it; it.replace(',', '.').toFloatOrNull()?.takeIf { v -> v in 0.1f..15f }?.let { nv -> items = items.map { o -> if (o.name == sel.name) o.copy(w = nv) else o }; CampEditorStore.save(context, items) }
                            }, label = { Text("Breite (m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = dTxt, onValueChange = {
                                dTxt = it; it.replace(',', '.').toFloatOrNull()?.takeIf { v -> v in 0.1f..15f }?.let { nv -> items = items.map { o -> if (o.name == sel.name) o.copy(d = nv) else o }; CampEditorStore.save(context, items) }
                            }, label = { Text("Länge (m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = hTxt, onValueChange = {
                                hTxt = it; it.replace(',', '.').toFloatOrNull()?.takeIf { v -> v in 0.02f..8f }?.let { nv -> items = items.map { o -> if (o.name == sel.name) o.copy(h = nv) else o }; CampEditorStore.save(context, items) }
                            }, label = { Text("Höhe (m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (showAddCatalog) {
        val templates = listOf(
            Solid("tpl", "Wand", 0f, 0f, 0f, 2.0f, 2.0f, 0.14f, Color(0xFF94A3B8), kind = "box"),
            Solid("tpl", "Tür", 0f, 0f, 0f, 0.90f, 1.95f, 0.12f, Color(0xFFD97706), kind = "box"),
            Solid("tpl", "Treppe", 0f, 0f, 0f, 1.00f, 0.60f, 1.20f, Color(0xFF64748B), kind = "stairs"),
            Solid("tpl", "Baum", 0f, 0f, 0f, 1.20f, 3.00f, 1.20f, Color(0xFF15803D), kind = "tree"),
            Solid("tpl", "Hecke", 0f, 0f, 0f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge"),
            Solid("tpl", "Box / Schrank", 0f, 0f, 0f, 1.40f, 1.10f, 0.80f, Color(0xFFD6CEB2), kind = "box_lid"),
            Solid("tpl", "Waschbecken", 0f, 0f, 0f, 1.20f, 0.88f, 0.70f, Color(0xFF94A3B8), kind = "sink"),Solid("tpl", "Pavillon", 0f, 0f, 0f, 3.00f, 2.15f, 3.00f, Color(0xFFB8A9AD), kind = "pavillon")
)
AlertDialog(
onDismissRequest = { showAddCatalog = false },
containerColor = Color(0xFF0F172A), titleContentColor = Color.White, textContentColor = Color(0xFFCBD5E1),
title = { Text("SmartThings Objekt hinzufügen", fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
templates.chunked(2).forEach { row ->
Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
row.forEach { tpl ->
Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF1E293B), modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable {
val newObj = tpl.copy(name = "obj_${UUID.randomUUID().toString().take(6)}")
items = items + newObj; selectedName = newObj.name; CampEditorStore.save(context, items); showAddCatalog = false
}) {
Column(modifier = Modifier.padding(10.dp)) {
Text(tpl.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
Text("${tpl.w} × ${tpl.d} m", fontSize = 11.sp, color = blueAccent)
}
}
}
}
}
}
},
confirmButton = {},
dismissButton = { Button(onClick = { showAddCatalog = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color.White), shape = RoundedCornerShape(10.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(20.dp)) } }
)
}
}