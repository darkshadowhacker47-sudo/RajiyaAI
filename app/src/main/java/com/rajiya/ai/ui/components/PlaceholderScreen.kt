package com.rajiya.ai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rajiya.ai.ui.theme.Cyan
import com.rajiya.ai.ui.theme.SpaceBlack
import com.rajiya.ai.ui.theme.TextMuted

@Composable
fun PlaceholderScreen(title: String, phase: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpaceBlack)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium, color = Cyan)
        Spacer(Modifier.height(8.dp))
        Text(text = "Coming in $phase", color = TextMuted)
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = onBack) { Text("BACK") }
    }
}
