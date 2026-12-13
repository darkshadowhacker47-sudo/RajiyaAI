package com.rajiya.ai

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.rajiya.ai.navigation.RajiyaNavHost
import com.rajiya.ai.ui.RajiyaViewModel
import com.rajiya.ai.ui.theme.RajiyaTheme

class MainActivity : ComponentActivity() {
    private val viewModel: RajiyaViewModel by viewModels()

    override fun onStop() {
        // Rotation also stops the activity; only a real move to the background ends the voice session.
        if (!isChangingConfigurations) viewModel.onAppBackgrounded()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            RajiyaTheme {
                RajiyaNavHost(viewModel = viewModel)
            }
        }
    }
}
