package com.dark.assistant

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) {}
        setContent {
            MaterialTheme(darkColorScheme(
                primary = Color(0xFF22D3EE), secondary = Color(0xFF8B5CF6),
                background = Color(0xFF050816), surface = Color(0xFF0D1330))) {
                Surface(Modifier.fillMaxSize()) {
                    Gate { DarkApp { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "r") } }
                }
            }
        }
    }

    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}

@Composable
fun DarkApp(speak: (String) -> Unit) {
    val c = LocalContext.current
    val log = remember { mutableStateListOf("DARK: Hello, I'm DARK.") }
    var text by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }

    fun send(s: String) {
        if (s.isBlank()) return
        val reply = runCommand(c, s)
        log.add("You: $s"); log.add("DARK: $reply"); speak(reply); text = ""
    }
    val voice = rememberLauncherForActivityResult(StartActivityForResult()) {
        send(it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: "")
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("DARK AI", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text(SimpleDateFormat("EEE, d MMM  h:mm a", Locale.getDefault()).format(now) + "  •  🔋 ${battery(c)}%")
        Box(Modifier.padding(16.dp).size(120.dp)
            .border(3.dp, MaterialTheme.colorScheme.secondary, CircleShape),
            contentAlignment = Alignment.Center) {
            Text("D", fontSize = 56.sp, color = MaterialTheme.colorScheme.primary)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(log.size) { Text(log[it], Modifier.padding(vertical = 4.dp)) }
        }
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Command") })
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button({ send(text) }) { Text("Send") }
            Button({
                val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                runCatching { voice.launch(i) }.onFailure { log.add("DARK: Voice input unavailable") }
            }) { Text("🎤 Speak") }
        }
    }
}
