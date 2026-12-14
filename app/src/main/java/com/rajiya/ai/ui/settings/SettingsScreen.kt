package com.rajiya.ai.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajiya.ai.R
import com.rajiya.ai.core.model.ConnectionStatus
import com.rajiya.ai.data.gemini.Availability
import com.rajiya.ai.data.gemini.GenerationMethod
import com.rajiya.ai.data.gemini.LiveModel
import com.rajiya.ai.data.gemini.LiveVoice
import com.rajiya.ai.data.gemini.ReplyLanguage
import com.rajiya.ai.data.gemini.TextModel
import com.rajiya.ai.ui.RajiyaViewModel
import com.rajiya.ai.ui.components.GlassCard
import com.rajiya.ai.ui.components.RajiyaBackground
import com.rajiya.ai.ui.components.ScreenHeader
import com.rajiya.ai.ui.components.StatusChip
import com.rajiya.ai.ui.components.color
import com.rajiya.ai.ui.components.errorText
import com.rajiya.ai.ui.components.rajiyaTextFieldColors
import com.rajiya.ai.ui.theme.AlertAmber
import com.rajiya.ai.ui.theme.ElectricBlue
import com.rajiya.ai.ui.theme.SignalGreen
import com.rajiya.ai.ui.theme.ErrorRed
import com.rajiya.ai.ui.theme.IceWhite
import com.rajiya.ai.ui.theme.MutedBlue
import com.rajiya.ai.ui.theme.NeonCyan
import com.rajiya.ai.ui.theme.VoidBlack

private const val AI_STUDIO_KEY_URL = "https://aistudio.google.com/app/apikey"

@Composable
fun SettingsScreen(viewModel: RajiyaViewModel, onBack: () -> Unit) {
    val key by viewModel.key.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var keyVisible by rememberSaveable { mutableStateOf(false) }

    RajiyaBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            ScreenHeader(title = stringResource(R.string.nav_settings), onBack = onBack)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ---- API key ----
                SectionCard(title = stringResource(R.string.settings_api_section)) {
                    StatusChip(
                        text = stringResource(key.status.labelRes),
                        color = key.status.color()
                    )

                    OutlinedTextField(
                        value = key.draft,
                        onValueChange = viewModel::onKeyDraftChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.settings_key_label)) },
                        placeholder = { Text(stringResource(R.string.settings_key_hint)) },
                        singleLine = true,
                        enabled = key.loaded,
                        visualTransformation = if (keyVisible) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { keyVisible = !keyVisible }) {
                                Icon(
                                    painter = painterResource(if (keyVisible) R.drawable.ic_eye_off else R.drawable.ic_eye),
                                    contentDescription = stringResource(
                                        if (keyVisible) R.string.cd_hide_key else R.string.cd_show_key
                                    ),
                                    tint = MutedBlue
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = rajiyaTextFieldColors()
                    )

                    if (key.hasUnsavedChanges) {
                        Text(
                            text = stringResource(R.string.key_unsaved),
                            style = MaterialTheme.typography.labelSmall,
                            color = AlertAmber
                        )
                    }
                    if (key.status == ConnectionStatus.CONNECTED && key.hasUnsavedChanges) {
                        Text(
                            text = stringResource(R.string.key_connected_unsaved),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedBlue
                        )
                    }
                    key.detail?.let { error ->
                        Text(
                            text = context.errorText(error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorRed
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = viewModel::saveApiKey,
                            enabled = key.loaded && key.hasUnsavedChanges,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = IceWhite
                            )
                        ) { Text(stringResource(R.string.btn_save_key)) }

                        OutlinedButton(
                            onClick = viewModel::testConnection,
                            enabled = key.loaded && key.draft.isNotBlank() &&
                                key.status != ConnectionStatus.CHECKING,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan)
                        ) { Text(stringResource(R.string.btn_test_connection)) }
                    }

                    Button(
                        onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AI_STUDIO_KEY_URL)))
                            } catch (e: ActivityNotFoundException) {
                                Toast.makeText(context, R.string.no_browser, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = VoidBlack
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.btn_get_key),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Text(
                        text = stringResource(R.string.get_key_explain),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedBlue
                    )
                }

                // ---- Text model ----
                SectionCard(title = stringResource(R.string.settings_model_section)) {
                    TextModel.entries.forEach { model ->
                        OptionRow(
                            selected = settings.model == model,
                            title = model.displayName,
                            subtitle = stringResource(model.descriptionRes),
                            availability = models.availabilityOf(model.id, GenerationMethod.TEXT),
                            checkFailed = models.error != null,
                            onClick = { viewModel.setModel(model) }
                        )
                    }
                }

                // ---- Reply language ----
                SectionCard(title = stringResource(R.string.settings_language_section)) {
                    ReplyLanguage.entries.forEach { language ->
                        OptionRow(
                            selected = settings.language == language,
                            title = stringResource(language.labelRes),
                            subtitle = null,
                            availability = null,
                            onClick = { viewModel.setLanguage(language) }
                        )
                    }
                }

                // ---- Live voice model ----
                SectionCard(title = stringResource(R.string.settings_live_model_section)) {
                    LiveModel.entries.forEach { model ->
                        OptionRow(
                            selected = settings.liveModel == model,
                            title = model.displayName,
                            subtitle = stringResource(model.descriptionRes),
                            availability = models.availabilityOf(model.id, GenerationMethod.LIVE),
                            checkFailed = models.error != null,
                            onClick = { viewModel.setLiveModel(model) }
                        )
                    }
                }

                // ---- Assistant voice ----
                SectionCard(title = stringResource(R.string.settings_voice_section)) {
                    LiveVoice.entries.forEach { voice ->
                        OptionRow(
                            selected = settings.voice == voice,
                            title = voice.apiName,
                            subtitle = voice.trait,
                            availability = null,
                            onClick = { viewModel.setVoice(voice) }
                        )
                    }
                }

                // ---- Privacy ----
                SectionCard(title = stringResource(R.string.settings_privacy_section)) {
                    Text(
                        text = stringResource(R.string.settings_privacy_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedBlue
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = NeonCyan
        )
        content()
    }
}

@Composable
private fun OptionRow(
    selected: Boolean,
    title: String,
    subtitle: String?,
    availability: Availability?,
    onClick: () -> Unit,
    checkFailed: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = NeonCyan, unselectedColor = MutedBlue)
        )
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = IceWhite)
            if (subtitle != null) {
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedBlue)
            }
            if (availability != null) {
                val (label, color) = when (availability) {
                    Availability.AVAILABLE -> stringResource(R.string.avail_available) to SignalGreen
                    Availability.NOT_LISTED -> stringResource(R.string.avail_not_listed) to ErrorRed
                    Availability.NO_METHOD -> stringResource(R.string.avail_no_method) to AlertAmber
                    Availability.CHECKING -> stringResource(R.string.avail_checking) to MutedBlue
                    Availability.UNKNOWN -> stringResource(
                        if (checkFailed) R.string.avail_failed else R.string.avail_unknown
                    ) to MutedBlue
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
