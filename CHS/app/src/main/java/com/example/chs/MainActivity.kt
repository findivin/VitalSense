package com.example.chs

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.chs.model.Metric
import com.example.chs.reminders.OPEN_REMINDER
import com.example.chs.reminders.reminderMetric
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
    private var reminder by mutableStateOf<Metric?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == OPEN_REMINDER) reminder = intent.reminderMetric()
    }

    private val container by lazy { (application as CHSApplication).container }
    private val mainViewModel: MainViewModel by viewModels { appViewModelFactory(container) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash Screen (API-ul Android 12+): ramane pe ecran pana citim setarile
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.action == OPEN_REMINDER) reminder = intent.reminderMetric()
        container.reminders.refresh()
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
                    reminder = reminder,
                    onReminderOpened = { reminder = null },
                    startDestination = if (state.onboardingDone) Routes.HOME else Routes.ONBOARDING,
                )
            }
        }
    }
}
