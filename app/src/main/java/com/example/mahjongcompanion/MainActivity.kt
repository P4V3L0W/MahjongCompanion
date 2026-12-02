package com.example.mahjongcompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    private val model: MahjongViewModel by viewModels { MahjongViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF92D6AF))
            else lightColorScheme(primary = Color(0xFF196346), secondaryContainer = Color(0xFFDDEDE1), background = Color(0xFFF7F7F1))
            MaterialTheme(colorScheme = colors) { MahjongApp(model) }
        }
    }
}
