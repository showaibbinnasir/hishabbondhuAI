package com.example.update

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.BuildConfig
import com.example.ui.components.AppUpdateChecker
import com.example.ui.components.UpdateCheckStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Shared by the automatic check (app start) and the "Check for update" option in Settings.
 * When a newer release is found, [pendingUpdate] is set and the update dialog opens.
 */
class UpdateController(private val scope: CoroutineScope) : AppUpdateChecker {

    override val currentVersion: String = BuildConfig.VERSION_NAME

    private val _status: MutableState<UpdateCheckStatus> = mutableStateOf(UpdateCheckStatus.Idle)
    override val status: State<UpdateCheckStatus> = _status

    /** Release to offer in the dialog; null = no dialog. */
    var pendingUpdate by mutableStateOf<AppUpdate?>(null)
        private set

    /** Version the user postponed with "Later" (not offered again automatically this session). */
    private var postponedVersion = 0
    private var job: Job? = null

    /** Manual check from Settings: always reports a result and always offers a found update. */
    override fun checkNow() = check(manual = true)

    /** Quiet check at app start (release builds only). */
    fun checkOnLaunch() {
        if (!BuildConfig.DEBUG) check(manual = false)
    }

    fun postpone(update: AppUpdate) {
        postponedVersion = update.versionCode
        pendingUpdate = null
    }

    fun dismiss() {
        pendingUpdate = null
    }

    private fun check(manual: Boolean) {
        if (job?.isActive == true) return
        job = scope.launch {
            if (manual) _status.value = UpdateCheckStatus.Checking
            runCatching { AppUpdater.checkForUpdate() }
                .onSuccess { update ->
                    if (update == null) {
                        if (manual) _status.value = UpdateCheckStatus.UpToDate
                    } else {
                        _status.value = UpdateCheckStatus.UpdateFound(update.versionName)
                        if (manual || update.versionCode != postponedVersion) pendingUpdate = update
                    }
                }
                .onFailure { e -> if (manual) _status.value = UpdateCheckStatus.Failed(e.message) }
        }
    }
}
