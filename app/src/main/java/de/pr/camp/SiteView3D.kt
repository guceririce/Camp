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
                    title = o.getString("title").let { t -> if (t.contains("\u251c") || t.contains("\u00c3")) campSolids().firstOrNull { it.name == o.getString("name") }?.title ?: t.substringBefore("(").trim() else t },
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
        val orig = context.getSharedPreferences("camp_st_map_origin", Context.MODE_PRIVATE).getString(KEY, null); if (orig != null) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit(commit = true) { putString(KEY, orig) }; return load(context) } else context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit(commit = true) { clear() }
        return campSolids()
    }
}

fun campSolids(): List<Solid> = listOf(
    Solid("Parzelle", "Parzelle (80 m\u00b2)", 0f, -0.04f, 0f, 10.0f, 0.04f, 8.0f, Color(0xFF12212E), isGround = true, movable = true),
    Solid("ZaunHinten", "Holzzaun", 0f, 0f, -4.0f, 10.0f, 1.00f, 0.10f, Color(0xFF6B4423), movable = false),
    Solid("ZaunLinks", "Holzzaun", -5.0f, 0f, 0f, 0.10f, 1.00f, 8.0f, Color(0xFF6B4423), movable = false),
    Solid("ZaunRechts", "Holzzaun", 5.0f, 0f, 0f, 0.10f, 1.00f, 8.0f, Color(0xFF6B4423), movable = false),
    Solid("ZaunVorne", "Holzzaun", 0f, 0f, 4.0f, 10.0f, 1.00f, 0.10f, Color(0xFF6B4423), movable = false),
    Solid("Holzzauntuer", "Holzzaunt\u00fcr", 5.00f, 0f, -2.80f, 0.16f, 0.90f, 1.00f, Color(0xFFD97706), movable = true, kind = "box"),
    Solid("WowaHaupt", "Wohnwagen Wohnraum", -1.90f, 0.15f, -2.55f, 3.20f, 1.95f, 1.95f, Color(0xFFE7DFC8), kind = "wowa"),
    Solid("WowaUmkleide", "Wowa Umkleidezimmer", 0.40f, 0.15f, -2.55f, 1.40f, 1.95f, 1.95f, Color(0xFFD6C7A8), kind = "umkleide"),
    Solid("VorzeltWohn", "Vorzelt Wohnecke", -1.50f, 0.02f, -0.40f, 4.00f, 2.10f, 2.30f, Color(0xFF64748B), kind = "vorzelt"),
    Solid("VorzeltKueche", "Vorzelt K\u00fcchenzeile", 1.50f, 0.02f, -0.40f, 2.00f, 1.70f, 2.30f, Color(0xFF475569), kind = "vorzelt"),
    Solid("Ueberdachung", "\u00dcberdachung (6\u00d74 m)", -0.50f, 2.25f, -1.55f, 6.00f, 0.28f, 4.00f, Color(0xFFCBD5E1), isRoof = true, kind = "gable_roof"),
    Solid("Pavillon", "Pavillon (3\u00d73 m)", -3.31f, 0.02f, 3.05f, 3.00f, 2.20f, 3.00f, Color(0xFFB8A9AD), kind = "pavillon"),
    Solid("Schuppen", "Ger\u00e4teschuppen", 3.84f, 0f, -3.15f, 2.10f, 2.20f, 1.90f, Color(0xFF1E6B52), kind = "schuppen", rot = 3),
    Solid("Geraetebox", "Ger\u00e4tebox", -1.65f, 0f, 2.40f, 1.40f, 1.10f, 0.80f, Color(0xFFD6CEB2), kind = "box_lid"),
    Solid("Waschbecken", "Waschbecken-Platte", 0.30f, 0.02f, 2.85f, 1.20f, 0.88f, 0.70f, Color(0xFF94A3B8), kind = "sink"),
    Solid("Kirschbaum4m", "Kirschbaum (4 m)", 2.20f, 0f, 2.75f, 1.35f, 4.00f, 1.35f, Color(0xFF15803D), kind = "tree"),
    Solid("Kirschbaum2m", "Kirschbaum (2 m)", -4.35f, 0f, 0.55f, 0.95f, 2.00f, 0.95f, Color(0xFF16A34A), kind = "tree"),
    Solid("Hecke1", "Lebensbaum 1", -4.65f, 0f, -3.2f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge"),
    Solid("Hecke2", "Lebensbaum 2", -4.65f, 0f, -2.5f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge"),
    Solid("Hecke3", "Lebensbaum 3", -4.65f, 0f, -1.8f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge"),
    Solid("Hecke4", "Lebensbaum 4", -4.65f, 0f, -1.1f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge"),
    Solid("Hecke5", "Lebensbaum 5", -4.65f, 0f, -0.4f, 0.30f, 1.50f, 0.30f, Color(0xFF166534), kind = "hedge"),
    Solid("Hecke6", "Lebensbaum (2,5 m)", -4.65f, 0f, 0.3f, 0.42f, 2.50f, 0.42f, Color(0xFF166534), kind = "hedge")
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
    var dragMode by remember { mutableStateOf("move") }; var undoStack by remember { mutableStateOf<List<List<Solid>>>(emptyList()) }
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
                                    undoStack = (undoStack + listOf(currentItems)).takeLast(20); CampEditorStore.save(context, items)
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
                    val zRidge = z0 + d * 0.30f
                    val p0 = proj(x0, yBase, z0).first; val p1 = proj(x1, yBase, z0).first
                    val p2 = proj(x1, yBase, z1).first; val p3 = proj(x0, yBase, z1).first
                    val rLeft = proj(x0, yBase + ridgeH, zRidge).first; val rRight = proj(x1, yBase + ridgeH, zRidge).first
                    if (isFlat) {
                        val p = Path().apply { moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close() }
                        drawPath(p, col.copy(alpha = alpha)); drawLine(Color(0x88FFFFFF), rLeft, rRight, 1.8f); return
                    }
                    val backSlope = Path().apply { moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(rRight.x, rRight.y); lineTo(rLeft.x, rLeft.y); close() }
                    val frontSlope = Path().apply { moveTo(p3.x, p3.y); lineTo(p2.x, p2.y); lineTo(rRight.x, rRight.y); lineTo(rLeft.x, rLeft.y); close() }
                    val leftGable = Path().apply { moveTo(p0.x, p0.y); lineTo(p3.x, p3.y); lineTo(rLeft.x, rLeft.y); close() }
                    val rightGable = Path().apply { moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(rRight.x, rRight.y); close() }
                    listOf(backSlope to 0.76f, frontSlope to 0.96f, leftGable to 0.82f, rightGable to 0.90f).forEach { (path, f) ->
                        drawPath(path, shade(col, f, alpha))
                        drawPath(path, if (highlight) blueAccent else Color(0x44FFFFFF), style = Stroke(width = 1.1f))
                    }
                    listOf(x0 + 0.15f to z1 - 0.15f, x0 + w * 0.36f to z1 - 0.15f, x0 + w * 0.68f to z1 - 0.15f, x1 - 0.15f to z1 - 0.15f, x0 + 0.15f to z0 + 0.15f, x1 - 0.15f to z0 + 0.15f).forEach { (px, pz) ->
                        drawGlassBox(px, 0f, pz, 0.10f, yBase, 0.10f, Color(0xFF5C3A21), 0.98f, false)
                    }
                }

                fun drawWoodenFence(b: Solid) {
                    val woodDark = Color(0xFF4A2E16); val woodMid = Color(0xFF6B4423)
                    if (isFlat) { drawGlassBox(b.x, 0f, b.z, b.w, b.h, b.d, woodMid, 1.0f, false); return }
                    if (b.name == "ZaunLinks") {
                        listOf(-3.95f, -2.0f, 0.0f, 2.0f, 3.95f).forEach { pz -> drawGlassBox(b.x, 0f, pz, 0.11f, b.h + 0.04f, 0.11f, woodDark, 1.0f, false) }
                        listOf(0.24f, 0.56f, 0.88f).forEach { py -> drawGlassBox(b.x, py, 0f, 0.05f, 0.11f, 8.0f, woodMid, 1.0f, false) }
                    } else if (b.w > b.d) {
                        val n = (b.w / 0.18f).toInt().coerceAtLeast(4); val step = b.w / n
                        drawGlassBox(b.x, 0.25f, b.z, b.w, 0.07f, 0.06f, woodDark, 1.0f, false)
                        drawGlassBox(b.x, 0.75f, b.z, b.w, 0.07f, 0.06f, woodDark, 1.0f, false)
                        for (i in 0 until n) drawGlassBox(b.x - b.w / 2f + (i + 0.5f) * step, 0f, b.z, 0.09f, b.h, 0.09f, woodMid, 1.0f, false)
                    } else {
                        val n = (b.d / 0.18f).toInt().coerceAtLeast(4); val step = b.d / n
                        drawGlassBox(b.x, 0.25f, b.z, 0.06f, 0.07f, b.d, woodDark, 1.0f, false)
                        drawGlassBox(b.x, 0.75f, b.z, 0.06f, 0.07f, b.d, woodDark, 1.0f, false)
                        for (i in 0 until n) drawGlassBox(b.x, 0f, b.z - b.d / 2f + (i + 0.5f) * step, 0.09f, b.h, 0.09f, woodMid, 1.0f, false)
                    }
                }

                val visible = items.filter { showRoofs || !it.isRoof }
                    .sortedBy { it ->
                        when {
                            it.isGround -> -1000f
                            isFlat -> it.y
                            it.isRoof -> 50f
                            it.name == "ZaunHinten" -> if (-cy > 0f) 20f else -500f
                            it.name == "ZaunVorne" -> if (cy > 0f) 20f else -500f
                            it.name == "ZaunLinks" -> if (-sy > 0f) 20f else -500f
                            it.name == "ZaunRechts" -> if (sy > 0f) 20f else -500f
                            it.name == "Holzzauntuer" || it.title.contains("t\u00fcr", ignoreCase = true) -> if ((if (it.x >= 0f) sy else -sy) > 0f) 20.5f else -499.5f
                            else -> proj(it.x, 0f, it.z).second
                        }
                    }

                visible.forEach { b ->
val isSel = b.name == selectedName
val al = when { b.isGround -> 0.95f; b.isRoof -> 0.58f; b.name.startsWith("Zaun") || b.name == "Holzzauntuer" -> 1.0f; else -> 0.85f }
when (b.kind) {
"tree" -> {
                            val bot = proj(b.x, 0f, b.z).first
                            val fork = proj(b.x, b.h * 0.42f, b.z).first
                            val sw = (b.w * 7.2f).coerceIn(5.5f, 14f)
                            drawLine(Color(0xFF4A2810), bot, fork, strokeWidth = sw)
                            val boughs = listOf(
                                Triple(-0.42f, 0.66f, -0.26f), Triple(0.42f, 0.68f, 0.26f),
                                Triple(-0.36f, 0.74f, 0.34f), Triple(0.36f, 0.74f, -0.34f),
                                Triple(-0.28f, 0.84f, -0.36f), Triple(0.28f, 0.84f, 0.36f),
                                Triple(-0.32f, 0.88f, 0.10f), Triple(0.32f, 0.88f, -0.10f),
                                Triple(0.02f, 0.96f, 0.04f)
                            )
                            boughs.forEachIndexed { idx, (ox, hy, oz) ->
                                val tip = proj(b.x + b.w * ox, b.h * hy, b.z + b.d * oz).first
                                drawLine(Color(0xFF5C3419), fork, tip, strokeWidth = sw * 0.54f)
                                val mid = Offset((fork.x + tip.x) * 0.52f, (fork.y + tip.y) * 0.52f)
                                val twigA = proj(b.x + b.w * (ox * 0.88f + 0.10f), b.h * (hy + 0.05f), b.z + b.d * (oz - 0.10f)).first
                                val twigB = proj(b.x + b.w * (ox * 0.88f - 0.10f), b.h * (hy - 0.03f), b.z + b.d * (oz + 0.10f)).first
                                drawLine(Color(0xFF6B3E21), mid, twigA, strokeWidth = sw * 0.30f)
                                drawLine(Color(0xFF6B3E21), mid, twigB, strokeWidth = sw * 0.28f)
                                val lr = (b.w * sc * 0.17f).coerceAtLeast(6.0f)
                                listOf(tip, twigA, twigB).forEachIndexed { k, pt ->
                                    listOf(-0.6f, 0.2f, 1.1f).forEachIndexed { li, ang ->
                                        val ca = cos(ang + idx * 0.4f); val sa = sin(ang + idx * 0.4f)
                                        val len = lr * (1.20f - li * 0.15f); val wid = lr * 0.40f
                                        val tipPt = Offset(pt.x + ca * len, pt.y + sa * len)
                                        val sideA = Offset(pt.x + ca * len * 0.45f - sa * wid, pt.y + sa * len * 0.45f + ca * wid)
                                        val sideB = Offset(pt.x + ca * len * 0.45f + sa * wid, pt.y + sa * len * 0.45f - ca * wid)
                                        val leaf = Path().apply { moveTo(pt.x, pt.y); lineTo(sideA.x, sideA.y); lineTo(tipPt.x, tipPt.y); lineTo(sideB.x, sideB.y); close() }
                                        val col = when ((idx + k + li) % 3) { 0 -> Color(0xFF14532D); 1 -> Color(0xFF16A34A); else -> Color(0xFF22C55E) }
                                        drawPath(leaf, col.copy(alpha = 0.92f))
                                    }
                                }
                                if (idx % 2 == 0) {
                                    drawLine(Color(0xFF15803D), tip, Offset(tip.x + 2f, tip.y + 7f), strokeWidth = 1.2f)
                                    drawCircle(Color(0xFFDC2626), radius = 2.7f, center = Offset(tip.x + 1f, tip.y + 8f))
                                    drawCircle(Color(0xFFEF4444), radius = 2.5f, center = Offset(tip.x + 4.5f, tip.y + 9f))
                                }
                            }
                            val cSel = proj(b.x, b.h * 0.68f, b.z).first
                            if (isSel) drawCircle(blueAccent, radius = (b.w * sc * 0.62f).coerceAtLeast(18f), center = cSel, style = Stroke(width = 2.4f))
                        }
                        "hedge" -> {
                            val rBase = (max(b.w, b.d) * sc * 0.62f).coerceAtLeast(9.5f)
                            val tiers = 7
                            for (t in 0 until tiers) {
                                val frac = t.toFloat() / tiers
                                val tierY = b.h * (0.08f + frac * 0.84f)
                                val tierR = rBase * (1.0f - frac * 0.78f)
                                val pC = proj(b.x, tierY, b.z).first
                                val col = when (t % 3) { 0 -> Color(0xFF0F3D22); 1 -> Color(0xFF14532D); else -> Color(0xFF15803D) }
                                listOf(-0.55f, 0.0f, 0.55f).forEach { ox ->
                                    val pt = Offset(pC.x + ox * tierR, pC.y)
                                    val tri = Path().apply { moveTo(pt.x - tierR * 0.68f, pt.y + tierR * 0.45f); lineTo(pt.x + tierR * 0.68f, pt.y + tierR * 0.45f); lineTo(pt.x, pt.y - tierR * 0.95f); close() }
                                    drawPath(tri, col.copy(alpha = 0.95f))
                                }
                            }
                            val apex = proj(b.x, b.h * 1.04f, b.z).first
                            val topBase = proj(b.x, b.h * 0.84f, b.z).first
                            val tipTri = Path().apply { moveTo(topBase.x - rBase * 0.30f, topBase.y); lineTo(topBase.x + rBase * 0.30f, topBase.y); lineTo(apex.x, apex.y); close() }
                            drawPath(tipTri, Color(0xFF16A34A).copy(alpha = 0.96f))
                            if (isSel) drawCircle(blueAccent, radius = rBase + 3f, center = proj(b.x, b.h * 0.45f, b.z).first, style = Stroke(width = 2.2f))
                        }
                        "wowa" -> {
                            drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, Color(0xFFF3EFE6), 1.0f, isSel)
                            if (!isFlat) {
                                drawGlassBox(b.x, b.y + 0.44f, b.z, b.w + 0.03f, 0.16f, b.d + 0.03f, Color(0xFF78350F), 1.0f, false)
                                drawGlassBox(b.x, b.y + 0.62f, b.z, b.w + 0.03f, 0.10f, b.d + 0.03f, Color(0xFFD6C7A8), 1.0f, false)
                                drawGlassBox(b.x, b.y + 1.56f, b.z, b.w + 0.03f, 0.06f, b.d + 0.03f, Color(0xFF92400E), 1.0f, false)
                                val winGray = Color(0xFF475569)
                                val zL = b.z - b.d * 0.505f; val zR = b.z + b.d * 0.505f
                                // Left wall: 2 windows; Back wall: 1 big window
                                drawGlassBox(b.x - b.w * 0.24f, b.y + 0.92f, zL, b.w * 0.24f, 0.52f, 0.04f, winGray, 1.0f, false)
                                drawGlassBox(b.x + b.w * 0.22f, b.y + 0.92f, zL, b.w * 0.24f, 0.52f, 0.04f, winGray, 1.0f, false)
                                drawGlassBox(b.x - b.w * 0.505f, b.y + 0.88f, b.z, 0.04f, 0.56f, b.d * 0.68f, winGray, 1.0f, false)
                                // Right wall: Win 1, Win 2, then Entrance Door directly after Win 2 up to Clothes Room border
                                drawGlassBox(b.x - b.w * 0.30f, b.y + 0.92f, zR, b.w * 0.20f, 0.52f, 0.04f, winGray, 1.0f, false)
                                drawGlassBox(b.x - b.w * 0.02f, b.y + 0.92f, zR, b.w * 0.20f, 0.52f, 0.04f, winGray, 1.0f, false)
                                drawGlassBox(b.x + b.w * 0.32f, b.y + 0.06f, zR, b.w * 0.24f, b.h * 0.86f, 0.04f, Color(0xFFF8FAFC), 1.0f, false)
                                drawGlassBox(b.x + b.w * 0.32f, b.y + 0.90f, zR + 0.005f, b.w * 0.24f, 0.03f, 0.05f, Color(0xFF475569), 1.0f, false)
                            }
                        }
                        "vorzelt" -> {
                            val fz = b.z + b.d * 0.505f
                            val zAlpha = if (showRoofs) 0.92f else 0.28f
                            val x0 = b.x - b.w / 2f; val x1 = b.x + b.w / 2f
                            val z0 = b.z - b.d / 2f; val z1 = b.z + b.d / 2f
                            if (b.name == "VorzeltKueche") {
                                if (!isFlat) {
                                    // Kuehlschrank + Mikrowelle oben (halb vor Fenster 3)
                                    val fridgeW = 0.62f; val fridgeD = 0.62f; val fridgeX = x0 + 0.46f
                                    drawGlassBox(fridgeX, b.y, z0 + fridgeD / 2f + 0.04f, fridgeW, 1.56f, fridgeD, Color(0xFFF8FAFC), 1.0f, false)
                                    drawGlassBox(fridgeX, b.y + 1.56f, z0 + fridgeD / 2f + 0.06f, 0.48f, 0.28f, 0.38f, Color(0xFF94A3B8), 1.0f, false)
                                    // Kuechenzeile ab rechtem Ende des Kuehlschranks bis zur rechten Aussenwand + mittiges Waschbecken & Wasserhahn
                                    val kzStart = fridgeX + fridgeW / 2f; val kzEnd = x1 - 0.04f
                                    val kzW = kzEnd - kzStart; val kzX = (kzStart + kzEnd) / 2f
                                    drawGlassBox(kzX, b.y, z0 + fridgeD / 2f + 0.04f, kzW, 0.86f, fridgeD, Color(0xFFD97706), 1.0f, false)
                                    drawGlassBox(kzX, b.y + 0.86f, z0 + fridgeD / 2f + 0.04f, kzW, 0.04f, fridgeD + 0.02f, Color(0xFFF8FAFC), 1.0f, false)
                                    // Quadratisches Waschbecken + Wasserhahn in der Mitte der Kuechenzeile
                                    drawGlassBox(kzX, b.y + 0.90f, z0 + fridgeD / 2f + 0.05f, 0.44f, 0.03f, 0.44f, Color(0xFF64748B), 1.0f, false)
                                    drawGlassBox(kzX, b.y + 0.93f, z0 + 0.16f, 0.05f, 0.22f, 0.05f, Color(0xFFCBD5E1), 1.0f, false)
                                    drawGlassBox(kzX, b.y + 1.13f, z0 + 0.24f, 0.05f, 0.04f, 0.18f, Color(0xFFCBD5E1), 1.0f, false)
                                    // Weisser Kuechentresen mit dunkler Arbeitsplatte vorne von rechts bis zur Trennlinie
                                    val trW = b.w - 0.06f; val trD = 0.56f
                                    drawGlassBox(b.x, b.y, z1 - trD / 2f - 0.04f, trW, 0.84f, trD, Color(0xFFF8FAFC), 1.0f, false)
                                    drawGlassBox(b.x, b.y + 0.84f, z1 - trD / 2f - 0.04f, trW + 0.02f, 0.05f, trD + 0.02f, Color(0xFF1E293B), 1.0f, false)
                                }
                                drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, Color(0xFFE2E8F0), zAlpha, isSel)
                                if (!isFlat) {
                                    drawGlassBox(b.x, b.y, b.z, b.w + 0.02f, 0.36f, b.d + 0.02f, Color(0xFF334155), zAlpha, false)
                                    drawGlassBox(b.x, b.y + 0.72f, fz, b.w * 0.46f, 0.58f, 0.04f, Color(0xFF475569), if (showRoofs) 0.94f else 0.25f, false)
                                }
                            } else {
                                if (!isFlat) {
                                    // Graue Eckgarnitur: links direkt an der Wand
                                    val sofaSeat = Color(0xFF64748B); val sofaBack = Color(0xFF475569)
                                    val leftDepth = b.d
                                    drawGlassBox(x0 + 0.28f, b.y, b.z, 0.80f, 0.44f, leftDepth, sofaSeat, 1.0f, false)
                                    drawGlassBox(x0 + 0.00f, b.y + 0.44f, b.z, 0.14f, 0.46f, leftDepth, sofaBack, 1.0f, false)
                                    val backLen = b.w * 0.54f; val backX = x0 + backLen / 2f
                                    drawGlassBox(backX, b.y, z0 + 0.40f, backLen, 0.44f, 0.80f, sofaSeat, 1.0f, false)
                                    drawGlassBox(backX, b.y + 0.44f, z0 + 0.06f, backLen, 0.46f, 0.14f, sofaBack, 1.0f, false)
                                    // Weisser Couchtisch um 90 Grad gedreht (laengs) rechts neben dem linken Schenkel
                                    drawGlassBox(x0 + 1.38f, b.y, z1 - 0.54f, 0.56f, 0.46f, 0.94f, Color(0xFFF8FAFC), 1.0f, false)
                                }
                                drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, Color(0xFF475569), zAlpha, isSel)
                                if (!isFlat) {
                                    drawGlassBox(b.x, b.y, b.z, b.w + 0.02f, 0.36f, b.d + 0.02f, Color(0xFF1E293B), zAlpha, false)
                                    drawGlassBox(b.x - b.w * 0.22f, b.y + 0.72f, fz, b.w * 0.36f, 0.78f, 0.04f, Color(0xFF93C5FD), if (showRoofs) 0.72f else 0.25f, false)
                                    run {
                                        val dx0 = b.x + b.w * 0.25f; val dx1 = b.x + b.w * 0.47f
                                        val dy0 = b.y + 0.04f; val dy1 = b.y + b.h * 0.88f
                                        val rW = (dx1 - dx0) * 0.48f; val rH = (dy1 - dy0) * 0.26f
                                        val doorPath = Path().apply {
                                            val bl = proj(dx0, dy0, fz + 0.02f).first
                                            val br = proj(dx1, dy0, fz + 0.02f).first
                                            val tr = proj(dx1, dy1, fz + 0.02f).first
                                            val arcStart = proj(dx0 + rW, dy1, fz + 0.02f).first
                                            moveTo(bl.x, bl.y); lineTo(br.x, br.y); lineTo(tr.x, tr.y); lineTo(arcStart.x, arcStart.y)
                                            for (step in 1..10) {
                                                val ang = (Math.PI / 2.0) * (step / 10.0)
                                                val pt = proj((dx0 + rW) - rW * sin(ang).toFloat(), (dy1 - rH) + rH * cos(ang).toFloat(), fz + 0.02f).first
                                                lineTo(pt.x, pt.y)
                                            }
                                            close()
                                        }
                                        drawPath(doorPath, Color(0xFFF1F5F9).copy(alpha = if (showRoofs) 0.96f else 0.32f))
                                        drawPath(doorPath, Color(0xFF1E293B), style = Stroke(width = 2.0f))
                                        val zipMid = proj(dx0, (dy0 + dy1) * 0.48f, fz + 0.025f).first
                                        drawCircle(Color(0xFF0F172A), radius = 2.5f, center = zipMid)
                                    }
                                }
                            }
                        }
                        "umkleide" -> {
                            drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, Color(0xFFF3EFE6), 1.0f, isSel)
                            if (!isFlat) {
                                drawGlassBox(b.x, b.y + 0.44f, b.z, b.w + 0.03f, 0.16f, b.d + 0.03f, Color(0xFF78350F), 1.0f, false)
                                drawGlassBox(b.x, b.y + 0.62f, b.z, b.w + 0.03f, 0.10f, b.d + 0.03f, Color(0xFFD6C7A8), 1.0f, false)
                                drawGlassBox(b.x, b.y + 1.56f, b.z, b.w + 0.03f, 0.06f, b.d + 0.03f, Color(0xFF92400E), 1.0f, false)
                                drawGlassBox(b.x - b.w * 0.48f, b.y + 0.1f, b.z, 0.08f, b.h * 0.88f, b.d * 0.72f, Color(0xFFB45309), 0.90f, false)
                                val winGray = Color(0xFF475569)
                                // Clothes Room: 1 big front window before Deichsel + 1 left + 1 right
                                drawGlassBox(b.x + b.w * 0.505f, b.y + 0.88f, b.z, 0.04f, 0.56f, b.d * 0.68f, winGray, 1.0f, false)
                                drawGlassBox(b.x, b.y + 0.92f, b.z - b.d * 0.505f, b.w * 0.52f, 0.52f, 0.04f, winGray, 1.0f, false)
                                drawGlassBox(b.x, b.y + 0.92f, b.z + b.d * 0.505f, b.w * 0.52f, 0.52f, 0.04f, winGray, 1.0f, false)
                                val dxStart = b.x + b.w * 0.50f; val dxTip = dxStart + 1.15f
                                drawGlassBox(dxStart + 0.24f, 0.34f, b.z, 0.46f, 0.46f, b.d * 0.72f, Color(0xFFE5DFD2), 1.0f, false)
                                drawGlassBox(dxStart + 0.24f, 0.78f, b.z, 0.48f, 0.04f, b.d * 0.74f, Color(0xFFF3EFE6), 1.0f, false)
                                drawLine(Color(0xFF94A3B8), proj(dxStart, 0.34f, b.z - 0.48f).first, proj(dxTip, 0.38f, b.z).first, strokeWidth = 4.2f)
                                drawLine(Color(0xFF94A3B8), proj(dxStart, 0.34f, b.z + 0.48f).first, proj(dxTip, 0.38f, b.z).first, strokeWidth = 4.2f)
                                drawGlassBox(dxTip, 0.34f, b.z, 0.18f, 0.12f, 0.14f, Color(0xFF1E293B), 1.0f, false)
                            }
                        }
                        "schuppen" -> {
                            drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, b.color, 1.0f, isSel)
                            if (isFlat || cy > -0.15f) {
                                drawGlassBox(b.x, b.y + 0.04f, b.z + b.d * 0.49f, b.w * 0.56f, b.h * 0.86f, 0.06f, Color(0xFFE2E8F0), 1.0f, false)
                                drawGlassBox(b.x, b.y + 0.04f, b.z + b.d * 0.50f, b.w * 0.46f, b.h * 0.80f, 0.06f, Color(0xFF0F172A), 1.0f, false)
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
                            val curtainCol = Color(0xFFEC4899)
                            val zipCol = Color(0xFF0F172A)
                            val pullCol = Color(0xFFE2E8F0)
                            val frontAlpha = if (showRoofs) 1.0f else 0.28f
                            val panelW = (b.w - 0.26f) / 2f; val panelD = (b.d - 0.26f) / 2f
                            val centerDepth = proj(b.x, 0f, b.z).second
                            val walls = listOf(
                                Triple("back", proj(b.x, 0f, b.z - hd).second) { a: Float ->
                                    drawGlassBox(b.x - panelW / 2f - 0.04f, 0.04f, b.z - hd, panelW, postH - 0.05f, 0.05f, curtainCol, a, false)
                                    drawGlassBox(b.x + panelW / 2f + 0.04f, 0.04f, b.z - hd, panelW, postH - 0.05f, 0.05f, curtainCol, a, false)
                                    drawGlassBox(b.x, 0.04f, b.z - hd, 0.06f, postH - 0.05f, 0.07f, zipCol, a, false)
                                    drawGlassBox(b.x, postH * 0.52f, b.z - hd, 0.08f, 0.10f, 0.09f, pullCol, a, false)
                                },
                                Triple("front", proj(b.x, 0f, b.z + hd).second) { a: Float ->
                                    drawGlassBox(b.x - panelW / 2f - 0.04f, 0.04f, b.z + hd, panelW, postH - 0.05f, 0.05f, curtainCol, a, false)
                                    drawGlassBox(b.x + panelW / 2f + 0.04f, 0.04f, b.z + hd, panelW, postH - 0.05f, 0.05f, curtainCol, a, false)
                                    drawGlassBox(b.x, 0.04f, b.z + hd, 0.06f, postH - 0.05f, 0.07f, zipCol, a, false)
                                    drawGlassBox(b.x, postH * 0.52f, b.z + hd, 0.08f, 0.10f, 0.09f, pullCol, a, false)
                                },
                                Triple("left", proj(b.x - hw, 0f, b.z).second) { a: Float ->
                                    drawGlassBox(b.x - hw, 0.04f, b.z - panelD / 2f - 0.04f, 0.05f, postH - 0.05f, panelD, curtainCol, a, false)
                                    drawGlassBox(b.x - hw, 0.04f, b.z + panelD / 2f + 0.04f, 0.05f, postH - 0.05f, panelD, curtainCol, a, false)
                                    drawGlassBox(b.x - hw, 0.04f, b.z, 0.07f, postH - 0.05f, 0.06f, zipCol, a, false)
                                    drawGlassBox(b.x - hw, postH * 0.52f, b.z, 0.09f, 0.10f, 0.08f, pullCol, a, false)
                                },
                                Triple("right", proj(b.x + hw, 0f, b.z).second) { a: Float ->
                                    drawGlassBox(b.x + hw, 0.04f, b.z - panelD / 2f - 0.04f, 0.05f, postH - 0.05f, panelD, curtainCol, a, false)
                                    drawGlassBox(b.x + hw, 0.04f, b.z + panelD / 2f + 0.04f, 0.05f, postH - 0.05f, panelD, curtainCol, a, false)
                                    drawGlassBox(b.x + hw, 0.04f, b.z, 0.07f, postH - 0.05f, 0.06f, zipCol, a, false)
                                    drawGlassBox(b.x + hw, postH * 0.52f, b.z, 0.09f, 0.10f, 0.08f, pullCol, a, false)
                                }
                            )
                            walls.filter { it.second < centerDepth }.sortedBy { it.second }.forEach { it.third(1.0f) }
                            val tblW = b.w * 0.44f; val tblD = b.d - 0.14f; val tblH = 0.78f
                            val woodTop = Color(0xFFA16207); val woodRim = Color(0xFF451A03); val chairCol = Color(0xFFF8FAFC)
                            val chairOffX = tblW / 2f + 0.30f
                            val chairs = listOf(
                                Triple(-chairOffX, -tblD * 0.24f, true), Triple(-chairOffX, tblD * 0.24f, true),
                                Triple(chairOffX, -tblD * 0.24f, false), Triple(chairOffX, tblD * 0.24f, false)
                            ).map { (cx, cz, isLeft) -> Triple(cx, cz, isLeft) to proj(b.x + cx, 0f, b.z + cz).second }
                            fun drawChair(cx: Float, cz: Float, isLeft: Boolean) {
                                drawGlassBox(b.x + cx, 0.04f, b.z + cz, 0.38f, 0.44f, 0.38f, chairCol, 1.0f, false)
                                val backX = if (isLeft) cx - 0.16f else cx + 0.16f
                                drawGlassBox(b.x + backX, 0.48f, b.z + cz, 0.06f, 0.44f, 0.38f, Color(0xFFCBD5E1), 1.0f, false)
                            }
                            chairs.filter { it.second < centerDepth }.sortedBy { it.second }.forEach { (ch, _) -> drawChair(ch.first, ch.second, ch.third) }
                            drawGlassBox(b.x, tblH - 0.07f, b.z, tblW + 0.04f, 0.03f, tblD + 0.02f, woodRim, 1.0f, false)
                            drawGlassBox(b.x, tblH - 0.04f, b.z, tblW, 0.04f, tblD, woodTop, 1.0f, false)
                            listOf(-tblW * 0.40f to -tblD * 0.42f, tblW * 0.40f to -tblD * 0.42f, -tblW * 0.40f to tblD * 0.42f, tblW * 0.40f to tblD * 0.42f).forEach { (lx, lz) ->
                                drawGlassBox(b.x + lx, 0.04f, b.z + lz, 0.06f, tblH - 0.11f, 0.06f, woodRim, 1.0f, false)
                            }
                            chairs.filter { it.second >= centerDepth }.sortedBy { it.second }.forEach { (ch, _) -> drawChair(ch.first, ch.second, ch.third) }
                            walls.filter { it.second >= centerDepth }.sortedBy { it.second }.forEach { it.third(frontAlpha) }
                            listOf(-hw to -hd, hw to -hd, -hw to hd, hw to hd).forEach { (ox, oz) ->
                                drawGlassBox(b.x + ox, 0f, b.z + oz, 0.08f, postH, 0.08f, zipCol, 1.0f, false)
                            }
                            if (showRoofs) drawPyramidRoof(b.x, b.y + postH, b.z, b.w + 0.18f, 0.72f, b.d + 0.18f, Color(0xFF1E293B), 1.0f, isSel)
                        }
                        "sink" -> {
                            drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, b.color, al, isSel)
                            val topY = b.y + b.h + 0.005f
                            val sinkW = (b.w * 0.74f).coerceAtMost(0.52f)
                            val sinkD = (b.d * 0.62f).coerceAtMost(0.96f)
                            val granDark = Color(0xFF1E2229)
                            val granRim = Color(0xFF2D333D)
                            // Anthrazit-Rahmen der Spuele
                            drawGlassBox(b.x, topY, b.z, sinkW, 0.025f, sinkD, granRim, 0.96f, false)
                            // Abtropfflaeche (linke/hintere Haelfte) + 4 Rillen
                            val drainZ = b.z - sinkD * 0.23f
                            drawGlassBox(b.x, topY + 0.012f, drainZ, sinkW * 0.88f, 0.015f, sinkD * 0.46f, granDark, 0.98f, false)
                            listOf(-0.14f, -0.05f, 0.05f, 0.14f).forEach { ox ->
                                drawGlassBox(b.x + ox, topY + 0.022f, drainZ, 0.014f, 0.008f, sinkD * 0.38f, Color(0xFF475569), 0.95f, false)
                            }
                            // Tiefes Spuelbecken (rechte/vordere Haelfte) + Silber-Abfluss & Wasserhahn
                            val basinZ = b.z + sinkD * 0.24f
                            drawGlassBox(b.x, topY + 0.010f, basinZ, sinkW * 0.86f, 0.018f, sinkD * 0.44f, Color(0xFF0B0E14), 0.98f, false)
                            val drainPt = proj(b.x, topY + 0.028f, basinZ).first
                            drawCircle(Color(0xFFCBD5E1), radius = 4.5f, center = drainPt)
                            drawCircle(Color(0xFF475569), radius = 2.0f, center = drainPt)
                            if (!isFlat) drawGlassBox(b.x + sinkW * 0.36f, topY + 0.02f, basinZ, 0.03f, 0.22f, 0.03f, Color(0xFFE2E8F0), 0.95f, false)
                        }
                        "stairs" -> {
for (st in 0..3) {
val sh = b.h * (st + 1) / 4f
drawGlassBox(b.x, 0f, b.z - b.d * 0.375f + st * (b.d / 4f), b.w, sh, b.d / 4f, b.color, al, isSel)
}
}
                        "gable_roof" -> drawGableRoof(b.x, b.y, b.z, b.w, 0.65f, b.d, b.color, 0.62f, isSel)
                        else -> if (b.name.startsWith("Zaun")) drawWoodenFence(b) else drawGlassBox(b.x, b.y, b.z, b.w, b.h, b.d, b.color, al, isSel)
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
                    IconButton(onClick = { topDown2D = !topDown2D }, modifier = Modifier.size(34.dp)) { Icon(if (topDown2D) Icons.Rounded.ViewInAr else Icons.Rounded.GridView, contentDescription = "2D/3D", tint = if (topDown2D) blueAccent else Color.White, modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = { showRoofs = !showRoofs }, modifier = Modifier.size(34.dp)) { Icon(if (showRoofs) Icons.Rounded.Roofing else Icons.Rounded.Layers, contentDescription = "Dach", tint = if (!showRoofs) blueAccent else Color.White, modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = { yaw = -0.45f; pitch = 0.64f; zoom = 1.0f; topDown2D = false }, modifier = Modifier.size(34.dp)) { Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Zentrieren", tint = Color.White, modifier = Modifier.size(18.dp)) }
                } else {
                    if (undoStack.isNotEmpty()) { IconButton(onClick = { val prev = undoStack.last(); undoStack = undoStack.dropLast(1); items = prev; CampEditorStore.save(context, prev) }, modifier = Modifier.size(34.dp)) { Icon(Icons.Rounded.Undo, contentDescription = "Zur\u00fcck", tint = blueAccent, modifier = Modifier.size(19.dp)) } }
                    IconButton(onClick = { showAddCatalog = true }, modifier = Modifier.size(34.dp)) { Icon(Icons.Rounded.Add, contentDescription = "Add", tint = blueAccent, modifier = Modifier.size(20.dp)) }
                    IconButton(onClick = { undoStack = (undoStack + listOf(items)).takeLast(20); items = CampEditorStore.reset(context); selectedName = null }, modifier = Modifier.size(34.dp)) { Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp)) }
                }
                Surface(shape = CircleShape, color = if (editMode) blueAccent else Color(0x26FFFFFF), modifier = Modifier.size(34.dp).clip(CircleShape).clickable { editMode = !editMode }) {
                    Box(contentAlignment = Alignment.Center) { Icon(if (editMode) Icons.Rounded.Check else Icons.Rounded.Edit, contentDescription = "Edit", tint = if (editMode) Color(0xFF0F172A) else Color.White, modifier = Modifier.size(17.dp)) }
                }
            }
        }
        val sel = currentItems.firstOrNull { it.name == currentSelected && it.movable }
        if (sel != null) {
            val isWowa = sel.kind == "wowa" || sel.name == "WowaHaupt"
            var titleTxt by remember(sel.name) { mutableStateOf(sel.title) }
            var wTxt by remember(sel.name, sel.w, sel.d) { mutableStateOf(String.format(Locale.US, "%.2f", if (isWowa) sel.d else sel.w)) }
            var dTxt by remember(sel.name, sel.w, sel.d) { mutableStateOf(String.format(Locale.US, "%.2f", if (isWowa) sel.w else sel.d)) }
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
                                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF1E293B), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { items = items.map { if (it.name == sel.name) it.copy(w = it.d, d = it.w, rot = (it.rot + 1) % 4) else it }; undoStack = (undoStack + listOf(currentItems)).takeLast(20); CampEditorStore.save(context, items) }) { Icon(Icons.Rounded.RotateRight, contentDescription = "90", tint = Color.White, modifier = Modifier.padding(6.dp).size(18.dp)) }
                                if (!sel.isGround) { Surface(shape = RoundedCornerShape(10.dp), color = Color(0x26EF4444), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { items = items.filterNot { it.name == sel.name }; selectedName = null; undoStack = (undoStack + listOf(currentItems)).takeLast(20); CampEditorStore.save(context, items) }) { Icon(Icons.Rounded.Delete, contentDescription = "Del", tint = Color(0xFFFCA5A5), modifier = Modifier.padding(6.dp).size(18.dp)) } }
                            } else {
                                Surface(shape = RoundedCornerShape(10.dp), color = blueAccent.copy(alpha = 0.22f), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { editMode = true }) { Text("Bearbeiten", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = blueAccent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                            }
                            IconButton(onClick = { selectedName = null }, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp)) }
                        }
                    }
                    if (!editMode) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val areaStr = String.format(Locale.GERMANY, "%.1f m\u00b2", sel.w * sel.d)
                            val wVal = if (isWowa) sel.d else sel.w; val dVal = if (isWowa) sel.w else sel.d
                            listOf("L\u00e4nge" to "${String.format(Locale.GERMANY, "%.2f", dVal)} m", "Breite" to "${String.format(Locale.GERMANY, "%.2f", wVal)} m", "H\u00f6he / Fl\u00e4che" to "${String.format(Locale.GERMANY, "%.2f", sel.h)} m ($areaStr)").forEach { (k, v) ->
                                Column(modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0x1AFFFFFF)).padding(9.dp)) { Text(k, fontSize = 10.sp, color = Color(0xFF94A3B8)); Text(v, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White) }
                            }
                        }
                    } else {
                        OutlinedTextField(value = titleTxt, onValueChange = { titleTxt = it; items = items.map { o -> if (o.name == sel.name) o.copy(title = it) else o }; CampEditorStore.save(context, items) }, label = { Text("Bezeichnung") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = dTxt, onValueChange = { dTxt = it; it.replace(',', '.').toFloatOrNull()?.takeIf { v -> v in 0.1f..15f }?.let { nv -> items = items.map { o -> if (o.name == sel.name) (if (isWowa) o.copy(w = nv) else o.copy(d = nv)) else o }; CampEditorStore.save(context, items) } }, label = { Text("L\u00e4nge (m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = wTxt, onValueChange = { wTxt = it; it.replace(',', '.').toFloatOrNull()?.takeIf { v -> v in 0.1f..15f }?.let { nv -> items = items.map { o -> if (o.name == sel.name) (if (isWowa) o.copy(d = nv) else o.copy(w = nv)) else o }; CampEditorStore.save(context, items) } }, label = { Text("Breite (m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = hTxt, onValueChange = { hTxt = it; it.replace(',', '.').toFloatOrNull()?.takeIf { v -> v in 0.02f..8f }?.let { nv -> items = items.map { o -> if (o.name == sel.name) o.copy(h = nv) else o }; CampEditorStore.save(context, items) } }, label = { Text("H\u00f6he (m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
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
items = items + newObj; selectedName = newObj.name; undoStack = (undoStack + listOf(currentItems)).takeLast(20); CampEditorStore.save(context, items); showAddCatalog = false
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