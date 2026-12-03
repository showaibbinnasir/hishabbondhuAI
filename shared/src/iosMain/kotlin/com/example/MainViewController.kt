package com.example

import androidx.compose.ui.window.ComposeUIViewController
import com.example.data.local.getDatabase
import com.example.ui.theme.HisabBondhuTheme
import com.example.viewmodel.HisabViewModel
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIViewController

private var sharedViewModel: HisabViewModel? = null

/** One ViewModel for the app's lifetime (iOS has no configuration-change recreation). */
private fun viewModel(): HisabViewModel = sharedViewModel ?: HisabViewModel(db = getDatabase()).also { vm ->
    sharedViewModel = vm
    // Same app-lock behaviour as Android's onStart/onStop.
    val center = NSNotificationCenter.defaultCenter
    center.addObserverForName(UIApplicationDidEnterBackgroundNotification, `object` = null, queue = NSOperationQueue.mainQueue) { _ ->
        vm.onAppBackgrounded()
    }
    center.addObserverForName(UIApplicationWillEnterForegroundNotification, `object` = null, queue = NSOperationQueue.mainQueue) { _ ->
        vm.onAppForegrounded()
    }
    vm.onAppForegrounded()
}

/** Entry point used by the Swift app (iosApp/iosApp/ContentView.swift). */
fun MainViewController(): UIViewController {
    val vm = viewModel()
    return ComposeUIViewController {
        HisabBondhuTheme {
            HisabBondhuApp(viewModel = vm)
        }
    }
}
