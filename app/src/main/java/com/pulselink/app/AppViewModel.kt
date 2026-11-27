package com.pulselink.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulselink.domain.AppSettings
import com.pulselink.domain.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class AppViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    // The settings screen reports read failures; use the system theme as a safe visual fallback.
    val settings = settings.settings.catch { emit(AppSettings()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())
}
