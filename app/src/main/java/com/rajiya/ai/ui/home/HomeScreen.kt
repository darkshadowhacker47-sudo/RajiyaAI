package com.rajiya.ai.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rajiya.ai.R
import com.rajiya.ai.core.model.ConnectionStatus
import com.rajiya.ai.core.model.VoiceState
import com.rajiya.ai.ui.components.AiOrb
import com.rajiya.ai.ui.components.AudioVisualizer
import com.rajiya.ai.ui.components.MicButton
import com.rajiya.ai.ui.components.NeonIconButton
import com.rajiya.ai.ui.components.RajiyaBackground
import com.rajiya.ai.ui.components.StatusChip
import com.rajiya.ai.ui.theme.AlertAmber
import com.rajiya.ai.ui.theme.ErrorRed
import com.rajiya.ai.ui.theme.MutedBlue
import com.rajiya.ai.ui.theme.NeonCyan
import com.rajiya.ai.ui.theme.SignalGreen
import com.rajiya.ai.ui.theme.VoidBlack

private fun ConnectionStatus.color(): Color = when (this) {
    ConnectionStatus.NOT_CONFIGURED -> AlertAmber
    ConnectionStatus.CHECKING -> NeonCyan
    ConnectionStatus.CONNECTED -> SignalGreen
    ConnectionStatus.ERROR -> ErrorRed
}

@Composable
fun HomeScreen(
    onOpenChat: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: HomeViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    RajiyaBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: identity + about
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.home_tagline),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedBlue,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                IconButton(onClick = onOpenAbout) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = stringResource(R.string.nav_about),
                        tint = MutedBlue
                    )
                }
            }

            StatusChip(
                text = stringResource(state.connection.labelRes),
                color = state.connection.color(),
                modifier = Modifier.padding(top = 12.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            AiOrb(state = state.voiceState, diameter = 260.dp)

            Text(
                text = stringResource(state.voiceState.labelRes).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = NeonCyan,
                modifier = Modifier.padding(top = 20.dp)
            )
            if (state.voiceState == VoiceState.DISCONNECTED) {
                Text(
                    text = stringResource(R.string.home_idle_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedBlue,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            AudioVisualizer(
                state = state.voiceState,
                modifier = Modifier.padding(top = 20.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            // Bottom actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                NeonIconButton(
                    label = stringResource(R.string.nav_chat),
                    onClick = onOpenChat
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chat),
                        contentDescription = null,
                        tint = NeonCyan
                    )
                }
                MicButton(onClick = onOpenVoice) {
                    Icon(
                        painter = painterResource(R.drawable.ic_mic),
                        contentDescription = stringResource(R.string.cd_start_voice),
                        tint = VoidBlack
                    )
                }
                NeonIconButton(
                    label = stringResource(R.string.nav_settings),
                    onClick = onOpenSettings
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = NeonCyan
                    )
                }
            }
        }
    }
}
