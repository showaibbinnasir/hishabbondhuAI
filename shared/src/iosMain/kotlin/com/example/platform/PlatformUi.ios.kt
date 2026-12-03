@file:OptIn(ExperimentalForeignApi::class)

package com.example.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

@Composable
actual fun rememberSystemAnimationsEnabled(): Boolean = remember { !UIAccessibilityIsReduceMotionEnabled() }

@Composable
actual fun SystemBarsEffect(darkTheme: Boolean) {
    // iOS picks status-bar colours from the system light/dark appearance automatically.
}

@Composable
actual fun LightSystemBarsWhileVisible() {
    // Not adjustable per screen from Compose on iOS; the system default is used.
}

// ── Toasts (iOS has no system toast) ────────────────────────────────────────

private class ToastMessage(val text: String, val durationMillis: Long)

private val currentToast = MutableStateFlow<ToastMessage?>(null)

@Composable
actual fun rememberToaster(long: Boolean): (String) -> Unit = remember(long) {
    { text: String -> currentToast.value = ToastMessage(text, if (long) 3500L else 2000L) }
}

@Composable
actual fun PlatformToastHost() {
    val toast by currentToast.collectAsState()
    val shown = toast ?: return
    LaunchedEffect(shown) {
        delay(shown.durationMillis)
        currentToast.compareAndSet(shown, null)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, bottom = 132.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xEE1C1F3A),
            shadowElevation = 6.dp,
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Text(
                text = shown.text,
                color = Color(0xFFFBEFD9),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
            )
        }
    }
}

// ── Share sheet ─────────────────────────────────────────────────────────────

/** The view controller currently on top (what the user sees). */
internal fun topViewController(): UIViewController? {
    @Suppress("DEPRECATION")
    var top = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
}

/** Presents the iOS share sheet. Returns false when there is nothing to present it from. */
internal fun presentShareSheet(text: String): Boolean {
    val host = topViewController() ?: return false
    val sheet = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
    // iPad shows the sheet as a popover, which needs an anchor.
    sheet.popoverPresentationController?.let { popover ->
        popover.sourceView = host.view
        popover.sourceRect = CGRectMake(0.0, 0.0, 1.0, 1.0)
    }
    host.presentViewController(sheet, animated = true, completion = null)
    return true
}

@Composable
actual fun rememberTextSharer(): (text: String, chooserTitle: String) -> Unit = remember {
    { text: String, _: String -> presentShareSheet(text) }
}
