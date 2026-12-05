package com.example.platform

import androidx.compose.runtime.Composable

/** False when the user turned animations off (Android: animator duration scale 0). */
@Composable
expect fun rememberSystemAnimationsEnabled(): Boolean

/** Status/navigation bar icon colours for the current theme. */
@Composable
expect fun SystemBarsEffect(darkTheme: Boolean)

/** Light system-bar icons while this composable is shown (used on the red lock screen). */
@Composable
expect fun LightSystemBarsWhileVisible()

/** Short message to the user (Android: Toast; [long] = Toast.LENGTH_LONG). */
@Composable
expect fun rememberToaster(long: Boolean = false): (String) -> Unit

/** Opens the system share sheet with plain text. */
@Composable
expect fun rememberTextSharer(): (text: String, chooserTitle: String) -> Unit

/** Handles the system Back button/gesture while [enabled]. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/** Draws toast messages on platforms without a system toast (no-op on Android). */
@Composable
expect fun PlatformToastHost()
