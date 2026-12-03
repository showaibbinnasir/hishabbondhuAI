package com.example.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.platform.rememberSystemAnimationsEnabled
import com.example.ui.theme.HindSiliguri
import com.example.ui.theme.Khata
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Launch animation in Bangladeshi rickshaw / truck-art style.
 *
 *   0.0 – 0.6 s  dark panel with a faint diamond lattice; dotted side borders draw in
 *   0.2 – 1.6 s  a folk mandala blooms from the centre: blue rosette → leaves → tulips and
 *                carnations → buds, paisleys → gold circle with a ring of dots;
 *                leafy borders and carnation panels fill the top and bottom
 *   1.5 – 2.4 s  the art dims, a crimson seal grows in the middle, gold rings draw, the logo appears
 *   2.2 – 2.9 s  "হিসাববন্ধু" fades in under the circle
 *   2.95 – 3.4 s the whole splash fades away into the app
 *
 * Tap anywhere to skip. With "Remove animations" turned on it only shows the logo briefly.
 */

private object Ink {
    val bg = Color(0xFF0A0F14)
    val teal = Color(0xFF0E2A2E)
    val green = Color(0xFF1FA34A)
    val lime = Color(0xFF7BD13B)
    val darkGreen = Color(0xFF0F6B3A)
    val cyan = Color(0xFF2ED3C6)
    val blue = Color(0xFF2F6FE0)
    val sky = Color(0xFF59B7F0)
    val pink = Color(0xFFF0457A)
    val rose = Color(0xFFFF7FA3)
    val red = Color(0xFFE5242E)
    val orange = Color(0xFFFF7A1A)
    val yellow = Color(0xFFFFC93C)
    val white = Color(0xFFFFF6EC)
    val maroon = Color(0xFF6B100E)
    val cream = Color(0xFFFBEFD9)
}

private const val TOTAL_MS = 3400f
private const val REDUCED_START_MS = 2300f

/** A drawable piece in motif-local coordinates ("up" = outward): filled when [strokeWidth] is 0. */
private class Part(val path: Path, val color: Color, val strokeWidth: Float = 0f)

private class Motif(
    val x: Float,
    val y: Float,
    val rotation: Float,
    val delayMs: Float,
    val durationMs: Float,
    val sway: Float,
    val parts: List<Part>
)

private class Scene(val motifs: List<Motif>, val cx: Float, val cy: Float, val ringRadius: Float)

@Composable
fun RickshawSplash(onFinished: () -> Unit) {
    val motion = rememberSystemAnimationsEnabled()
    val time = remember { Animatable(if (motion) 0f else REDUCED_START_MS) }
    LaunchedEffect(Unit) {
        val start = time.value
        time.animateTo(TOTAL_MS, tween((TOTAL_MS - start).toInt(), easing = LinearEasing))
        onFinished()
    }
    // The lattice only fades in, so its layer stops redrawing after 0.6 s.
    val latticeAlpha by remember { derivedStateOf { smooth(time.value / 600f) } }

    val c = Khata.colors
    val logo = painterResource(R.mipmap.ic_launcher_foreground)
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val out = smooth((time.value - 2950f) / 450f)
                alpha = 1f - out
                scaleX = 1f + out * 0.06f
                scaleY = 1f + out * 0.06f
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onFinished() }
    ) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val scene = remember(wPx, hPx) { buildScene(wPx, hPx) }

        // Layer 1: background with a faint truck-art diamond lattice
        Canvas(modifier = Modifier.fillMaxSize().graphicsLayer()) {
            drawRect(Ink.bg)
            drawLattice(latticeAlpha)
        }

        // Layer 2: the painting, then the seal and logo
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = time.value
            val sway = sin(t / 650f)
            val cx = scene.cx
            val cy = scene.cy

            // Gold circle and its ring of dots sweep round
            val ring = smooth((t - 900f) / 700f)
            if (ring > 0f) {
                val r = scene.ringRadius
                drawArc(
                    color = c.foil, startAngle = -90f, sweepAngle = 360f * ring, useCenter = false,
                    topLeft = Offset(cx - r, cy - r), size = Size(r * 2, r * 2), style = Stroke(2.dp.toPx())
                )
                val dots = listOf(Ink.red, Ink.orange, Ink.yellow, Ink.orange)
                val n = 56
                val shown = (n * ring).toInt()
                for (i in 0 until shown) {
                    val a = i.toFloat() / n * 2f * PI.toFloat() - PI.toFloat() / 2f
                    val dr = r - 7.dp.toPx()
                    drawCircle(
                        dots[i % 4], radius = (if (i % 2 == 0) 2.4f else 1.6f) * density.density,
                        center = Offset(cx + cos(a) * dr, cy + sin(a) * dr)
                    )
                }
            }

            // Everything blooms slightly outward when the logo arrives
            val bloom = 1f + smooth((t - 1500f) / 700f) * 0.12f
            withTransform({ scale(bloom, bloom, pivot = Offset(cx, cy)) }) {
                scene.motifs.forEach { drawMotif(it, t, sway) }
            }

            val rp = smooth((t - 1500f) / 700f)
            if (rp > 0f) {
                drawRect(Ink.bg.copy(alpha = 0.68f * rp))
                val r = size.width * 0.24f * back((t - 1500f) / 650f)
                if (r > 1f) {
                    val center = Offset(cx, cy)
                    drawCircle(Brush.radialGradient(listOf(c.cover, c.coverDeep), center, r), radius = r, center = center)

                    val sweep = smooth((t - 1700f) / 600f)
                    val r1 = r + 8.dp.toPx()
                    drawArc(
                        color = c.foil, startAngle = -90f, sweepAngle = 360f * sweep, useCenter = false,
                        topLeft = Offset(cx - r1, cy - r1), size = Size(r1 * 2, r1 * 2), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val r2 = r + 16.dp.toPx()
                    drawArc(
                        color = c.foil.copy(alpha = 0.7f), startAngle = 90f, sweepAngle = 360f * sweep, useCenter = false,
                        topLeft = Offset(cx - r2, cy - r2), size = Size(r2 * 2, r2 * 2),
                        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx())))
                    )

                    val lp = back((t - 1850f) / 550f)
                    if (lp > 0f) {
                        val clip = Path().apply { addOval(Rect(center, max(0f, r - 2f))) }
                        clipPath(clip) {
                            val l = r * 2f * 1.9f * min(1f, lp)
                            translate(cx - l / 2f, cy - l / 2f) {
                                with(logo) { draw(Size(l, l), alpha = min(1f, lp)) }
                            }
                        }
                    }
                }
            }
        }

        // Name under the gold circle
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = maxWidth * (0.47f * 1.12f) + 46.dp)
                .graphicsLayer {
                    val tp = smooth((time.value - 2150f) / 500f)
                    alpha = tp
                    translationY = (1f - tp) * 12.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "হিসাববন্ধু",
                style = TextStyle(fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 34.sp),
                color = c.foil,
                textAlign = TextAlign.Center
            )
            Text(
                text = "আপনার ডিজিটাল খাতা",
                style = TextStyle(fontFamily = HindSiliguri, fontWeight = FontWeight.Medium, fontSize = 14.sp),
                color = Ink.cream.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )
        }
    }
}

// ─── Easing ─────────────────────────────────────────────────────────────────

private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Ease-out with a small overshoot, so motifs "pop" into place. */
private fun back(x: Float): Float {
    val t = x.coerceIn(0f, 1f) - 1f
    val k = 1.7f
    return 1f + (k + 1f) * t * t * t + k * t * t
}

// ─── Drawing ────────────────────────────────────────────────────────────────

private fun DrawScope.drawLattice(alpha: Float) {
    if (alpha <= 0f) return
    val st = size.width * 0.09f
    val diamond = Path()
    var y = 0f
    var row = 0
    while (y < size.height + st) {
        var x = if (row % 2 == 1) st / 2f else 0f
        while (x < size.width + st) {
            diamond.moveTo(x, y - st * 0.18f)
            diamond.lineTo(x + st * 0.1f, y)
            diamond.lineTo(x, y + st * 0.18f)
            diamond.lineTo(x - st * 0.1f, y)
            diamond.close()
            x += st
        }
        y += st / 2f
        row++
    }
    drawPath(diamond, Ink.teal, alpha = alpha)
}

private fun DrawScope.drawMotif(m: Motif, t: Float, sway: Float) {
    val p = back((t - m.delayMs) / m.durationMs)
    if (p <= 0.001f) return
    withTransform({
        translate(m.x, m.y)
        rotate(degrees = (m.rotation + sway * m.sway) * DEG, pivot = Offset.Zero)
        scale(p, p, pivot = Offset.Zero)
    }) {
        m.parts.forEach { part ->
            if (part.strokeWidth > 0f) {
                drawPath(part.path, part.color, style = Stroke(part.strokeWidth, cap = StrokeCap.Round))
            } else {
                drawPath(part.path, part.color)
            }
        }
    }
}

// ─── Scene (geometry computed once) ─────────────────────────────────────────

private fun buildScene(w: Float, h: Float): Scene {
    val cx = w / 2f
    val cy = h / 2f
    val ringR = w * 0.47f
    val m = ArrayList<Motif>()
    fun add(x: Float, y: Float, rot: Float, delay: Float, dur: Float, parts: List<Part>, sway: Float = 0f) {
        m += Motif(x, y, rot, delay, dur, sway, parts)
    }
    fun polar(r: Float, a: Float) = Offset(cx + sin(a) * r, cy - cos(a) * r)
    val halfPi = PI.toFloat() / 2f

    // Folk mandala: four axes plus diagonals
    for (k in 0 until 4) {
        val a = k * halfPi
        for (s in listOf(-1f, 1f)) {
            val b = a + s * 0.42f
            val p = polar(w * 0.09f, b)
            add(p.x, p.y, b, 350f, 500f, leaf(w * 0.11f, Ink.green, Ink.lime), 0.05f)
        }
        polar(w * 0.14f, a).let { add(it.x, it.y, a, 550f, 600f, tulip(w * 0.15f)) }
        polar(w * 0.38f, a).let { add(it.x, it.y, a, 950f, 550f, bud(w * 0.07f), 0.08f) }
        for (s in listOf(-1f, 1f)) {
            val b = a + s * 0.33f
            val p = polar(w * 0.34f, b)
            add(p.x, p.y, b + s * 0.4f, 900f, 550f, leaf(w * 0.08f, Ink.cyan, Ink.white), 0.06f)
        }
        val d = a + halfPi / 2f
        polar(w * 0.11f, d).let { add(it.x, it.y, d, 450f, 500f, leaf(w * 0.08f, Ink.darkGreen, Ink.lime)) }
        polar(w * 0.22f, d).let { add(it.x, it.y, d, 700f, 600f, carnation(w * 0.1f)) }
        for (s in listOf(-1f, 1f)) {
            val p = polar(w * 0.3f, d + s * 0.28f)
            add(p.x, p.y, d + s * 1.3f, 1000f, 500f, paisley(w * 0.06f), 0.07f)
        }
        polar(w * 0.39f, d).let { add(it.x, it.y, d, 1050f, 450f, daisy(w * 0.03f, Ink.red, Ink.maroon)) }
    }
    add(cx, cy, 0f, 200f, 600f, rosette(w * 0.09f))

    // Top and bottom leafy borders
    for (y in listOf(h * 0.09f, h * 0.91f)) {
        add(cx, y, 0f, 700f, 550f, daisy(w * 0.055f, Ink.pink, Ink.red))
        for (s in listOf(-1f, 1f)) {
            add(cx + s * w * 0.07f, y, s * halfPi, 800f, 500f, sprig(w * 0.16f))
            add(cx + s * w * 0.33f, y, s * halfPi, 950f, 500f, bud(w * 0.06f))
        }
    }
    // Dotted side borders
    for (j in 0 until 14) {
        val y = h * (0.16f + j * 0.68f / 13f)
        for (x in listOf(w * 0.05f, w * 0.95f)) {
            val parts = if (j % 2 == 1) ringDot(w * 0.014f) else listOf(Part(petal(w * 0.03f, w * 0.012f, -w * 0.015f), Ink.white))
            add(x, y, 0f, 150f + abs(j - 6.5f) * 40f, 350f, parts)
        }
    }
    // Panels between the borders and the mandala: carnation on a leafy stem, buds and paisleys
    val top = h * 0.09f
    val ringTop = cy - ringR
    val span = ringTop - top
    for (dir in listOf(-1f, 1f)) {
        val my = if (dir < 0f) (top + ringTop) / 2f else h - (top + ringTop) / 2f
        val rot = if (dir < 0f) 0f else PI.toFloat()
        add(cx, my - dir * span * 0.12f, rot, 1150f, 500f, stem(span * 0.5f), 0.03f)
        add(cx, my + dir * span * 0.2f, rot, 1250f, 500f, carnation(w * 0.09f), 0.04f)
        for (s in listOf(-1f, 1f)) {
            add(cx + s * w * 0.06f, my - dir * span * 0.05f, rot + s * 1.0f, 1200f, 500f, leaf(w * 0.08f, Ink.green, Ink.lime), 0.05f)
            add(cx + s * w * 0.21f, my, rot + s * 0.5f, 1250f, 500f, bud(w * 0.06f), 0.08f)
            add(cx + s * w * 0.34f, my + dir * span * 0.05f, rot + s * 0.25f, 1300f, 450f, paisley(w * 0.06f), 0.05f)
            add(cx + s * w * 0.13f, my - dir * span * 0.3f, 0f, 1300f, 400f, ringDot(w * 0.014f))
        }
    }
    for ((fx, fy) in listOf(0.17f to 0.17f, 0.83f to 0.17f, 0.17f to 0.83f, 0.83f to 0.83f)) {
        add(w * fx, h * fy, 0f, 1100f, 450f, daisy(w * 0.025f, Ink.rose, Ink.pink))
    }
    return Scene(m, cx, cy, ringR)
}

// ─── Motifs (local coordinates, pointing up) ────────────────────────────────

/** Big layered tulip (orange outer petals, pink heart, red inner petals, white seeds). */
private fun tulip(s: Float): List<Part> = listOf(
    Part(petal(s, s * 0.55f).moved(0f, 0f, -0.55f), Ink.orange),
    Part(petal(s, s * 0.55f).moved(0f, 0f, 0.55f), Ink.orange),
    Part(petal(s * 1.15f, s * 0.5f), Ink.pink),
    Part(petal(s * 0.8f, s * 0.32f).moved(0f, -s * 0.05f, -0.35f), Ink.red),
    Part(petal(s * 0.8f, s * 0.32f).moved(0f, -s * 0.05f, 0.35f), Ink.red),
    Part(petal(s * 0.75f, s * 0.2f, s * 0.05f), Ink.yellow),
    Part(circle(0f, -s * 0.55f, s * 0.05f), Ink.white),
    Part(circle(0f, -s * 0.38f, s * 0.04f), Ink.white),
    Part(circle(0f, -s * 0.22f, s * 0.035f), Ink.white)
)

/** Fan flower: pink fan with a white serrated rim and a green calyx. */
private fun carnation(s: Float): List<Part> {
    val rim = Path()
    val body = Path()
    val inner = Path()
    val n = 11
    for (i in 0 until n) {
        val a = -1.25f + i * 2.5f / (n - 1)
        rim.addPath(petal(s * 1.05f, s * 0.17f).moved(0f, 0f, a))
        body.addPath(petal(s * 0.9f, s * 0.15f).moved(0f, 0f, a))
        inner.addPath(petal(s * 0.55f, s * 0.12f).moved(0f, 0f, a))
    }
    val calyx = Path().apply {
        moveTo(-s * 0.35f, 0f)
        quadraticBezierTo(0f, s * 0.55f, s * 0.35f, 0f)
        quadraticBezierTo(0f, s * 0.15f, -s * 0.35f, 0f)
        close()
    }
    return listOf(
        Part(rim, Ink.white), Part(body, Ink.pink), Part(inner, Ink.red),
        Part(calyx, Ink.green), Part(circle(0f, -s * 0.05f, s * 0.09f), Ink.yellow)
    )
}

/** Red tulip bud with two cyan leaves and a short stem. */
private fun bud(s: Float): List<Part> = listOf(
    Part(petal(s, s * 0.28f).moved(0f, s * 0.15f, -0.75f), Ink.cyan),
    Part(petal(s, s * 0.28f).moved(0f, s * 0.15f, 0.75f), Ink.cyan),
    Part(petal(s * 0.8f, s * 0.42f), Ink.red),
    Part(petal(s * 0.45f, s * 0.18f).moved(0f, -s * 0.12f, 0f), Ink.white),
    Part(petal(s * 0.3f, s * 0.1f).moved(0f, -s * 0.15f, 0f), Ink.red),
    Part(Path().apply { moveTo(0f, 0f); lineTo(0f, s * 0.6f) }, Ink.darkGreen, s * 0.08f)
)

private fun leaf(s: Float, color: Color, vein: Color): List<Part> = listOf(
    Part(petal(s, s * 0.28f), color),
    Part(Path().apply { moveTo(0f, -s * 0.08f); quadraticBezierTo(s * 0.05f, -s * 0.5f, 0f, -s * 0.88f) }, vein, s * 0.04f)
)

/** Green paisley swirl with a row of yellow dots. */
private fun paisley(s: Float): List<Part> {
    val curl = Path().apply {
        moveTo(0f, 0f)
        cubicTo(s * 0.6f, -s * 0.2f, s * 0.7f, -s * 0.9f, s * 0.2f, -s * 1.0f)
        cubicTo(-s * 0.1f, -s * 1.05f, -s * 0.15f, -s * 0.75f, s * 0.1f, -s * 0.72f)
    }
    val parts = arrayListOf(Part(curl, Ink.green, s * 0.16f), Part(curl, Ink.lime, s * 0.05f))
    for (i in 1 until 6) {
        val t = i / 6f
        parts += Part(circle(s * 0.75f * sin(t * 3f) * 0.6f, -s * t + s * 0.05f, s * 0.035f), Ink.yellow)
    }
    return parts
}

/** Blue eight-petal centre flower. */
private fun rosette(s: Float): List<Part> {
    val outer = Path()
    val mid = Path()
    val dots = Path()
    for (i in 0 until 8) {
        val a = i / 8f * 2f * PI.toFloat()
        outer.addPath(petal(s, s * 0.42f, s * 0.1f).moved(0f, 0f, a))
        mid.addPath(petal(s * 0.7f, s * 0.25f, s * 0.15f).moved(0f, 0f, a))
        dots.addPath(circle(sin(a) * s * 0.85f, -cos(a) * s * 0.85f, s * 0.045f))
    }
    return listOf(
        Part(outer, Ink.blue), Part(mid, Ink.sky), Part(dots, Ink.white),
        Part(circle(0f, 0f, s * 0.3f), Ink.teal), Part(circle(0f, 0f, s * 0.22f), Ink.orange),
        Part(circle(0f, 0f, s * 0.12f), Ink.red), Part(circle(0f, 0f, s * 0.05f), Ink.yellow)
    )
}

private fun daisy(s: Float, color: Color, ring: Color): List<Part> {
    val petals = Path()
    for (i in 0 until 16) petals.addPath(petal(s, s * 0.16f, s * 0.15f).moved(0f, 0f, i / 16f * 2f * PI.toFloat()))
    return listOf(Part(petals, color), Part(circle(0f, 0f, s * 0.3f), ring), Part(circle(0f, 0f, s * 0.16f), Ink.yellow))
}

private fun ringDot(s: Float): List<Part> = listOf(
    Part(circle(0f, 0f, s), Ink.rose), Part(circle(0f, 0f, s * 0.6f), Ink.bg), Part(circle(0f, 0f, s * 0.3f), Ink.rose)
)

/** Stem with alternating green / cyan leaf pairs (border bands). */
private fun sprig(s: Float): List<Part> {
    val parts = arrayListOf(Part(Path().apply { moveTo(0f, 0f); quadraticBezierTo(s * 0.1f, -s * 0.5f, 0f, -s) }, Ink.green, s * 0.05f))
    for (i in 0 until 4) {
        val y = -s * (0.25f + i * 0.2f)
        parts += Part(petal(s * 0.35f, s * 0.09f).moved(0f, y, -0.9f), if (i % 2 == 1) Ink.cyan else Ink.green)
        parts += Part(petal(s * 0.35f, s * 0.09f).moved(0f, y, 0.9f), if (i % 2 == 1) Ink.green else Ink.cyan)
    }
    return parts
}

/** Upright stem centred on the origin with three leaf pairs. */
private fun stem(len: Float): List<Part> {
    val parts = arrayListOf(
        Part(Path().apply { moveTo(0f, len / 2f); quadraticBezierTo(len * 0.06f, 0f, 0f, -len / 2f) }, Ink.green, len * 0.04f)
    )
    for (i in 0 until 3) {
        val y = len * (0.3f - i * 0.25f)
        parts += Part(petal(len * 0.3f, len * 0.07f).moved(0f, y, -0.8f), if (i % 2 == 1) Ink.cyan else Ink.lime)
        parts += Part(petal(len * 0.3f, len * 0.07f).moved(0f, y, 0.8f), if (i % 2 == 1) Ink.lime else Ink.cyan)
    }
    return parts
}

// ─── Shapes ─────────────────────────────────────────────────────────────────

private const val DEG = (180.0 / PI).toFloat()

/** Pointed petal pointing up, starting [off] above the origin. */
private fun petal(len: Float, wid: Float, off: Float = 0f): Path = Path().apply {
    moveTo(0f, -off)
    quadraticBezierTo(wid, -off - len * 0.5f, 0f, -off - len)
    quadraticBezierTo(-wid, -off - len * 0.5f, 0f, -off)
    close()
}

private fun circle(x: Float, y: Float, r: Float) = Path().apply { addOval(Rect(Offset(x, y), r)) }

/** Rotates this path by [angle] radians about the origin, then moves it to ([x],[y]). */
private fun Path.moved(x: Float, y: Float, angle: Float): Path {
    transform(Matrix().apply { translate(x, y); rotateZ(angle * DEG) })
    return this
}
