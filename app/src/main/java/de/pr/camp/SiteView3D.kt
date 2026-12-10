package de.pr.camp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val SCENE_CENTER_X = 6f
private const val SCENE_CENTER_Y = 4f
private const val COS30 = 0.866f

/** Ein Quader in Metern. z ist die Höhe der Unterkante. */
data class Solid(
    val name: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val w: Float,
    val d: Float,
    val h: Float,
    val color: Color,
    val isGround: Boolean = false
)

/** Ein antippbarer Schaltpunkt im Raum. */
data class Hotspot(
    val id: String,
    val label: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val isOn: Boolean
)

/**
 * Drehbare isometrische Ansicht. Mit dem Finger ziehen = drehen,
 * auf einen Punkt tippen = onHotspotTap mit der ID des Punkts.
 */
@Composable
fun Site3DView(
    solids: List<Solid>,
    hotspots: List<Hotspot>,
    onHotspotTap: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var angle by remember { mutableStateOf(0.6f) }
    val measurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0B1118))
            .pointerInput(Unit) {
                detectDragGestures { _, drag ->
                    angle += drag.x * 0.008f
                }
            }
            .pointerInput(hotspots, solids) {
                detectTapGestures { tap ->
                    val iso = fitIso(size.width.toFloat(), size.height.toFloat(), angle, solids)
                    val naechster = hotspots.minByOrNull { h ->
                        (iso.point(h.x, h.y, h.z) - tap).getDistance()
                    }
                    if (naechster != null) {
                        val abstand = (iso.point(naechster.x, naechster.y, naechster.z) - tap).getDistance()
                        if (abstand < 48f) onHotspotTap(naechster.id)
                    }
                }
            }
    ) {
        val iso = fitIso(size.width, size.height, angle, solids)

        // Boden zuerst, danach die Körper von hinten nach vorne
        solids.filter { it.isGround }.forEach { drawSolid(it, iso) }
        solids.filter { !it.isGround }
            .sortedBy { iso.depth(it.x + it.w / 2f, it.y + it.d / 2f) }
            .forEach { drawSolid(it, iso) }

        // Schaltpunkte liegen immer oben
        hotspots.forEach { h ->
            val p = iso.point(h.x, h.y, h.z)
            val farbe = if (h.isOn) Color(0xFF34D399) else Color(0xFF64748B)
            drawCircle(color = farbe, radius = 16f, center = p, alpha = 0.3f)
            drawCircle(color = farbe, radius = 8f, center = p)
            drawCircle(color = Color.White, radius = 8f, center = p, style = Stroke(width = 2f))
            drawText(
                textMeasurer = measurer,
                text = h.label,
                topLeft = Offset(p.x + 14f, p.y - 9f),
                style = TextStyle(
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

private data class Seite(
    val nx: Float,
    val ny: Float,
    val ax: Float,
    val ay: Float,
    val ex: Float,
    val ey: Float
)

/** Projiziert Weltkoordinaten (Meter) auf den Bildschirm. */
private class IsoProjection(
    angle: Float,
    private val scale: Float,
    private val ox: Float,
    private val oy: Float
) {
    private val c = cos(angle)
    private val s = sin(angle)

    fun point(x: Float, y: Float, z: Float): Offset {
        val dx = x - SCENE_CENTER_X
        val dy = y - SCENE_CENTER_Y
        val xr = dx * c - dy * s
        val yr = dx * s + dy * c
        return Offset(
            ox + (xr - yr) * COS30 * scale,
            oy + ((xr + yr) * 0.5f - z) * scale
        )
    }

    /** Tiefe: größere Werte liegen näher am Betrachter. */
    fun depth(x: Float, y: Float): Float {
        val dx = x - SCENE_CENTER_X
        val dy = y - SCENE_CENTER_Y
        return (dx * c - dy * s) + (dx * s + dy * c)
    }

    fun normal(nx: Float, ny: Float): Pair<Float, Float> =
        Pair(nx * c - ny * s, nx * s + ny * c)
}

/** Passt die Ansicht so an, dass der ganze Platz in das Bild passt. */
private fun fitIso(w: Float, h: Float, angle: Float, solids: List<Solid>): IsoProjection {
    val probe = IsoProjection(angle, 1f, 0f, 0f)
    var minX = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE

    for (s in solids) {
        for (c in corners(s)) {
            val p = probe.point(c.first, c.second, c.third)
            minX = min(minX, p.x)
            maxX = max(maxX, p.x)
            minY = min(minY, p.y)
            maxY = max(maxY, p.y)
        }
    }

    val spanX = max(maxX - minX, 0.001f)
    val spanY = max(maxY - minY, 0.001f)
    val pad = 24f
    val scale = min((w - 2 * pad) / spanX, (h - 2 * pad) / spanY).coerceAtLeast(1f)
    val ox = (w - spanX * scale) / 2f - minX * scale
    val oy = (h - spanY * scale) / 2f - minY * scale
    return IsoProjection(angle, scale, ox, oy)
}

private fun corners(s: Solid): List<Triple<Float, Float, Float>> = buildList {
    for (xi in listOf(s.x, s.x + s.w)) {
        for (yi in listOf(s.y, s.y + s.d)) {
            for (zi in listOf(s.z, s.z + s.h)) {
                add(Triple(xi, yi, zi))
            }
        }
    }
}

private fun shade(c: Color, faktor: Float): Color =
    Color(red = c.red * faktor, green = c.green * faktor, blue = c.blue * faktor, alpha = c.alpha)

private fun DrawScope.drawSolid(s: Solid, iso: IsoProjection) {
    val x0 = s.x
    val x1 = s.x + s.w
    val y0 = s.y
    val y1 = s.y + s.d
    val z0 = s.z
    val z1 = s.z + s.h
    val umriss = Color(0x66000000)

    // Oberseite
    val oben = Path().apply {
        val a = iso.point(x0, y0, z1)
        moveTo(a.x, a.y)
        val b = iso.point(x1, y0, z1)
        lineTo(b.x, b.y)
        val c = iso.point(x1, y1, z1)
        lineTo(c.x, c.y)
        val d = iso.point(x0, y1, z1)
        lineTo(d.x, d.y)
        close()
    }
    drawPath(oben, s.color)
    drawPath(oben, umriss, style = Stroke(width = 1.2f))

    // Nur die Seiten, die zum Betrachter zeigen
    val seiten = listOf(
        Seite(1f, 0f, x1, y0, x1, y1),
        Seite(0f, 1f, x1, y1, x0, y1),
        Seite(-1f, 0f, x0, y1, x0, y0),
        Seite(0f, -1f, x0, y0, x1, y0)
    )
    for (seite in seiten) {
        val (rx, ry) = iso.normal(seite.nx, seite.ny)
        if (rx + ry <= 0f) continue

        val faktor = if (abs(rx) > abs(ry)) 0.82f else 0.64f
        val p1 = iso.point(seite.ax, seite.ay, z0)
        val p2 = iso.point(seite.ex, seite.ey, z0)
        val p3 = iso.point(seite.ex, seite.ey, z1)
        val p4 = iso.point(seite.ax, seite.ay, z1)

        val flaeche = Path().apply {
            moveTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
            lineTo(p3.x, p3.y)
            lineTo(p4.x, p4.y)
            close()
        }
        drawPath(flaeche, shade(s.color, faktor))
        drawPath(flaeche, umriss, style = Stroke(width = 1.2f))
    }
}