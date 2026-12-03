package com.example.ai

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Composable
actual fun rememberVoiceRecognizer(): VoiceRecognizer {
    val context = LocalContext.current
    return remember { SpeechManager(context) }
}

@Composable
actual fun rememberMicPermission(onResult: (Boolean) -> Unit): MicPermission {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onResult(granted)
    }
    return remember(context, launcher) {
        object : MicPermission {
            override fun isGranted(): Boolean =
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED

            override fun request() = launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
