package com.dark.assistant.ui.home

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.dark.assistant.data.DarkPreferences
import com.dark.assistant.live.LiveVoiceSession
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dark.assistant.ui.orb.OrbState
import com.dark.assistant.ui.orb.OrbView
import com.dark.assistant.ui.theme.Gray

@Composable
fun HomeScreen(hasKey: Boolean, onSettings: () -> Unit) {
    var debug by remember { mutableStateOf(false) }
    var testState by remember { mutableStateOf(OrbState.STANDBY) }
    var testLevel by remember { mutableFloatStateOf(0f) }
    var live by remember { mutableStateOf(OrbState.STANDBY) }
    var liveLevel by remember { mutableFloatStateOf(0f) }
    var note by remember { mutableStateOf<String?>(null) }
    var session by remember { mutableStateOf<LiveVoiceSession?>(null) }
    val context = LocalContext.current as ComponentActivity

    fun talk() {
        val prefs = DarkPreferences(context)
        val next = LiveVoiceSession(context, prefs.apiKey, prefs.voice, { live = it }, { liveLevel = it }) {
            note = it; session = null
        }
        session = next
        next.start()
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) talk() else note = "mic permission needed"
    }
    DisposableEffect(Unit) {
        val watch = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) session?.stop() }
        context.lifecycle.addObserver(watch)
        onDispose { context.lifecycle.removeObserver(watch); session?.stop() }
    }
    LaunchedEffect(note) { if (note != null) { delay(4500); note = null } }
    val state = if (debug) testState else live
    val level = if (debug) testLevel else liveLevel

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("settings", Modifier.align(Alignment.End).clickable(onClick = onSettings))
        OrbView(state, level, Modifier.weight(1f).fillMaxWidth().pointerInput(hasKey) {
            detectTapGestures {
                val running = session
                if (running != null) running.stop()
                else if (hasKey) ask.launch(Manifest.permission.RECORD_AUDIO)
            }
        })
        Text(
            if (!hasKey) "add your api key in settings" else note ?: state.name.lowercase(),
            color = Gray, fontFamily = FontFamily.Monospace, letterSpacing = 2.4.sp,
            modifier = Modifier.pointerInput(Unit) {
                detectTapGestures(onLongPress = { debug = !debug })
            }.padding(16.dp)
        )
        // Hidden test controls: long-press the status word.
        if (debug) {
            Row {
                OrbState.entries.forEach {
                    TextButton(onClick = { testState = it }, contentPadding = PaddingValues(6.dp)) {
                        Text(it.name.lowercase(), fontSize = 12.sp)
                    }
                }
            }
            Slider(value = testLevel, onValueChange = { testLevel = it })
        }
    }
}
