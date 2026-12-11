package com.rajiya.ai.ui.chat

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajiya.ai.R
import com.rajiya.ai.data.chat.ChatMessage
import com.rajiya.ai.data.chat.ChatRole
import com.rajiya.ai.data.gemini.GeminiError
import com.rajiya.ai.ui.RajiyaViewModel
import com.rajiya.ai.ui.components.RajiyaBackground
import com.rajiya.ai.ui.components.ScreenHeader
import com.rajiya.ai.ui.components.errorText
import com.rajiya.ai.ui.components.rajiyaTextFieldColors
import com.rajiya.ai.ui.theme.ElectricBlue
import com.rajiya.ai.ui.theme.ErrorRed
import com.rajiya.ai.ui.theme.IceWhite
import com.rajiya.ai.ui.theme.MutedBlue
import com.rajiya.ai.ui.theme.NavyElevated
import com.rajiya.ai.ui.theme.NavySurface
import com.rajiya.ai.ui.theme.NeonCyan
import com.rajiya.ai.ui.theme.VoidBlack

@Composable
fun ChatScreen(
    viewModel: RajiyaViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val chat by viewModel.chat.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    var input by rememberSaveable { mutableStateOf("") }

    val lastIsUser = chat.messages.lastOrNull()?.role == ChatRole.USER
    val showRetry = !chat.isSending && lastIsUser
    val itemCount = chat.messages.size + (if (chat.isSending) 1 else 0) + (if (showRetry) 1 else 0)

    LaunchedEffect(itemCount) {
        if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
    }

    // Dictation through the system speech recognizer: needs no RECORD_AUDIO permission in this app.
    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                input = if (input.isBlank()) spoken else input.trimEnd() + " " + spoken
            }
        }
    }

    fun startDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, context.getString(R.string.dictate_prompt))
            settings.language.speechTag?.let { putExtra(RecognizerIntent.EXTRA_LANGUAGE, it) }
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, R.string.dictate_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    fun copy(text: String) {
        clipboard.setText(AnnotatedString(text))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, R.string.chat_copied, Toast.LENGTH_SHORT).show()
        }
    }

    RajiyaBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScreenHeader(
                    title = stringResource(R.string.chat_title),
                    onBack = onBack,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = viewModel::newConversation) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.cd_new_chat),
                        tint = NeonCyan
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (chat.messages.isEmpty() && !chat.isSending) {
                    item(key = "empty") { EmptyState() }
                }
                items(chat.messages, key = { it.id }) { message ->
                    MessageBubble(message = message, onCopy = { copy(message.text) })
                }
                if (chat.isSending) {
                    item(key = "thinking") { ThinkingBubble() }
                }
                if (showRetry) {
                    item(key = "retry") {
                        RetryBubble(
                            error = chat.error,
                            message = chat.error?.let { context.errorText(it) }
                                ?: stringResource(R.string.chat_no_reply),
                            onRetry = viewModel::retry,
                            onOpenSettings = onOpenSettings
                        )
                    }
                }
            }

            InputBar(
                value = input,
                onValueChange = { input = it },
                canSend = input.isNotBlank() && !chat.isSending && chat.loaded,
                onSend = {
                    viewModel.sendMessage(input)
                    input = ""
                },
                onDictate = ::startDictation
            )
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.chat_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = IceWhite,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.chat_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MutedBlue,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun MessageBubble(message: ChatMessage, onCopy: () -> Unit) {
    val isUser = message.role == ChatRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(horizontalAlignment = if (isUser) Alignment.End else Alignment.Start) {
            if (isUser) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                        .clip(RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp))
                        .background(Brush.linearGradient(listOf(NeonCyan, ElectricBlue)))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(text = message.text, style = MaterialTheme.typography.bodyLarge, color = VoidBlack)
                }
            } else {
                val codeBackground = NavyElevated
                val formatted = remember(message.id, message.text) { markdownLite(message.text, codeBackground) }
                Box(
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))
                        .background(NavySurface)
                        .border(1.dp, ElectricBlue.copy(alpha = 0.35f), RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(text = formatted, style = MaterialTheme.typography.bodyLarge, color = IceWhite)
                }
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.size(36.dp),
                    colors = IconButtonDefaults.iconButtonColors(contentColor = MutedBlue)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_copy),
                        contentDescription = stringResource(R.string.cd_copy),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThinkingBubble() {
    val transition = rememberInfiniteTransition(label = "thinking")
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))
            .background(NavySurface)
            .border(1.dp, ElectricBlue.copy(alpha = 0.35f), RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600, delayMillis = index * 180, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot$index"
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(NeonCyan.copy(alpha = alpha), CircleShape)
            )
        }
        Text(
            text = stringResource(R.string.chat_thinking),
            style = MaterialTheme.typography.labelSmall,
            color = MutedBlue,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

@Composable
private fun RetryBubble(
    error: GeminiError?,
    message: String,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onRetry) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(text = stringResource(R.string.chat_retry), modifier = Modifier.padding(start = 6.dp))
            }
            if (error?.isKeyProblem == true) {
                TextButton(onClick = onOpenSettings) {
                    Text(text = stringResource(R.string.chat_open_settings), color = NeonCyan)
                }
            }
        }
    }
}

@Composable
private fun InputBar(
    value: String,
    onValueChange: (String) -> Unit,
    canSend: Boolean,
    onSend: () -> Unit,
    onDictate: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text(stringResource(R.string.chat_input_hint)) },
            maxLines = 5,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = RoundedCornerShape(24.dp),
            colors = rajiyaTextFieldColors()
        )
        IconButton(onClick = onDictate) {
            Icon(
                painter = painterResource(R.drawable.ic_mic),
                contentDescription = stringResource(R.string.cd_dictate),
                tint = NeonCyan
            )
        }
        IconButton(
            onClick = onSend,
            enabled = canSend,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = NeonCyan,
                contentColor = VoidBlack,
                disabledContainerColor = NavyElevated,
                disabledContentColor = MutedBlue
            )
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.cd_send)
            )
        }
    }
}
