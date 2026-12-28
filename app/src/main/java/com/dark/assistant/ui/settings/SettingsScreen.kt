package com.dark.assistant.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.dark.assistant.data.DarkPreferences
import com.dark.assistant.data.VOICES
import com.dark.assistant.live.testKey
import com.dark.assistant.live.VoicePreviewPlayer
import androidx.compose.ui.platform.LocalContext
import com.dark.assistant.ui.theme.Gray
import kotlinx.coroutines.launch

@Composable
private fun Line(label: String, value: String = "", onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 20.dp)) {
        Text(label, Modifier.weight(1f))
        Text(value, color = Gray)
    }
    val hair = with(LocalDensity.current) { 1.toDp() }
    HorizontalDivider(thickness = hair, color = MaterialTheme.colorScheme.outline)
}

@Composable
fun SettingsScreen(prefs: DarkPreferences, light: Boolean, onTheme: (Boolean) -> Unit, onBack: () -> Unit) {
    var page by remember { mutableStateOf("main") }
    var key by remember { mutableStateOf(prefs.apiKey) }
    var draft by remember { mutableStateOf("") }
    var voice by remember { mutableStateOf(prefs.voice) }
    var wake by remember { mutableStateOf(prefs.wakeWord) }
    var test by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var status by remember { mutableStateOf("") }
    val context = LocalContext.current
    val preview = remember { VoicePreviewPlayer(context) { status = it } }
    DisposableEffect(page) { onDispose { preview.stop() } }
    BackHandler { if (page == "main") onBack() else page = "main" }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding().padding(24.dp).verticalScroll(rememberScrollState())
    ) {
        when (page) {
            "key" -> {
                Text("api key", color = Gray)
                BasicTextField(
                    draft, { draft = it }, Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onBackground),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground)
                )
                Line("paste") { draft = clipboard.getText()?.text?.trim() ?: draft }
                Line("clear") { draft = "" }
                Line("save") { prefs.apiKey = draft; key = prefs.apiKey; test = ""; page = "main" }
                Line("cancel") { page = "main" }
            }
            "voice" -> {
                Text(status.ifEmpty { "voice" }, color = Gray)
                VOICES.forEach { name ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (name == voice) name.lowercase() + "  (selected)" else name.lowercase(),
                            Modifier.weight(1f).clickable { prefs.voice = name; voice = name }
                                .padding(vertical = 20.dp)
                        )
                        Text("play", color = Gray, modifier = Modifier.clickable {
                            prefs.voice = name; voice = name
                            if (key.isEmpty()) status = "add your api key first"
                            else preview.start(key, name)
                        }.padding(16.dp))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
                Line("back") { page = "main" }
            }
            else -> {
                Line("api key", if (key.isEmpty()) "not set" else "........" + key.takeLast(4)) {
                    draft = key; page = "key"
                }
                if (key.isNotEmpty()) Line("test", test) {
                    if (test != "testing") scope.launch { test = "testing"; test = testKey(key) }
                }
                Line("voice", voice.lowercase()) { page = "voice" }
                Line("wake word", if (wake) "on" else "off") { wake = !wake; prefs.wakeWord = wake }
                Line("theme", if (light) "white" else "black") { onTheme(!light) }
                Line("back") { onBack() }
            }
        }
    }
}
