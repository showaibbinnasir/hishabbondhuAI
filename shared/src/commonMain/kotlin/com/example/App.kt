package com.example

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.platform.PlatformToastHost
import com.example.platform.keyValueStore
import com.example.platform.rememberToaster
import com.example.ui.components.LocalIsBangla
import com.example.ui.components.SealButton
import com.example.ui.components.headerDateLine
import com.example.ui.components.t
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.CustomerSupplierScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ProductCatalogDialog
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsAndSubscriptionDialog
import com.example.ui.screens.TransactionEntryDialog
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.VoiceBookkeepingDialog
import com.example.ui.theme.HindSiliguri
import com.example.ui.tour.AppTourController
import com.example.ui.tour.AppTourOverlay
import com.example.ui.tour.LocalAppTour
import com.example.ui.tour.LocalTourTargets
import com.example.ui.tour.TourTargets
import com.example.ui.tour.tourTarget
import kotlinx.coroutines.delay
import com.example.ui.theme.HisabBondhuTheme
import com.example.ui.theme.Khata
import com.example.viewmodel.HisabViewModel

/*
 * The whole app UI (shell + screens), hosted by MainActivity.
 */

@Composable
fun HisabBondhuApp(
    viewModel: HisabViewModel,
    tourAllowed: Boolean = true,
    onTourVisibleChange: (Boolean) -> Unit = {}
) {
    val appProfile by viewModel.profile.collectAsState()
    val isBanglaApp = appProfile?.language != "EN"
    val tour = remember { AppTourController(keyValueStore("app_tour")) }
    val tourTargets = remember { TourTargets() }
    LaunchedEffect(tour.active) { onTourVisibleChange(tour.active) }
    CompositionLocalProvider(
        LocalIsBangla provides isBanglaApp,
        LocalAppTour provides tour,
        LocalTourTargets provides tourTargets
    ) {
        HisabBondhuAppContent(viewModel, tourAllowed)
    }
}

private data class NavDestination(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

@Composable
private fun HisabBondhuAppContent(viewModel: HisabViewModel, tourAllowed: Boolean) {
    val isLocked by viewModel.isLocked.collectAsState()

    if (isLocked) {
        AppLockScreen(viewModel = viewModel)
        return
    }

    val selectedTab by viewModel.selectedTab.collectAsState()

    // Warnings from the ledger (unknown customer, oversold stock …)
    val showToast = rememberToaster(long = true)
    LaunchedEffect(Unit) {
        viewModel.userMessages.collect { msg -> showToast(msg) }
    }

    val showVoiceDialog by viewModel.showVoiceDialog.collectAsState()
    val showManualDialog by viewModel.showManualDialog.collectAsState()
    val showProductDialog by viewModel.showProductDialog.collectAsState()
    val showSettingsDialog by viewModel.showSettingsDialog.collectAsState()

    val c = Khata.colors

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("main_scaffold"),
        containerColor = c.paper,
        topBar = {
            KhataHeader(
                selectedTab = selectedTab,
                onToggleLanguage = { viewModel.toggleLanguage() },
                onOpenSettings = { viewModel.openSettingsDialog() }
            )
        },
        bottomBar = {
            KhataBottomBar(
                selectedTab = selectedTab,
                onSelect = { viewModel.selectTab(it) },
                onVoice = { viewModel.openVoiceDialog() }
            )
        },
        floatingActionButton = {
            if (selectedTab in listOf(0, 1, 2)) {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.openManualDialog() },
                    icon = { Icon(Icons.Filled.EditNote, contentDescription = null) },
                    text = { Text(t("নতুন এন্ট্রি", "New entry"), fontWeight = FontWeight.SemiBold) },
                    containerColor = c.brand,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp, pressedElevation = 2.dp),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("fab_add_transaction").tourTarget("fab")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = selectedTab, animationSpec = tween(180), label = "tab") { tab ->
                when (tab) {
                    0 -> DashboardScreen(
                        viewModel = viewModel,
                        onNavigateToTransactions = { viewModel.selectTab(1) },
                        onNavigateToCustomers = { viewModel.selectTab(2) }
                    )
                    1 -> TransactionsScreen(viewModel = viewModel)
                    2 -> CustomerSupplierScreen(viewModel = viewModel)
                    else -> ReportsScreen(viewModel = viewModel)
                }
            }
        }
    }

    // Modal Sheets
    if (showVoiceDialog) VoiceBookkeepingDialog(viewModel = viewModel)
    if (showManualDialog) TransactionEntryDialog(viewModel = viewModel)
    if (showProductDialog) ProductCatalogDialog(viewModel = viewModel)
    if (showSettingsDialog) SettingsAndSubscriptionDialog(viewModel = viewModel)

    // Toast host for the platform layer (no-op on Android, which uses system toasts).
    PlatformToastHost()

    // First-run app tour (once, after the launch animation; replayable from Settings)
    LocalAppTour.current?.let { tour ->
        LaunchedEffect(tourAllowed) {
            if (tourAllowed && !tour.seen && !tour.active) {
                delay(450)
                tour.start()
            }
        }
        AppTourOverlay(tour, onSelectTab = { viewModel.selectTab(it) })
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Header: brand seal + page title + Bangla-calendar date
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun KhataHeader(
    selectedTab: Int,
    onToggleLanguage: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val c = Khata.colors
    val title = when (selectedTab) {
        1 -> t("লেনদেনের খাতা", "Day book")
        2 -> t("বাকির খাতা", "Dues ledger")
        3 -> t("হিসাবের খতিয়ান", "Reports")
        else -> t("হিসাববন্ধু", "HisabBondhu")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.paper)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Brand seal
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(c.cover)
                    .border(1.5.dp, c.foil.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "হ",
                    fontFamily = HindSiliguri,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = c.foil,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = title, style = MaterialTheme.typography.titleLarge, color = c.ink, maxLines = 1)
                    if (selectedTab == 0) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "AI",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.cover,
                            modifier = Modifier
                                .border(1.dp, c.cover.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                                .padding(horizontal = 4.dp)
                        )
                    }
                }
                Text(
                    text = headerDateLine(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = c.inkSoft,
                    maxLines = 1
                )
            }

            // Language switch, as a small inked stamp
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onToggleLanguage() }
                    .border(1.2.dp, c.ink.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("topbar_lang_button")
                    .tourTarget("lang"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = t("EN", "বাং"),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = c.ink
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("topbar_settings_button").tourTarget("settings")
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = t("সেটিংস", "Settings"), tint = c.ink)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Bottom bar: four index tabs + a wax seal for voice entry in the middle
// ─────────────────────────────────────────────────────────────────────────────

private val SealOverhang = 18.dp
private val BarHeight = 64.dp

@Composable
private fun KhataBottomBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    onVoice: () -> Unit
) {
    val c = Khata.colors
    val items = listOf(
        NavDestination(0, t("হোম", "Home"), Icons.Outlined.Home, Icons.Filled.Home),
        NavDestination(1, t("লেনদেন", "Entries"), Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
        NavDestination(2, t("খাতা", "Ledger"), Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Filled.MenuBook),
        NavDestination(3, t("রিপোর্ট", "Reports"), Icons.Outlined.BarChart, Icons.Filled.BarChart)
    )

    // The bar is SealOverhang taller than its paper so the seal can rise above the edge
    // while still sitting inside the bar's own bounds (keeps the whole seal tappable).
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bottom_navigation_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(SealOverhang))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.sheet)
                    .drawBehind {
                        drawLine(c.rule, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                    }
                    .navigationBarsPadding()
                    .height(BarHeight)
            ) {
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    items.take(2).forEach { NavTab(it, selectedTab == it.index, onSelect, Modifier.weight(1f)) }
                    Spacer(Modifier.weight(1f))
                    items.drop(2).forEach { NavTab(it, selectedTab == it.index, onSelect, Modifier.weight(1f)) }
                }
            }
        }

        // Voice seal
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .tourTarget("voice"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SealButton(onClick = onVoice, size = 60.dp, modifier = Modifier.testTag("nav_voice_seal")) {
                Icon(Icons.Filled.Mic, contentDescription = t("ভয়েসে হিসাব", "Voice entry"), tint = c.foil, modifier = Modifier.size(26.dp))
            }
            Text(
                text = t("বলুন", "Speak"),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = c.cover,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun NavTab(
    item: NavDestination,
    selected: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Khata.colors
    val tint = if (selected) c.ink else c.inkFaint
    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onSelect(item.index) }
            .drawBehind {
                if (selected) {
                    // Bookmark ribbon hanging from the top edge
                    val w = 14.dp.toPx()
                    val h = 11.dp.toPx()
                    val notch = 4.dp.toPx()
                    val x0 = size.width / 2f - w / 2f
                    val ribbon = Path().apply {
                        moveTo(x0, 0f)
                        lineTo(x0 + w, 0f)
                        lineTo(x0 + w, h)
                        lineTo(x0 + w / 2f, h - notch)
                        lineTo(x0, h)
                        close()
                    }
                    drawPath(ribbon, c.cover)
                }
            }
            .testTag("nav_item_${item.index}")
            .tourTarget("tab${item.index}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 6.dp)
        ) {
            Icon(
                imageVector = if (selected) item.selectedIcon else item.icon,
                contentDescription = item.label,
                tint = tint,
                modifier = Modifier.size(23.dp)
            )
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = tint,
                maxLines = 1
            )
        }
    }
}
