package com.example.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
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
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/*
 * Launch animation in Bangladeshi rickshaw-painting style.
 *
 *   0.0 – 1.6 s  a dense, mirror-symmetric painting blooms outward from the centre:
 *                swirling multicolour strokes, red daisies, yellow tulips, red lilies, peacocks
 *   1.5 – 2.4 s  a crimson wax seal grows in the middle, gold rings draw around it, the logo appears
 *   2.2 – 2.9 s  "হিসাববন্ধু" fades in
 *   2.95 – 3.4 s the whole splash fades away into the app
 *
 * Tap anywhere to skip. With "Remove animations" turned on it only shows the logo briefly.
 */

private object Ink {
    val bg = Color(0xFF0B0A10)
    val red = Color(0xFFE5322D)
    val redLight = Color(0xFFF25A3C)
    val yellow = Color(0xFFFFD23F)
    val orange = Color(0xFFFF8C1A)
    val blue = Color(0xFF2E8BFF)
    val cyan = Color(0xFF1FB5D6)
    val green = Color(0xFF1F9D55)
    val purple = Color(0xFF7B3FBF)
    val magenta = Color(0xFFD9368B)
    val cream = Color(0xFFFBEFD9)
    val maroon = Color(0xFF6B100E)
}

private const val TOTAL_MS = 3400f
private const val REDUCED_START_MS = 2300f
private const val FAN_DONE_MS = 1700f

/** A drawable piece in motif-local coordinates: filled when [strokeWidth] is 0. */
private class Part(val path: Path, val color: Color, val strokeWidth: Float = 0f)

/** A flower / peacock / swirl placed on the left half (mirrored onto the right half). */
private class Motif(
    val x: Float,
    val y: Float,
    val rotation: Float,
    val sway: Float,
    val delayMs: Float,
    val parts: List<Part>
)

private class Scene(val fans: List<Motif>, val flowers: List<Motif>)

@Composable
fun RickshawSplash(onFinished: () -> Unit) {
    val motion = rememberSystemAnimationsEnabled()
    val time = remember { Animatable(if (motion) 0f else REDUCED_START_MS) }
    LaunchedEffect(Unit) {
        val start = time.value
        time.animateTo(TOTAL_MS, tween((TOTAL_MS - start).toInt(), easing = LinearEasing))
        onFinished()
    }
    // The swirl layer stops changing after it has painted in, so it stops redrawing.
    val fanTime by remember { derivedStateOf { min(time.value, FAN_DONE_MS) } }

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
        val scene = remember(wPx, hPx) { buildScene(wPx, hPx, density.density) }
        val sealRadiusDp = maxWidth * 0.26f

        // Layer 1: swirling strokes (cached once painted)
        Canvas(modifier = Modifier.fillMaxSize().graphicsLayer()) {
            drawRect(Ink.bg)
            val t = fanTime
            drawMirrored { scene.fans.forEach { drawMotif(it, t, sway = 0f, durationMs = 650f) } }
        }

        // Layer 2: flowers, peacocks, centre split, seal and logo
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = time.value
            val sway = sin(t / 700f)
            drawMirrored { scene.flowers.forEach { drawMotif(it, t, sway, durationMs = 600f) } }

            val cx = size.width / 2f
            val cy = size.height / 2f
            drawRect(Ink.bg, topLeft = Offset(cx - 3.dp.toPx(), 0f), size = Size(6.dp.toPx(), size.height))

            val rp = smooth((t - 1500f) / 700f)
            if (rp > 0f) {
                drawRect(Ink.bg.copy(alpha = 0.72f * rp))
                val r = size.width * 0.26f * back((t - 1500f) / 650f)
                if (r > 1f) {
                    val center = Offset(cx, cy)
                    drawCircle(Brush.radialGradient(listOf(c.cover, c.coverDeep), center, r), radius = r, center = center)

                    val ring = smooth((t - 1700f) / 600f)
                    val r1 = r + 8.dp.toPx()
                    drawArc(
                        color = c.foil, startAngle = -90f, sweepAngle = 360f * ring, useCenter = false,
                        topLeft = Offset(cx - r1, cy - r1), size = Size(r1 * 2, r1 * 2), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val r2 = r + 16.dp.toPx()
                    drawArc(
                        color = c.foil.copy(alpha = 0.7f), startAngle = 90f, sweepAngle = 360f * ring, useCenter = false,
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

        // Name under the seal
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = sealRadiusDp + 62.dp)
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

/** Ease-out with a small overshoot (things "pop" into place). */
private fun back(x: Float): Float {
    val t = x.coerceIn(0f, 1f) - 1f
    val k = 1.7f
    return 1f + (k + 1f) * t * t * t + k * t * t
}

// ─── Drawing ────────────────────────────────────────────────────────────────

/** Draws [block] on the left half and again mirrored onto the right half. */
private inline fun DrawScope.drawMirrored(block: DrawScope.() -> Unit) {
    block()
    withTransform({
        translate(left = size.width)
        scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
    }) { block() }
}

private fun DrawScope.drawMotif(m: Motif, t: Float, sway: Float, durationMs: Float) {
    val p = back((t - m.delayMs) / durationMs)
    if (p <= 0.001f) return
    withTransform({
        translate(m.x, m.y)
        rotate(degrees = ((m.rotation + sway * m.sway) * 180f / PI).toFloat(), pivot = Offset.Zero)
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

// ─── Scene building (geometry is computed once) ─────────────────────────────

private fun buildScene(w: Float, h: Float, density: Float): Scene {
    val rnd = Random(7)
    val half = w / 2f
    val cx = w / 2f
    val cy = h / 2f
    val maxD = hypot(cx, cy)
    fun delayFor(x: Float, y: Float, extra: Float) = extra + hypot(x - cx, y - cy) / maxD * 700f

    val palettes = listOf(
        listOf(Ink.blue, Ink.cyan, Ink.green, Ink.purple, Ink.red),
        listOf(Ink.purple, Ink.magenta, Ink.red, Ink.orange, Ink.yellow),
        listOf(Ink.green, Ink.cyan, Ink.blue, Ink.yellow, Ink.red),
        listOf(Ink.red, Ink.orange, Ink.yellow, Ink.green, Ink.blue)
    )

    val fans = ArrayList<Motif>()
    val cols = 3
    val rows = 8
    for (i in 0 until rows) for (j in 0 until cols) {
        val x = (j + 0.5f + (rnd.nextFloat() - 0.5f) * 0.5f) * half / cols
        val y = (i + 0.5f + (rnd.nextFloat() - 0.5f) * 0.5f) * h / rows
        val radius = w * (0.15f + rnd.nextFloat() * 0.05f)
        val colors = palettes[rnd.nextInt(palettes.size)]
        val curl = (if (rnd.nextBoolean()) -1f else 1f) * (0.55f + rnd.nextFloat() * 0.35f)
        fans += Motif(x, y, rnd.nextFloat() * 6.28f, 0f, delayFor(x, y, 0f), fanParts(radius, colors, curl, density))
    }

    val kinds = listOf("daisy", "tulip", "lily", "daisy", "tulip", "lily", "tulip", "daisy", "lily", "tulip", "daisy", "tulip", "peacock", "peacock")
    val flowers = ArrayList<Motif>()
    kinds.forEachIndexed { k, kind ->
        val x: Float
        val y: Float
        if (kind == "peacock") {
            x = half * 0.45f
            y = h * (if (k == 12) 0.2f else 0.8f)
        } else {
            x = half * (0.18f + ((k * 37) % 10) / 10f * 0.66f + (rnd.nextFloat() - 0.5f) * 0.1f)
            y = h * (0.05f + k / 11f * 0.9f + (rnd.nextFloat() - 0.5f) * 0.04f)
        }
        val s = w * (if (kind == "peacock") 0.25f else 0.085f + rnd.nextFloat() * 0.04f)
        val rot = rnd.nextFloat() * 6.28f
        val (parts, rotation, sway) = when (kind) {
            "daisy" -> Triple(daisyParts(s), rot, 0.15f)
            "lily" -> Triple(lilyParts(s), rot, 0.1f)
            "tulip" -> Triple(tulipParts(s), (rot % 1.2f) - 0.6f, 0.12f)
            else -> Triple(peacockParts(s), 0f, 0.04f)
        }
        flowers += Motif(x, y, rotation, sway, delayFor(x, y, 350f), parts)
    }
    return Scene(fans, flowers)
}

/** Swirl: long curved comma strokes radiating from a centre, coloured in bands, with a small rosette. */
private fun fanParts(r: Float, colors: List<Color>, curl: Float, density: Float): List<Part> {
    val n = 34
    val thick = HashMap<Color, Path>()
    val thin = HashMap<Color, Path>()
    for (k in 0 until n) {
        val a = k.toFloat() / n * 2f * PI.toFloat()
        val ca = cos(a)
        val sa = sin(a)
        val col = colors[(k.toFloat() / n * colors.size * 2).toInt() % colors.size]
        for (j in 0..1) {
            val r0 = r * (0.2f + j * 0.06f)
            val r1 = r * (0.95f - j * 0.12f)
            val mid = (r0 + r1) / 2f
            val off = curl * r * 0.32f
            val path = (if (j == 0) thick else thin).getOrPut(col) { Path() }
            path.moveTo(ca * r0, sa * r0)
            path.quadraticBezierTo(ca * mid - sa * off, sa * mid + ca * off, cos(a + curl * 0.5f) * r1, sin(a + curl * 0.5f) * r1)
        }
    }
    val parts = ArrayList<Part>()
    thick.forEach { (col, path) -> parts += Part(path, col, 2.6f * density) }
    thin.forEach { (col, path) -> parts += Part(path, col, 1.6f * density) }
    parts += Part(circle(0f, 0f, r * 0.15f), Ink.bg)
    parts += Part(circle(0f, 0f, r * 0.11f), colors[0])
    parts += Part(circle(0f, 0f, r * 0.05f), Ink.yellow)
    return parts
}

private fun daisyParts(s: Float): List<Part> {
    val parts = ArrayList<Part>()
    for (i in 0 until 16) parts += Part(petal(i / 16f * 2f * PI.toFloat(), s, s * 0.16f), if (i % 2 == 0) Ink.redLight else Ink.red)
    parts += Part(circle(0f, 0f, s * 0.22f), Ink.maroon)
    parts += Part(circle(0f, 0f, s * 0.1f), Ink.yellow)
    return parts
}

private fun lilyParts(s: Float): List<Part> {
    val parts = ArrayList<Part>()
    for (i in 0 until 6) {
        val a = i / 6f * 2f * PI.toFloat()
        parts += Part(petal(a, s * 1.1f, s * 0.28f), Ink.red)
        parts += Part(petal(a, s * 0.7f, s * 0.1f), Ink.orange)
    }
    parts += Part(circle(0f, 0f, s * 0.12f), Ink.yellow)
    return parts
}

private fun tulipParts(s: Float): List<Part> = listOf(
    Part(petal(-0.5f, s * 1.1f, s * 0.42f), Ink.orange),
    Part(petal(0.5f, s * 1.1f, s * 0.42f), Ink.orange),
    Part(petal(0f, s * 1.25f, s * 0.5f), Ink.yellow),
    Part(ellipse(0f, -s * 0.45f, s * 0.12f, s * 0.2f, 0f), Ink.red)
)

private fun peacockParts(s: Float): List<Part> {
    val parts = ArrayList<Part>()
    // Tail: a fan of feather eyes
    for (i in 0 until 5) {
        val a = -2.6f + i * 0.32f
        val ex = cos(a) * s * 0.95f
        val ey = sin(a) * s * 0.95f
        val rot = a + PI.toFloat() / 2f
        fun along(d: Float) = Offset(ex - sin(rot) * d, ey + cos(rot) * d)
        val o1 = along(s * 0.02f)
        val o2 = along(s * 0.04f)
        val o3 = along(s * 0.05f)
        parts += Part(ellipse(ex, ey, s * 0.2f, s * 0.3f, rot), Ink.purple)
        parts += Part(ellipse(o1.x, o1.y, s * 0.14f, s * 0.21f, rot), Ink.magenta)
        parts += Part(ellipse(o2.x, o2.y, s * 0.09f, s * 0.13f, rot), Ink.orange)
        parts += Part(ellipse(o3.x, o3.y, s * 0.045f, s * 0.07f, rot), Ink.yellow)
    }
    // Body
    parts += Part(ellipse(s * 0.05f, 0f, s * 0.32f, s * 0.2f, -0.4f), Ink.blue)
    parts += Part(ellipse(s * 0.1f, s * 0.02f, s * 0.22f, s * 0.12f, -0.4f), Ink.purple)
    // Neck, head, beak, eye
    parts += Part(
        Path().apply {
            moveTo(s * 0.25f, -s * 0.12f)
            quadraticBezierTo(s * 0.45f, -s * 0.25f, s * 0.38f, -s * 0.45f)
        },
        Ink.blue, s * 0.09f
    )
    parts += Part(circle(s * 0.38f, -s * 0.48f, s * 0.08f), Ink.blue)
    parts += Part(
        Path().apply {
            moveTo(s * 0.45f, -s * 0.5f)
            lineTo(s * 0.56f, -s * 0.47f)
            lineTo(s * 0.45f, -s * 0.44f)
            close()
        },
        Ink.orange
    )
    parts += Part(circle(s * 0.4f, -s * 0.5f, s * 0.022f), Ink.cream)
    // Crest
    for (i in 0 until 3) {
        val tx = s * (0.3f + i * 0.06f)
        parts += Part(Path().apply { moveTo(s * 0.37f, -s * 0.55f); lineTo(tx, -s * 0.68f) }, Ink.purple, s * 0.015f)
        parts += Part(circle(tx, -s * 0.69f, s * 0.022f), Ink.yellow)
    }
    return parts
}

// ─── Shapes ─────────────────────────────────────────────────────────────────

private fun rotated(x: Float, y: Float, a: Float) = Offset(x * cos(a) - y * sin(a), x * sin(a) + y * cos(a))

/** Pointed petal growing from the origin, rotated by [angle] (radians; 0 = pointing up). */
private fun petal(angle: Float, len: Float, wid: Float): Path {
    val c1 = rotated(wid, -len * 0.5f, angle)
    val tip = rotated(0f, -len, angle)
    val c2 = rotated(-wid, -len * 0.5f, angle)
    return Path().apply {
        moveTo(0f, 0f)
        quadraticBezierTo(c1.x, c1.y, tip.x, tip.y)
        quadraticBezierTo(c2.x, c2.y, 0f, 0f)
        close()
    }
}

private fun circle(x: Float, y: Float, r: Float) = Path().apply { addOval(Rect(Offset(x, y), r)) }

/** Ellipse centred at ([cx],[cy]) with radii ([rx],[ry]) rotated by [angle] radians. */
private fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, angle: Float): Path {
    val path = Path()
    val segments = 28
    for (i in 0..segments) {
        val t = i.toFloat() / segments * 2f * PI.toFloat()
        val p = rotated(cos(t) * rx, sin(t) * ry, angle)
        if (i == 0) path.moveTo(cx + p.x, cy + p.y) else path.lineTo(cx + p.x, cy + p.y)
    }
    path.close()
    return path
}
