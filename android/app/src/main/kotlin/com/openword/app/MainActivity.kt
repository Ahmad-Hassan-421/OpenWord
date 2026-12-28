package com.openword.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.openword.app.core.network.ConnectivityObserver
import com.openword.app.core.util.AppHaptics
import com.openword.app.core.util.LocalAppHaptics
import com.openword.app.ui.navigation.OpenWordNavGraph
import com.openword.app.ui.theme.OpenWordTheme
import com.openword.app.ui.viewmodel.OpenWordViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: OpenWordViewModel = viewModel()
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            val connectivity = remember { ConnectivityObserver(applicationContext) }
            val isOnline by connectivity.isOnline.collectAsStateWithLifecycle()
            DisposableEffect(connectivity) {
                connectivity.start()
                onDispose { connectivity.stop() }
            }
            val hapticDelegate = LocalHapticFeedback.current
            val appHaptics = remember(uiState.hapticsEnabled, hapticDelegate) {
                AppHaptics(enabled = uiState.hapticsEnabled, delegate = hapticDelegate)
            }
            OpenWordTheme(preference = uiState.themePreference) {
                CompositionLocalProvider(LocalAppHaptics provides appHaptics) {
                    OpenWordNavGraph(viewModel = vm, isOnline = isOnline)
                }
            }
        }
    }
}
