package com.example.chs

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chs.data.ThemeMode
import com.example.chs.ui.MainViewModel
import com.example.chs.ui.appViewModelFactory
import com.example.chs.ui.navigation.AppNavHost
import com.example.chs.ui.navigation.Routes
import com.example.chs.ui.theme.CHSTheme

class MainActivity : ComponentActivity() {

    private val container by lazy { (application as CHSApplication).container }
    private val mainViewModel: MainViewModel by viewModels { appViewModelFactory(container) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash Screen (API-ul Android 12+): ramane pe ecran pana citim setarile
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { mainViewModel.state.value == null }
        enableEdgeToEdge()

        setContent {
            val start by mainViewModel.state.collectAsStateWithLifecycle()
            val state = start ?: return@setContent
            val dark = when (state.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            CHSTheme(darkTheme = dark) {
                AppNavHost(
                    container = container,
                    startDestination = if (state.onboardingDone) Routes.HOME else Routes.ONBOARDING,
                )
            }
        }
    }
}
