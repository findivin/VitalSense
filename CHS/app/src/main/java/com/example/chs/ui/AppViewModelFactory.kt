package com.example.chs.ui

import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.chs.di.AppContainer
import com.example.chs.model.Metric
import com.example.chs.ui.activity.ActivityViewModel
import com.example.chs.ui.device.DeviceViewModel
import com.example.chs.ui.live.LiveViewModel
import com.example.chs.ui.onboarding.OnboardingViewModel
import com.example.chs.ui.settings.SettingsViewModel
import com.example.chs.ui.temperature.TemperatureViewModel
import com.example.chs.ui.history.HistoryViewModel
import com.example.chs.ui.home.HomeViewModel
import com.example.chs.ui.water.WaterViewModel
import com.example.chs.ui.measure.DeviceMeasurementViewModel
import com.example.chs.ui.measure.PhoneOxygenViewModel
import com.example.chs.ui.measure.PhonePulseViewModel

/**
 * Construieste fiecare ViewModel cu dependentele lui din [AppContainer].
 * SavedStateHandle contine argumentele rutei de navigare (ex: "metric").
 */
fun appViewModelFactory(container: AppContainer) = viewModelFactory {
    initializer { HomeViewModel(container.profiles, container.measurements, container.vitalSense, container.water) }
    initializer { WaterViewModel(createSavedStateHandle(), container.water) }
    initializer { HistoryViewModel(createSavedStateHandle(), container.profiles, container.measurements) }
    initializer { DeviceViewModel(container.vitalSense) }
    initializer { PhonePulseViewModel(container.phoneSensors, container.measurements) }
    initializer { PhoneOxygenViewModel(container.phoneSensors, container.measurements) }
    initializer { MainViewModel(container.preferences) }
    initializer { OnboardingViewModel(container.preferences) }
    initializer { LiveViewModel(container.vitalSense) }
    initializer { TemperatureViewModel(container.vitalSense) }
    initializer { ActivityViewModel(container.vitalSense) }
    initializer { SettingsViewModel(container.preferences, container.profiles, container.vitalSense, container.reminders) }
    initializer {
        val metric = Metric.valueOf(checkNotNull(createSavedStateHandle().get<String>(HistoryViewModel.ARG_METRIC)))
        DeviceMeasurementViewModel(metric, container.vitalSense, container.measurements)
    }
}
