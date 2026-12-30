package com.petal.browser.compose.settings.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petal.browser.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DisplaySettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val touchHaptics: StateFlow<Boolean> = settingsRepository.touchHaptics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val immersiveFullScreen: StateFlow<Boolean> = settingsRepository.immersiveFullScreen
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val scrollHaptics: StateFlow<Boolean> = settingsRepository.scrollHaptics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val predictiveBack: StateFlow<Boolean> = settingsRepository.predictiveBack
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val depthBlur: StateFlow<Boolean> = settingsRepository.depthBlur
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val predictiveBackStyle: StateFlow<com.petal.browser.predictive.PetalBackStyle> = settingsRepository.predictiveBackStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.petal.browser.predictive.PetalBackStyle.Prism)

    val predictiveBackExitDirection: StateFlow<com.petal.browser.predictive.PetalBackExitDirection> = settingsRepository.predictiveBackExitDirection
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.petal.browser.predictive.PetalBackExitDirection.AlwaysRight)

    val fontSizeScale: StateFlow<Float> = settingsRepository.fontSizeScale
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val zoomLevelScale: StateFlow<Float> = settingsRepository.zoomLevelScale
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val forceZoom: StateFlow<Boolean> = settingsRepository.forceZoom
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val readerModeDetection: StateFlow<Boolean> = settingsRepository.readerModeDetection
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val caretBrowsing: StateFlow<Boolean> = settingsRepository.caretBrowsing
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val touchpadSwipeNav: StateFlow<Boolean> = settingsRepository.touchpadSwipeNav
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun setTouchHaptics(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setTouchHaptics(enabled)
    }

    fun setImmersiveFullScreen(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setImmersiveFullScreen(enabled)
    }

    fun setScrollHaptics(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setScrollHaptics(enabled)
    }

    fun setPredictiveBack(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setPredictiveBack(enabled)
    }

    fun setPredictiveBackStyle(style: com.petal.browser.predictive.PetalBackStyle) = viewModelScope.launch {
        settingsRepository.setPredictiveBackStyle(style)
    }

    fun setPredictiveBackExitDirection(direction: com.petal.browser.predictive.PetalBackExitDirection) = viewModelScope.launch {
        settingsRepository.setPredictiveBackExitDirection(direction)
    }

    fun setDepthBlur(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setDepthBlur(enabled)
    }

    fun setFontSizeScale(scale: Float) = viewModelScope.launch {
        settingsRepository.setFontSizeScale(scale)
    }

    fun setZoomLevelScale(scale: Float) = viewModelScope.launch {
        settingsRepository.setZoomLevelScale(scale)
    }

    fun setForceZoom(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setForceZoom(enabled)
    }

    fun setReaderModeDetection(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setReaderModeDetection(enabled)
    }

    fun setCaretBrowsing(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setCaretBrowsing(enabled)
    }

    fun setTouchpadSwipeNav(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setTouchpadSwipeNav(enabled)
    }

    val doubleBackExit: StateFlow<Boolean> = settingsRepository.doubleBackExit
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val openRedirectsInBackground: StateFlow<Boolean> = settingsRepository.openRedirectsInBackground
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val newMainMenuBeta: StateFlow<Boolean> = settingsRepository.newMainMenuBeta
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setHaptics(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setTouchHaptics(enabled)
        settingsRepository.setScrollHaptics(enabled)
    }

    fun setOpenRedirectsInBackground(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setOpenRedirectsInBackground(enabled)
    }

    fun setNewMainMenuBeta(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setNewMainMenuBeta(enabled)
    }

    fun setDoubleBackExit(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setDoubleBackExit(enabled)
    }

}
