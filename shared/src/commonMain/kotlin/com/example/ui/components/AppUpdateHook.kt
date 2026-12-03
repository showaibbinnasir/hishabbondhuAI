package com.example.ui.components

import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf

/** Result of the last "Check for update". */
sealed interface UpdateCheckStatus {
    data object Idle : UpdateCheckStatus
    data object Checking : UpdateCheckStatus
    data object UpToDate : UpdateCheckStatus
    data class UpdateFound(val versionName: String) : UpdateCheckStatus
    /** [reason] is a short technical hint such as "HTTP 403" (shown in small text). */
    data class Failed(val reason: String? = null) : UpdateCheckStatus
}

/**
 * Lets the shared Settings screen trigger the platform's app-update check.
 * The Android app provides it (GitHub Releases); when nothing is provided the option is hidden.
 */
interface AppUpdateChecker {
    /** Installed version name, e.g. "1.1.102". */
    val currentVersion: String
    val status: State<UpdateCheckStatus>

    /** Checks now; if a newer release exists, the update dialog opens. */
    fun checkNow()
}

val LocalAppUpdateChecker = staticCompositionLocalOf<AppUpdateChecker?> { null }
