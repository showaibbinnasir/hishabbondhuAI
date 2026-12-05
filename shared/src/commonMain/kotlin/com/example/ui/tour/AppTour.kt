package com.example.ui.tour

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.platform.KeyValueStore
import com.example.platform.PlatformBackHandler
import com.example.platform.rememberSystemAnimationsEnabled
import com.example.ui.components.localDigits
import com.example.ui.components.t
import com.example.ui.theme.HindSiliguri
import com.example.ui.theme.Khata
import com.example.ui.theme.LedgerMono
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * App tour for first-time users.
 *
 * A dimmed overlay with a moving spotlight walks through the real app: the voice seal, the
 * dashboard summary, quick actions, manual entry, the day book, the dues ledger, reports, the
 * language switch and settings. Each step's card plays a short looping animation showing how
 * that feature works. Shown once (after the launch animation); it can be replayed from Settings.
 */

// ─── Targets: parts of the real UI the spotlight can point at ──────────────

class TourTargets {
    internal val rects = mutableStateMapOf<String, Rect>()
}

val LocalTourTargets = staticCompositionLocalOf<TourTargets?> { null }

/** Marks this element as a tour spotlight target called [key]. No effect when no tour is present. */
fun Modifier.tourTarget(key: String): Modifier = composed {
    val targets = LocalTourTargets.current
    if (targets == null) {
        Modifier
    } else {
        DisposableEffect(key, targets) { onDispose { targets.rects.remove(key) } }
        Modifier.onGloballyPositioned { targets.rects[key] = it.boundsInRoot() }
    }
}

// ─── Controller ────────────────────────────────────────────────────────────

class AppTourController(private val store: KeyValueStore) {
    var active by mutableStateOf(false)
        private set
    var step by mutableIntStateOf(0)
        internal set

    val seen: Boolean get() = store.getBoolean(KEY_SEEN, false)

    fun start() {
        step = 0
        active = true
    }

    fun finish() {
        active = false
        store.edit { putBoolean(KEY_SEEN, true) }
    }

    private companion object {
        const val KEY_SEEN = "tour_seen_v1"
    }
}

val LocalAppTour = staticCompositionLocalOf<AppTourController?> { null }

// ─── Steps ─────────────────────────────────────────────────────────────────

private enum class Demo { Welcome, Voice, Summary, Quick, Entry, DayBook, Dues, Reports, Language, Security, Finish }

private class TourStep(
    val target: String?,
    val tab: Int?,
    val titleBn: String,
    val titleEn: String,
    val bodyBn: String,
    val bodyEn: String,
    val demo: Demo
)

private val Steps = listOf(
    TourStep(
        null, 0,
        "হিসাববন্ধুতে স্বাগতম", "Welcome to HisabBondhu",
        "আপনার দোকানের লাল খাতা, এখন ফোনে। চলুন এক মিনিটে দেখে নিই কীভাবে সব কাজ করে।",
        "Your shop's red ledger, now on your phone. Let's see how everything works in a minute.",
        Demo.Welcome
    ),
    TourStep(
        "voice", 0,
        "বলুন, হিসাব হবে", "Just say it",
        "লাল সিলে চাপ দিয়ে বাংলা বা ইংরেজিতে বলুন। কে, কত টাকা, কীভাবে পেমেন্ট আর কত বাকি, অ্যাপ নিজেই বুঝে খাতায় লিখবে।",
        "Tap the red seal and speak in Bangla or English. The app works out who, how much, how it was paid and what's due, then writes it down.",
        Demo.Voice
    ),
    TourStep(
        "hero", 0,
        "এক নজরে দোকানের অবস্থা", "Your shop at a glance",
        "নিট লাভ, নগদ ব্যালেন্স আর আদায় বাকি এখানে সবসময় হালনাগাদ থাকে। নিচের ট্যাবে আজ, গতকাল, ৭ দিন বা এই মাস বেছে নিন।",
        "Net profit, cash balance and money still owed stay up to date here. Use the tabs below to switch between today, yesterday, 7 days or this month.",
        Demo.Summary
    ),
    TourStep(
        "quick", 0,
        "দ্রুত কাজ", "Quick actions",
        "এক চাপে বিক্রি বা খরচ লিখুন, পণ্যের স্টক দেখুন, বা বাকির খাতা খুলুন।",
        "One tap to record a sale or expense, check product stock, or open the dues ledger.",
        Demo.Quick
    ),
    TourStep(
        "fab", 0,
        "হাতে লিখে এন্ট্রি", "Type an entry",
        "কথা বলতে না চাইলে \"নতুন এন্ট্রি\" চাপুন। পণ্য, দাম আর পেমেন্ট বেছে সংরক্ষণ করুন। বিক্রি হলে স্টক নিজে থেকেই কমবে।",
        "Prefer typing? Tap \"New entry\", pick the product, price and payment, and save. Sales reduce stock automatically.",
        Demo.Entry
    ),
    TourStep(
        "tab1", 1,
        "লেনদেনের খাতা", "Day book",
        "সব লেনদেন দিন অনুযায়ী সাজানো থাকে। নাম বা পণ্য দিয়ে খুঁজুন, বিক্রি, খরচ বা বাকি আদায় আলাদা করে দেখুন।",
        "Every transaction, grouped by day. Search by name or product, and filter sales, expenses or due payments.",
        Demo.DayBook
    ),
    TourStep(
        "tab2", 2,
        "বাকির খাতা", "Dues ledger",
        "কাস্টমারের কাছে পাওনা আর সাপ্লায়ারকে দেনা আলাদা খাতায় থাকে। \"তাগাদা পাঠান\" চাপলেই SMS বা WhatsApp-এ ভদ্র অনুস্মারক চলে যায়।",
        "Money customers owe you and money you owe suppliers, kept apart. Tap \"Send reminder\" to send a polite SMS or WhatsApp message.",
        Demo.Dues
    ),
    TourStep(
        "tab3", 3,
        "হিসাবের খতিয়ান", "Reports",
        "বিক্রি, খরচ, লাভ আর মার্জিন দিন, সপ্তাহ বা মাস ধরে দেখুন। রিপোর্ট শেয়ারও করতে পারবেন।",
        "See sales, expenses, profit and margin by day, week or month, and share the report.",
        Demo.Reports
    ),
    TourStep(
        "lang", 0,
        "বাংলা ↔ English", "বাংলা ↔ English",
        "এই বোতামে চাপ দিলে পুরো অ্যাপ বাংলা আর ইংরেজির মধ্যে বদলে যায়।",
        "Tap here to switch the whole app between Bangla and English.",
        Demo.Language
    ),
    TourStep(
        "settings", 0,
        "সেটিংস ও সুরক্ষা", "Settings and security",
        "এখানে পিন লক চালু করুন, দোকানের তথ্য আর তাগাদার মেসেজ বদলান, নতুন আপডেট চেক করুন, আর চাইলে এই ট্যুর আবার দেখুন।",
        "Turn on the PIN lock, edit your shop details and reminder messages, check for updates, and replay this tour.",
        Demo.Security
    ),
    TourStep(
        null, 0,
        "সব প্রস্তুত!", "You're all set!",
        "লাল সিলে চাপ দিয়ে আপনার প্রথম হিসাবটি বলে ফেলুন। শুভ ব্যবসা!",
        "Tap the red seal and say your first entry. Happy selling!",
        Demo.Finish
    )
)

// ─── Overlay ───────────────────────────────────────────────────────────────

@Composable
fun AppTourOverlay(controller: AppTourController, onSelectTab: (Int) -> Unit) {
    if (!controller.active) return
    val targets = LocalTourTargets.current ?: return
    val c = Khata.colors
    val density = LocalDensity.current
    val motion = rememberSystemAnimationsEnabled()

    val index = controller.step.coerceIn(0, Steps.lastIndex)
    val step = Steps[index]
    val last = index == Steps.lastIndex

    fun finish() {
        onSelectTab(0)
        controller.finish()
    }
    fun next() { if (last) finish() else controller.step = index + 1 }
    fun back() { if (index > 0) controller.step = index - 1 }

    LaunchedEffect(index) { step.tab?.let(onSelectTab) }
    PlatformBackHandler(enabled = true) { if (index > 0) back() else finish() }

    // Fade the whole overlay in when the tour starts
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val appear by animateFloatAsState(if (shown) 1f else 0f, tween(if (motion) 380 else 0), label = "tourAppear")

    var origin by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer { alpha = appear }
            .testTag("app_tour")
    ) {
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        val pad = with(density) { 8.dp.toPx() }

        // Spotlight hole (overlay coordinates). Missing or off-screen targets → no hole, card centred.
        val raw = step.target?.let { targets.rects[it] }
            ?.translate(-origin)
            ?.takeIf { it.width > 4f && it.height > 4f && it.bottom > 0f && it.top < h }
        val hole = raw?.let { Rect(it.left - pad, it.top - pad, it.right + pad, it.bottom + pad) }
        val holeSpec = if (motion) spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow) else tween(0)
        val cx = hole?.center?.x ?: (w / 2f)
        val cy = hole?.center?.y ?: (h / 2f)
        val hl by animateFloatAsState(hole?.left ?: cx, holeSpec, label = "hl")
        val ht by animateFloatAsState(hole?.top ?: cy, holeSpec, label = "ht")
        val hr by animateFloatAsState(hole?.right ?: cx, holeSpec, label = "hr")
        val hb by animateFloatAsState(hole?.bottom ?: cy, holeSpec, label = "hb")

        val pulse = if (motion) {
            val tr = rememberInfiniteTransition(label = "tourPulse")
            val v by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "pulse")
            v
        } else 0.3f

        // Card placement: below the target when it sits in the top half, otherwise above it.
        var cardH by remember { mutableIntStateOf(0) }
        val gap = with(density) { 16.dp.toPx() }
        val topLimit = with(density) { 44.dp.toPx() }
        val bottomLimit = h - with(density) { 24.dp.toPx() }
        val cardBelow = hole != null && hole.center.y < h / 2f
        val desiredY = when {
            hole == null -> (h - cardH) / 2f
            cardBelow -> hole.bottom + gap
            else -> hole.top - gap - cardH
        }
        val cardY by animateFloatAsState(
            desiredY.coerceIn(topLimit, (bottomLimit - cardH).coerceAtLeast(topLimit)),
            holeSpec, label = "cardY"
        )

        // Scrim with the spotlight cut out, a pulsing gold ring, and a pointer towards the card
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(index, hole) {
                    detectTapGestures { pos ->
                        if (hole != null && hole.contains(pos)) next()
                    }
                }
        ) {
            val holeRect = Rect(hl, ht, hr, hb)
            val radius = 16.dp.toPx()
            val scrim = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                if (holeRect.width > 1f) addRoundRect(RoundRect(holeRect, CornerRadius(radius)))
            }
            drawPath(scrim, Color(0xFF12070A).copy(alpha = 0.78f))

            if (holeRect.width > 4f) {
                val grow = 3.dp.toPx() + pulse * 10.dp.toPx()
                drawRoundRect(
                    color = c.foil.copy(alpha = (1f - pulse) * 0.9f),
                    topLeft = Offset(holeRect.left - grow, holeRect.top - grow),
                    size = Size(holeRect.width + grow * 2, holeRect.height + grow * 2),
                    cornerRadius = CornerRadius(radius + grow),
                    style = Stroke(2.dp.toPx())
                )
                drawRoundRect(
                    color = c.foil,
                    topLeft = holeRect.topLeft,
                    size = holeRect.size,
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
                )
                // Pointer: a small gold triangle from the card towards the spotlight
                val px = holeRect.center.x.coerceIn(36.dp.toPx(), size.width - 36.dp.toPx())
                val s = 9.dp.toPx()
                val tri = Path().apply {
                    if (cardBelow) {
                        moveTo(px, holeRect.bottom + 3.dp.toPx()); lineTo(px - s, cardY + 1f); lineTo(px + s, cardY + 1f)
                    } else {
                        moveTo(px, holeRect.top - 3.dp.toPx()); lineTo(px - s, cardY + cardH - 1f); lineTo(px + s, cardY + cardH - 1f)
                    }
                    close()
                }
                drawPath(tri, c.foil)
            }
        }

        // Step card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, cardY.roundToInt()) },
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .onSizeChanged { cardH = it.height }
                    .shadow(18.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.paper)
                    .border(1.5.dp, c.foil, RoundedCornerShape(18.dp))
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                // Rickshaw-dot band along the top of the card
                Canvas(modifier = Modifier.fillMaxWidth().height(8.dp).background(c.foil)) {
                    val r = size.height * 0.28f
                    val gapX = r * 3.6f
                    var x = gapX / 2f
                    var i = 0
                    while (x < size.width) {
                        drawCircle(if (i % 2 == 0) c.expense else c.info, r, Offset(x, size.height / 2f))
                        x += gapX
                        i++
                    }
                }

                AnimatedContent(
                    targetState = index,
                    transitionSpec = {
                        val dir = if (targetState >= initialState) 1 else -1
                        val dur = if (motion) 320 else 0
                        (slideInHorizontally(tween(dur)) { it / 4 * dir } + fadeIn(tween(dur))) togetherWith
                            (slideOutHorizontally(tween(dur)) { -it / 4 * dir } + fadeOut(tween(dur / 2))) using
                            SizeTransform(clip = false)
                    },
                    label = "tourCard"
                ) { i ->
                    val s = Steps[i]
                    Column(modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(c.cover)
                                    .border(1.2.dp, c.foil, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    localDigits("${i + 1}"),
                                    color = c.foil,
                                    fontFamily = HindSiliguri,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                t(s.titleBn, s.titleEn),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = c.ink,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                localDigits("${i + 1} / ${Steps.size}"),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.inkFaint
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            t(s.bodyBn, s.bodyEn),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.inkSoft
                        )
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(128.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.sheet)
                                .border(1.dp, c.rule, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            DemoFor(s.demo, motion)
                        }
                    }
                }

                // Progress dots
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Steps.indices.forEach { d ->
                        val on = d == index
                        val wDot by animateFloatAsState(if (on) 18f else 6f, tween(if (motion) 250 else 0), label = "dot")
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 2.5.dp)
                                .height(6.dp)
                                .width(wDot.dp)
                                .clip(CircleShape)
                                .background(if (on) c.cover else if (d < index) c.foil else c.rule)
                        )
                    }
                }

                // Buttons
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!last) {
                        TextButton(onClick = { finish() }, modifier = Modifier.testTag("tour_skip")) {
                            Text(t("এড়িয়ে যান", "Skip"), color = c.inkSoft)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (index > 0) {
                        OutlinedButton(
                            onClick = { back() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("tour_back")
                        ) {
                            Text(t("আগে", "Back"), color = c.ink)
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Button(
                        onClick = { next() },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.cover, contentColor = c.foil),
                        modifier = Modifier.testTag("tour_next")
                    ) {
                        Text(
                            when {
                                index == 0 -> t("শুরু করি", "Let's go")
                                last -> t("শুরু করুন", "Get started")
                                else -> t("পরের ধাপ", "Next")
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ─── Demos: short looping animations, one per step ─────────────────────────

/** 0→1 loop over [ms]; fixed at [still] when the system has animations turned off. */
@Composable
private fun loop(ms: Int, motion: Boolean, still: Float = 1f): Float {
    if (!motion) return still
    val tr = rememberInfiniteTransition(label = "demo")
    val v by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing)), label = "demoP")
    return v
}

/** Progress of [p] inside the window [a]..[b], eased. */
private fun seg(p: Float, a: Float, b: Float): Float {
    val x = ((p - a) / (b - a)).coerceIn(0f, 1f)
    return FastOutSlowInEasing.transform(x)
}

/** Ease-out with a small overshoot, for things that pop in. */
private fun pop(x: Float): Float {
    val t = x.coerceIn(0f, 1f) - 1f
    return 1f + 2.7f * t * t * t + 1.7f * t * t
}

private fun money(v: Int): String {
    val s = v.toString()
    val out = StringBuilder()
    s.forEachIndexed { i, ch ->
        if (i > 0 && (s.length - i) % 3 == 0) out.append(',')
        out.append(ch)
    }
    return localDigits("৳$out")
}

@Composable
private fun DemoFor(demo: Demo, motion: Boolean) {
    when (demo) {
        Demo.Welcome -> WelcomeDemo(motion)
        Demo.Voice -> VoiceDemo(motion)
        Demo.Summary -> SummaryDemo(motion)
        Demo.Quick -> QuickDemo(motion)
        Demo.Entry -> EntryDemo(motion)
        Demo.DayBook -> DayBookDemo(motion)
        Demo.Dues -> DuesDemo(motion)
        Demo.Reports -> ReportsDemo(motion)
        Demo.Language -> LanguageDemo(motion)
        Demo.Security -> SecurityDemo(motion)
        Demo.Finish -> FinishDemo(motion)
    }
}

@Composable
private fun Seal(size: Int, scale: Float = 1f, content: @Composable () -> Unit) {
    val c = Khata.colors
    Box(
        modifier = Modifier
            .size(size.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(c.cover)
            .border(1.5.dp, c.foil, CircleShape),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun WelcomeDemo(motion: Boolean) {
    val c = Khata.colors
    val p = loop(3200, motion)
    val breathe = 1f + 0.05f * sin(p * 2f * PI.toFloat())
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Seal(64, breathe) {
            Text("হ", color = c.foil, fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 30.sp)
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            // Ledger lines being inked one after another
            listOf(1f, 0.75f, 0.9f).forEachIndexed { i, len ->
                val ink = seg(p, 0.05f + i * 0.17f, 0.3f + i * 0.17f)
                Box(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.CenterStart) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.rule))
                    Box(
                        Modifier
                            .fillMaxWidth(len * ink)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (i == 1) c.income else c.ink.copy(alpha = 0.75f))
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
            // Rickshaw dots bouncing in a wave
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val dots = listOf(c.expense, c.info, c.foil, c.income, c.expense, c.info, c.foil)
                dots.forEachIndexed { i, col ->
                    val y = if (motion) -5f * maxOf(0f, sin((p * 2f - i * 0.1f) * 2f * PI.toFloat())) else 0f
                    Box(Modifier.offset(y = y.dp).size(8.dp).clip(CircleShape).background(col))
                }
            }
        }
    }
}

@Composable
private fun VoiceDemo(motion: Boolean) {
    val c = Khata.colors
    val p = loop(4200, motion)
    val listening = p < 0.55f
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(84.dp), contentAlignment = Alignment.Center) {
            if (listening && motion) {
                Canvas(Modifier.fillMaxSize()) {
                    for (k in 0 until 3) {
                        val ph = (p * 4f + k / 3f) % 1f
                        drawCircle(
                            c.cover.copy(alpha = (1f - ph) * 0.45f),
                            radius = 26.dp.toPx() + ph * 16.dp.toPx(),
                            style = Stroke(2.dp.toPx())
                        )
                    }
                }
            }
            Seal(52) { Icon(Icons.Filled.Mic, null, tint = c.foil, modifier = Modifier.size(24.dp)) }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            val words = t("করিম ভাই ৫০০ টাকা বাকিতে নিল", "Karim bhai took 500 taka on credit").split(" ")
            val shown = (words.size * seg(p, 0.04f, 0.5f) + 0.999f).toInt().coerceIn(0, words.size)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 12.dp))
                    .background(c.paper)
                    .border(1.dp, c.rule, RoundedCornerShape(topStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    "“" + words.take(shown).joinToString(" ") + if (listening) " ▍" else "”",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = c.ink,
                    maxLines = 2
                )
            }
            Spacer(Modifier.height(8.dp))
            val chips = listOf(
                t("বিক্রি", "Sale") to c.income,
                t("করিম ভাই", "Karim") to c.info,
                localDigits("৳500") to c.ink,
                t("বাকি", "Due") to c.due
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                chips.forEachIndexed { i, (label, col) ->
                    val a = 0.56f + i * 0.08f
                    val k = pop(((p - a) / 0.1f).coerceIn(0f, 1f))
                    Box(
                        modifier = Modifier
                            .scale(k)
                            .alpha(k.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(6.dp))
                            .background(col.copy(alpha = 0.14f))
                            .border(1.dp, col, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = col, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryDemo(motion: Boolean) {
    val c = Khata.colors
    val p = loop(3600, motion)
    val grow = seg(p, 0.05f, 0.6f)
    val items = listOf(
        Triple(t("নিট লাভ", "Net profit"), 8450, c.income),
        Triple(t("নগদ", "Cash"), 24300, c.info),
        Triple(t("আদায় বাকি", "Owed to you"), 31050, c.due)
    )
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, (label, value, col) ->
            val g = seg(p, 0.05f + i * 0.08f, 0.6f + i * 0.08f)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.paper)
                    .border(1.dp, col.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = c.inkSoft, maxLines = 1)
                Text(
                    money((value * g).toInt()),
                    fontFamily = LedgerMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = col,
                    maxLines = 1
                )
                Box(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.BottomStart) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight((0.25f + 0.25f * i) * grow + 0.05f)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(col.copy(alpha = 0.35f))
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickDemo(motion: Boolean) {
    val c = Khata.colors
    val p = loop(4800, motion, still = 0.1f)
    val active = (p * 4f).toInt().coerceIn(0, 3)
    val local = (p * 4f) % 1f
    val press = if (motion) 1f - 0.12f * maxOf(0f, sin((local / 0.5f).coerceAtMost(1f) * PI.toFloat())) else 1f
    val tiles = listOf(
        Triple(t("বিক্রি", "Sale"), Icons.Filled.Sell, c.income),
        Triple(t("খরচ", "Expense"), Icons.Filled.Receipt, c.expense),
        Triple(t("স্টক", "Stock"), Icons.Filled.Inventory2, c.info),
        Triple(t("বাকি", "Dues"), Icons.AutoMirrored.Filled.MenuBook, c.due)
    )
    val captions = listOf(
        t("বিক্রি লিখুন, স্টক নিজেই কমবে", "Record a sale; stock updates itself"),
        t("দোকান ভাড়া, বিল, যেকোনো খরচ", "Rent, bills, any expense"),
        t("কোন পণ্য কতটা আছে দেখুন", "See how much of each product is left"),
        t("কে কত বাকি, এক চাপে", "Who owes what, in one tap")
    )
    Column(modifier = Modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            tiles.forEachIndexed { i, (label, icon, col) ->
                val on = i == active
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .scale(if (on) press else 1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (on) col.copy(alpha = 0.16f) else c.paper)
                        .border(if (on) 1.5.dp else 1.dp, if (on) col else c.rule, RoundedCornerShape(10.dp))
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TourIcon(icon, col, 22)
                    Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.ink, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        AnimatedContent(
            targetState = active,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "quickCaption"
        ) { a ->
            Text(
                "→ " + captions[a],
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = tiles[a].third,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TourIcon(icon: ImageVector, tint: Color, size: Int) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size.dp))
}

@Composable
private fun EntryDemo(motion: Boolean) {
    val c = Khata.colors
    val p = loop(4400, motion)
    val fields = listOf(
        t("পণ্য", "Item") to t("৩টি টি-শার্ট", "3 T-shirts"),
        t("দাম", "Price") to money(1500),
        t("পেমেন্ট", "Payment") to t("বিকাশ", "bKash")
    )
    Row(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            fields.forEachIndexed { i, (label, value) ->
                val f = seg(p, 0.08f + i * 0.2f, 0.26f + i * 0.2f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = c.inkSoft, modifier = Modifier.width(56.dp), maxLines = 1)
                    Box(modifier = Modifier.weight(1f).height(26.dp), contentAlignment = Alignment.CenterStart) {
                        Text(
                            value,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink,
                            modifier = Modifier.alpha(f).offset(x = ((1f - f) * 10f).dp),
                            maxLines = 1
                        )
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth(0.15f + 0.85f * f)
                                .height(1.5.dp)
                                .background(if (f > 0f && f < 1f) c.cover else c.rule)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        // "Saved" stamp lands at the end
        val s = ((p - 0.72f) / 0.12f).coerceIn(0f, 1f)
        Box(modifier = Modifier.width(78.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            if (s > 0f) {
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            val k = 1.7f - 0.7f * pop(s)
                            scaleX = k; scaleY = k
                            rotationZ = -12f
                            alpha = s
                        }
                        .border(2.dp, c.income, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TourIcon(Icons.Filled.CheckCircle, c.income, 20)
                    Text(t("সংরক্ষিত", "Saved"), color = c.income, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun DayBookDemo(motion: Boolean) {
    val c = Khata.colors
    val p = loop(4000, motion)
    val rows = listOf(
        Triple(localDigits("06:42"), t("করিম ভাই · ৩টি টি-শার্ট", "Karim · 3 T-shirts"), "+" + money(2000)),
        Triple(localDigits("04:15"), t("সালমা আপা · বাকি আদায়", "Salma · due paid"), "+" + money(1500)),
        Triple(localDigits("11:08"), t("দোকান ভাড়া", "Shop rent"), "−" + money(2500))
    )
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("আজ", "Today"), fontWeight = FontWeight.Bold, color = c.ink, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f).height(1.dp).background(c.rule))
        }
        Spacer(Modifier.height(4.dp))
        rows.forEachIndexed { i, (time, name, amount) ->
            val f = seg(p, 0.06f + i * 0.14f, 0.3f + i * 0.14f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .graphicsLayer {
                        translationX = (1f - f) * 60.dp.toPx()
                        alpha = f
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(time, fontFamily = LedgerMono, fontSize = 11.sp, color = c.inkFaint, modifier = Modifier.width(44.dp))
                Box(Modifier.width(2.dp).height(18.dp).background(c.cover.copy(alpha = 0.5f)))
                Spacer(Modifier.width(8.dp))
                Text(name, style = MaterialTheme.typography.bodySmall, color = c.ink, modifier = Modifier.weight(1f), maxLines = 1)
                Text(
                    amount,
                    fontFamily = LedgerMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = if (amount.startsWith("+")) c.income else c.expense
                )
            }
        }
    }
}

@Composable
private fun DuesDemo(motion: Boolean) {
    val c = Khata.colors
    val p = loop(4400, motion, still = 0.8f)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        // Customer card
        Column(modifier = Modifier.width(maxWidth * 0.58f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(c.due.copy(alpha = 0.15f)).border(1.dp, c.due, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Text(t("ক", "K"), color = c.due, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(t("করিম ভাই", "Karim bhai"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = c.ink)
                    Text(t("বাকি ", "Owes ") + money(6500), fontFamily = LedgerMono, fontSize = 12.sp, color = c.due)
                }
            }
            Spacer(Modifier.height(10.dp))
            val press = if (motion) 1f - 0.1f * maxOf(0f, sin(seg(p, 0.12f, 0.3f) * PI.toFloat())) else 1f
            Box(
                modifier = Modifier
                    .scale(press)
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.due)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(t("🔔 তাগাদা পাঠান", "🔔 Send reminder"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
            }
        }
        // Phone on the right
        Box(modifier = Modifier.align(Alignment.CenterEnd).size(54.dp), contentAlignment = Alignment.Center) {
            TourIcon(Icons.Filled.Smartphone, c.ink.copy(alpha = 0.7f), 50)
            val ok = pop(((p - 0.68f) / 0.12f).coerceIn(0f, 1f))
            if (ok > 0f) {
                Box(
                    Modifier.align(Alignment.TopEnd).scale(ok).size(20.dp).clip(CircleShape).background(c.paper),
                    contentAlignment = Alignment.Center
                ) { TourIcon(Icons.Filled.CheckCircle, c.income, 20) }
            }
        }
        // Message flying along an arc from the button to the phone
        val f = seg(p, 0.3f, 0.66f)
        if (f > 0f && f < 1f) {
            val startX = wPx * 0.32f
            val endX = wPx - with(density) { 40.dp.toPx() }
            val x = startX + (endX - startX) * f
            val baseY = with(density) { 64.dp.toPx() }
            val y = baseY - sin(f * PI.toFloat()) * with(density) { 46.dp.toPx() } - f * with(density) { 14.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .graphicsLayer { rotationZ = -20f + 40f * f }
                    .size(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(c.info),
                contentAlignment = Alignment.Center
            ) { TourIcon(Icons.Filled.Sms, Color.White, 16) }
        }
        val sentA = seg(p, 0.72f, 0.82f)
        Text(
            t("SMS / WhatsApp-এ পাঠানো হলো", "Sent by SMS / WhatsApp"),
            fontSize = 11.sp,
            color = c.income,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.BottomEnd).alpha(sentA)
        )
    }
}

@Composable
private fun ReportsDemo(motion: Boolean) {
    val c = Khata.colors
    val p = loop(4000, motion)
    val bars = listOf(0.45f, 0.62f, 0.38f, 0.74f, 0.58f, 0.86f, 0.7f)
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(t("এই সপ্তাহের লাভ ", "Profit this week "), style = MaterialTheme.typography.labelMedium, color = c.inkSoft)
            Text(money((12650 * seg(p, 0.05f, 0.6f)).toInt()), fontFamily = LedgerMono, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = c.income)
        }
        Spacer(Modifier.height(6.dp))
        Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val n = bars.size
            val slot = size.width / n
            val bw = slot * 0.5f
            val tops = ArrayList<Offset>()
            bars.forEachIndexed { i, v ->
                val g = seg(p, 0.05f + i * 0.06f, 0.35f + i * 0.06f)
                val bh = size.height * v * g
                val x = slot * i + (slot - bw) / 2f
                drawRoundRect(
                    color = if (i == n - 2) c.cover else c.income.copy(alpha = 0.55f),
                    topLeft = Offset(x, size.height - bh),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                tops += Offset(x + bw / 2f, size.height - size.height * v - 4.dp.toPx())
            }
            drawLine(c.rule, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            // Trend line inks itself in after the bars
            val line = seg(p, 0.55f, 0.85f)
            if (line > 0f) {
                val segs = (tops.size - 1) * line
                for (i in 0 until tops.size - 1) {
                    val part = (segs - i).coerceIn(0f, 1f)
                    if (part <= 0f) break
                    val a = tops[i]
                    val b = tops[i + 1]
                    drawLine(c.cover, a, Offset(a.x + (b.x - a.x) * part, a.y + (b.y - a.y) * part), 2.dp.toPx(), cap = StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
private fun LanguageDemo(motion: Boolean) {
    val c = Khata.colors
    val p = loop(3600, motion)
    // Flip at the middle and at the end of the loop
    val flip = if (motion) seg(p, 0.38f, 0.5f) - seg(p, 0.88f, 1f) else 0f
    val angle = flip * 180f
    val english = angle > 90f
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    rotationY = angle
                    cameraDistance = 12f * density
                }
                .size(width = 76.dp, height = 52.dp)
                .border(2.dp, c.ink.copy(alpha = 0.75f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (english) "EN" else "বাং",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = c.ink,
                modifier = Modifier.graphicsLayer { rotationY = if (english) 180f else 0f }
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            val lines = if (english) listOf("Today's sales", "Dues ledger", "New entry") else listOf("আজকের বিক্রি", "বাকির খাতা", "নতুন এন্ট্রি")
            lines.forEach { line ->
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                    modifier = Modifier.graphicsLayer { alpha = 1f - 2f * minOf(flip, 1f - flip).coerceAtLeast(0f) }
                )
            }
        }
    }
}

@Composable
private fun SecurityDemo(motion: Boolean) {
    val c = Khata.colors
    val p = loop(4400, motion)
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val locked = p > 0.45f
            val k = if (locked) pop(((p - 0.45f) / 0.1f).coerceIn(0f, 1f)) else 1f
            Seal(42, k) {
                TourIcon(if (locked) Icons.Filled.Lock else Icons.Filled.LockOpen, c.foil, 20)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until 4) {
                        val filled = p > 0.08f + i * 0.08f
                        Box(
                            Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (filled) c.cover else Color.Transparent)
                                .border(1.5.dp, c.cover, CircleShape)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (locked) t("পিন দিয়ে খাতা তালাবদ্ধ", "Ledger locked with your PIN") else t("পিন দিন…", "Enter PIN…"),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (locked) c.income else c.inkSoft
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TourIcon(Icons.Filled.SystemUpdate, c.info, 22)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                val d = seg(p, 0.55f, 0.92f)
                Text(
                    if (d >= 1f) t("সর্বশেষ সংস্করণ ✓", "Up to date ✓") else t("আপডেট নামানো হচ্ছে…", "Downloading update…"),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (d >= 1f) c.income else c.inkSoft
                )
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(c.rule)) {
                    Box(Modifier.fillMaxWidth(d).fillMaxHeight().clip(CircleShape).background(c.info))
                }
            }
        }
    }
}

@Composable
private fun FinishDemo(motion: Boolean) {
    val c = Khata.colors
    val p = loop(2600, motion, still = 0.5f)
    val colors = listOf(c.expense, c.info, c.foil, c.income, c.due, c.cover)
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val dist = seg(p, 0f, 0.8f) * size.height * 0.75f
            for (i in 0 until 18) {
                val a = i / 18f * 2f * PI.toFloat() + 0.2f
                val r = (if (i % 2 == 0) 4.5f else 3f).dp.toPx()
                drawCircle(
                    colors[i % colors.size].copy(alpha = (1f - p).coerceIn(0f, 1f)),
                    r,
                    Offset(center.x + cos(a) * (30.dp.toPx() + dist * 1.6f), center.y + sin(a) * (30.dp.toPx() + dist))
                )
            }
        }
        Seal(66, 0.9f + 0.1f * pop(seg(p, 0f, 0.3f))) {
            Text("হ", color = c.foil, fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 30.sp)
        }
    }
}
