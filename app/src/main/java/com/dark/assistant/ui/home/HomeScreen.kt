package com.dark.assistant.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dark.assistant.ui.orb.OrbState
import com.dark.assistant.ui.orb.OrbView
import com.dark.assistant.ui.theme.Gray

@Composable
fun HomeScreen() {
    var state by remember { mutableStateOf(OrbState.STANDBY) }
    var level by remember { mutableFloatStateOf(0f) }
    var debug by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        OrbView(state, level, Modifier.weight(1f).fillMaxWidth())
        Text(
            state.name.lowercase(),
            color = Gray, fontFamily = FontFamily.Monospace, letterSpacing = 2.4.sp,
            modifier = Modifier.pointerInput(Unit) {
                detectTapGestures(onLongPress = { debug = !debug })
            }.padding(16.dp)
        )
        // Hidden test controls: long-press the status word.
        if (debug) {
            Row {
                OrbState.entries.forEach {
                    TextButton(onClick = { state = it }, contentPadding = PaddingValues(6.dp)) {
                        Text(it.name.lowercase(), fontSize = 12.sp)
                    }
                }
            }
            Slider(value = level, onValueChange = { level = it })
        }
    }
}
