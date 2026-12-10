package com.artvanced.brickline

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.artvanced.brickline.ui.AppRoot
import com.artvanced.brickline.ui.glass.GlassTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            GlassTheme {
                AppRoot(appContainer)
            }
        }
    }
}
