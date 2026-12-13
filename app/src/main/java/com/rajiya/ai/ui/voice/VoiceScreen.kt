package com.rajiya.ai.ui.voice

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.rajiya.ai.ui.components.RajiyaBackground
import com.rajiya.ai.ui.components.ScreenHeader
import com.rajiya.ai.ui.components.voiceErrorText
import com.rajiya.ai.voice.TranscriptLine
import com.rajiya.ai.voice.TranscriptRole
import com.rajiya.ai.voice.VoiceError
import com.rajiya.ai.voice.VoiceNotice
import com.rajiya.ai.ui.theme.ElectricBlue
import com.rajiya.ai.ui.theme.ErrorRed
import com.rajiya.ai.ui.theme.IceWhite
import com.rajiya.ai.ui.theme.MutedBlue
import com.rajiya.ai.ui.theme.NavySurface
import com.rajiya.ai.ui.theme.NeonCyan
import com.rajiya.ai.ui.theme.VoidBlack

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun VoiceScreen(
    viewModel: RajiyaViewModel,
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

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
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
                AiOrb(state = ui.state, diameter = 190.dp, level = { levelState.value })
                Text(
                    text = stringResource(ui.state.labelRes).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    modifier = Modifier.padding(top = 8.dp)
                )

                val hint = when {
                    ui.notice == VoiceNotice.GOING_AWAY -> stringResource(R.string.voice_notice_going_away)
                    ui.notice == VoiceNotice.RECONNECTING -> stringResource(R.string.voice_notice_reconnecting)
                    ui.micPaused -> stringResource(R.string.voice_mic_paused)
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

            if (ui.error != null) {
                ErrorCard(
                    error = ui.error!!,
                    message = context.voiceErrorText(ui.error!!),
                    canUseStandardModel = settings.liveModel == LiveModel.GEMINI_3_8_LIVE_EXTENDED &&
                        (ui.error is VoiceError.ModelUnavailable || ui.error is VoiceError.SetupRejected),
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (ui.state == VoiceState.SPEAKING) {
                    OutlinedButton(onClick = viewModel::stopSpeaking) {
                        Text(stringResource(R.string.voice_stop_speaking))
                    }
                }
                MainVoiceButton(
                    active = active,
                    onClick = { if (active) viewModel.stopVoice() else onStartTapped() }
                )
                Text(
                    text = stringResource(if (active) R.string.voice_btn_stop else R.string.voice_btn_start).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) ErrorRed else NeonCyan
                )
            }
        }
    }
}

@Composable
private fun MainVoiceButton(active: Boolean, onClick: () -> Unit) {
    val colors = if (active) listOf(ErrorRed, Color(0xFFB0264A)) else listOf(NeonCyan, ElectricBlue)
    Box(
        modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(colors))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(if (active) R.drawable.ic_stop else R.drawable.ic_mic),
            contentDescription = stringResource(if (active) R.string.cd_voice_stop else R.string.cd_voice_start),
            tint = if (active) Color.White else VoidBlack,
            modifier = Modifier.size(36.dp)
        )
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, ErrorRed.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .background(ErrorRed.copy(alpha = 0.08f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, ErrorRed.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .background(ErrorRed.copy(alpha = 0.08f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
