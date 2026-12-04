package com.rajiya.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.rajiya.ai.ui.navigation.RajiyaNavHost
import com.rajiya.ai.ui.theme.RajiyaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RajiyaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    RajiyaNavHost()
                }
            }
        }
    }
}
