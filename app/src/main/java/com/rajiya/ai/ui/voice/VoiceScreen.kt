package com.rajiya.ai.ui.voice

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajiya.ai.R
import com.rajiya.ai.core.model.VoiceState
import com.rajiya.ai.data.gemini.LiveModel
import com.rajiya.ai.ui.RajiyaViewModel
import com.rajiya.ai.ui.components.AiOrb
import com.rajiya.ai.ui.components.AudioVisualizer
import com.rajiya.ai.ui.components.GlassCard
import com.rajiya.ai.ui.components.HaloButton
import com.rajiya.ai.ui.components.NeonIconButton
import com.rajiya.ai.ui.components.RajiyaBackground
import com.rajiya.ai.ui.components.ScreenHeader
import com.rajiya.ai.ui.components.StatusChip
import com.rajiya.ai.ui.components.voiceErrorText
import com.rajiya.ai.ui.theme.AlertAmber
import com.rajiya.ai.ui.theme.ElectricBlue
import com.rajiya.ai.ui.theme.ErrorRed
import com.rajiya.ai.ui.theme.IceWhite
import com.rajiya.ai.ui.theme.MutedBlue
import com.rajiya.ai.ui.theme.NavySurface
import com.rajiya.ai.ui.theme.NeonCyan
import com.rajiya.ai.ui.theme.VoidBlack
import com.rajiya.ai.voice.TranscriptLine
import com.rajiya.ai.voice.TranscriptRole
import com.rajiya.ai.voice.VoiceError
import com.rajiya.ai.voice.VoiceNotice

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Live voice screen. With [autoStart] (Home and Chat mic buttons) the session starts as soon as the
 * screen opens, after the microphone explanation dialog if the permission isn't granted yet.
 */
@Composable
fun VoiceScreen(
    viewModel: RajiyaViewModel,
    autoStart: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenChat: () -> Unit
) {
    val ui by viewModel.voice.ui.collectAsStateWithLifecycle()
    val levelState = viewModel.voice.level.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val view = LocalView.current

    var showRationale by rememberSaveable { mutableStateOf(false) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var deniedForever by rememberSaveable { mutableStateOf(false) }
    var autoStartHandled by rememberSaveable { mutableStateOf(false) }

    val active = ui.state != VoiceState.DISCONNECTED

    // Keep the screen awake only while a session runs.
    DisposableEffect(active) {
        view.keepScreenOn = active
        onDispose { view.keepScreenOn = false }
    }
    // Leaving this screen ends the session and releases the mic (but not on rotation).
    DisposableEffect(Unit) {
        onDispose {
            if (activity?.isChangingConfigurations != true) viewModel.stopVoice()
        }
    }

    fun hasMicPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            denied = false
            deniedForever = false
            viewModel.startVoice()
        } else {
            denied = true
            deniedForever = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
        }
    }

    fun onStartTapped() {
        if (hasMicPermission()) {
            denied = false
            deniedForever = false
            viewModel.startVoice()
        } else {
            showRationale = true // explain first, then ask
        }
    }

    // One-tap voice: start once when opened from a mic button.
    LaunchedEffect(autoStart) {
        if (autoStart && !autoStartHandled) {
            autoStartHandled = true
            if (ui.state == VoiceState.DISCONNECTED) onStartTapped()
        }
    }

    fun openAppSettings() {
        val intent = Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, R.string.open_settings_failed, Toast.LENGTH_SHORT).show()
        }
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            containerColor = NavySurface,
            titleContentColor = IceWhite,
            textContentColor = MutedBlue,
            title = { Text(stringResource(R.string.perm_title)) },
            text = { Text(stringResource(R.string.perm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text(stringResource(R.string.perm_continue), color = NeonCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showRationale = false }) {
                    Text(stringResource(R.string.perm_cancel), color = MutedBlue)
                }
            }
        )
    }

    RajiyaBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScreenHeader(
                    title = stringResource(R.string.voice_title),
                    onBack = onBack,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.nav_settings),
                        tint = MutedBlue
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AiOrb(state = ui.state, diameter = 180.dp, level = { levelState.value })
                Text(
                    text = stringResource(ui.state.labelRes).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    modifier = Modifier.padding(top = 8.dp)
                )

                if (active && ui.muted) {
                    StatusChip(
                        text = stringResource(R.string.voice_muted_chip),
                        color = AlertAmber,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                val hint = when {
                    ui.notice == VoiceNotice.GOING_AWAY -> stringResource(R.string.voice_notice_going_away)
                    ui.notice == VoiceNotice.RECONNECTING -> stringResource(R.string.voice_notice_reconnecting)
                    ui.micPaused -> stringResource(R.string.voice_mic_paused)
                    active && !ui.longSessions -> stringResource(R.string.voice_short_sessions)
                    !active && ui.error == null && !denied && ui.transcript.isEmpty() ->
                        stringResource(R.string.voice_hint_idle)
                    else -> null
                }
                if (hint != null) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedBlue,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp, start = 12.dp, end = 12.dp)
                    )
                }

                AudioVisualizer(
                    state = ui.state,
                    level = { levelState.value },
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                )

                Transcript(
                    lines = ui.transcript,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }

            val error = ui.error
            if (error != null) {
                ErrorCard(
                    error = error,
                    message = context.voiceErrorText(error),
                    canUseStandardModel = settings.liveModel == LiveModel.GEMINI_3_8_LIVE_EXTENDED &&
                        (error is VoiceError.ModelUnavailable || error is VoiceError.SetupRejected),
                    onTryAgain = ::onStartTapped,
                    onUseStandardModel = {
                        viewModel.setLiveModel(LiveModel.GEMINI_3_8_LIVE)
                        onStartTapped()
                    },
                    onOpenSettings = onOpenSettings,
                    onUseTextChat = onOpenChat
                )
            } else if (denied && !active) {
                PermissionCard(
                    forever = deniedForever,
                    onOpenAppSettings = ::openAppSettings,
                    onTryAgain = { showRationale = true },
                    onUseTextChat = onOpenChat
                )
            }

            // Controls: Mute | Start/Stop | Interrupt
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                NeonIconButton(
                    label = stringResource(if (ui.muted) R.string.voice_unmute else R.string.voice_mute),
                    onClick = viewModel::toggleMute,
                    enabled = active,
                    accent = if (ui.muted) AlertAmber else NeonCyan
                ) {
                    Icon(
                        painter = painterResource(if (ui.muted) R.drawable.ic_mic_off else R.drawable.ic_mic),
                        contentDescription = stringResource(
                            if (ui.muted) R.string.cd_voice_unmute else R.string.cd_voice_mute
                        ),
                        tint = if (ui.muted) AlertAmber else NeonCyan
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HaloButton(
                        onClick = { if (active) viewModel.stopVoice() else onStartTapped() },
                        gradient = if (active) listOf(ErrorRed, Color(0xFFB0264A)) else listOf(NeonCyan, ElectricBlue),
                        halo = if (active) ErrorRed else NeonCyan,
                        level = { levelState.value }
                    ) {
                        Icon(
                            painter = painterResource(if (active) R.drawable.ic_stop else R.drawable.ic_mic),
                            contentDescription = stringResource(
                                if (active) R.string.cd_voice_stop else R.string.cd_voice_start
                            ),
                            tint = if (active) Color.White else VoidBlack,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Text(
                        text = stringResource(if (active) R.string.voice_btn_stop else R.string.voice_btn_start).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) ErrorRed else NeonCyan
                    )
                }

                NeonIconButton(
                    label = stringResource(R.string.voice_interrupt),
                    onClick = viewModel::interrupt,
                    enabled = ui.state == VoiceState.SPEAKING
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_volume_off),
                        contentDescription = stringResource(R.string.cd_voice_interrupt),
                        tint = NeonCyan
                    )
                }
            }
        }
    }
}

@Composable
private fun Transcript(lines: List<TranscriptLine>, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size, lines.lastOrNull()?.text?.length) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }
    if (lines.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.voice_transcript_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedBlue.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
        }
        return
    }
    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(lines, key = { it.id }) { line ->
            val isUser = line.role == TranscriptRole.USER
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
            ) {
                Text(
                    text = stringResource(if (isUser) R.string.voice_you else R.string.voice_assistant).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) MutedBlue else NeonCyan
                )
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (line.finished) IceWhite else IceWhite.copy(alpha = 0.75f),
                    textAlign = if (isUser) TextAlign.End else TextAlign.Start
                )
            }
        }
    }
}

@Composable
private fun ErrorCard(
    error: VoiceError,
    message: String,
    canUseStandardModel: Boolean,
    onTryAgain: () -> Unit,
    onUseStandardModel: () -> Unit,
    onOpenSettings: () -> Unit,
    onUseTextChat: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), tint = ErrorRed, padding = 12.dp) {
        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = IceWhite)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = if (canUseStandardModel) onUseStandardModel else onTryAgain) {
                Text(
                    stringResource(if (canUseStandardModel) R.string.voice_use_standard_live else R.string.voice_try_again)
                )
            }
            if (error.suggestsSettings) {
                TextButton(onClick = onOpenSettings) {
                    Text(stringResource(R.string.nav_settings), color = NeonCyan)
                }
            }
            TextButton(onClick = onUseTextChat) {
                Text(stringResource(R.string.voice_use_text_chat), color = NeonCyan)
            }
        }
    }
}

@Composable
private fun PermissionCard(
    forever: Boolean,
    onOpenAppSettings: () -> Unit,
    onTryAgain: () -> Unit,
    onUseTextChat: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), tint = ErrorRed, padding = 12.dp) {
        Text(
            text = stringResource(if (forever) R.string.perm_denied_forever else R.string.perm_denied),
            style = MaterialTheme.typography.bodyMedium,
            color = IceWhite
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = if (forever) onOpenAppSettings else onTryAgain) {
                Text(stringResource(if (forever) R.string.perm_open_settings else R.string.voice_try_again))
            }
            TextButton(onClick = onUseTextChat) {
                Text(stringResource(R.string.voice_use_text_chat), color = NeonCyan)
            }
        }
    }
}
