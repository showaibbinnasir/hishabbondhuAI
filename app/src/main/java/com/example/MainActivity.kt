package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.getDatabase
import com.example.platform.initAndroidPlatform
import com.example.ui.theme.HisabBondhuTheme
import com.example.splash.RickshawSplash
import com.example.update.AppUpdatePrompt
import com.example.update.UpdateController
import com.example.ui.components.LocalAppUpdateChecker
import com.example.viewmodel.HisabViewModel

class MainActivity : ComponentActivity() {

    /** Same database file and same PIN storage as earlier versions. */
    private val viewModel: HisabViewModel by viewModels {
        viewModelFactory {
            initializer {
                initAndroidPlatform(applicationContext)
                HisabViewModel(db = getDatabase(applicationContext))
            }
        }
    }

    /** Finds new GitHub releases (on launch and from Settings). */
    private val updateController by lazy { UpdateController(lifecycleScope) }

    override fun onCreate(savedInstanceState: Bundle?) {
        initAndroidPlatform(applicationContext)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applySecureFlag()
        setContent {
            HisabBondhuTheme {
                // Rickshaw-art launch animation, only on a fresh start (not after rotation).
                var showSplash by rememberSaveable { mutableStateOf(savedInstanceState == null) }
                // The first-run app tour starts after the splash; updates wait until it is closed.
                var tourVisible by remember { mutableStateOf(false) }
                // Settings → "Check for update" uses the same controller as the launch check.
                CompositionLocalProvider(LocalAppUpdateChecker provides updateController) {
                    HisabBondhuApp(
                        viewModel = viewModel,
                        tourAllowed = !showSplash,
                        onTourVisibleChange = { tourVisible = it }
                    )
                }
                if (showSplash) RickshawSplash(onFinished = { showSplash = false })
                // Offer GitHub updates only after the splash and the tour, and after the PIN lock is open.
                val locked by viewModel.isLocked.collectAsState()
                if (!locked && !showSplash && !tourVisible) AppUpdatePrompt(updateController)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
        applySecureFlag()
    }

    override fun onStop() {
        super.onStop()
        // Not for configuration changes (rotation) – only when the user actually leaves the app.
        if (!isChangingConfigurations) viewModel.onAppBackgrounded()
    }

    /**
     * When the app lock is on, hide the content from the Recents preview and from screenshots,
     * otherwise the financial data would be visible without the PIN.
     */
    private fun applySecureFlag() {
        if (viewModel.pinSecurityManager.isAppLockEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
