package com.rajiya.ai.ui.home

import androidx.lifecycle.ViewModel
import com.rajiya.ai.core.model.ConnectionStatus
import com.rajiya.ai.core.model.VoiceState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class HomeUiState(
    val connection: ConnectionStatus = ConnectionStatus.NOT_CONFIGURED,
    val voiceState: VoiceState = VoiceState.DISCONNECTED
)

/**
 * Phase 1: exposes the true current state (no API key stored yet, no voice session).
 * Later phases will feed this from the settings store and the voice session manager.
 */
class HomeViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
}
