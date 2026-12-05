package com.example.threeking

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.threeking.ui.ThreeKingApp
import com.example.threeking.ui.theme.ThreeKingTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(0xFF1A120C.toInt()),
            navigationBarStyle = SystemBarStyle.dark(0xFF1A120C.toInt()),
        )
        setContent {
            ThreeKingTheme {
                ThreeKingApp()
            }
        }
    }
}
