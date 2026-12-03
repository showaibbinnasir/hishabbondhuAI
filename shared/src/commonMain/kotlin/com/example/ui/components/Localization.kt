package com.example.ui.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Current app language. Backed by Compose snapshot state, so every composable that calls
 * [t] recomposes when the user taps EN/বাং, and [t] also works inside click handlers.
 * Set from the business profile in HisabBondhuApp.
 */
object AppLanguage {
    var isBangla by mutableStateOf(true)
}

/** Kept for screens that read the language as a CompositionLocal. */
val LocalIsBangla = compositionLocalOf { true }

/** Picks the Bangla or English text for the current app language. */
fun t(bn: String, en: String): String = if (AppLanguage.isBangla) bn else en
