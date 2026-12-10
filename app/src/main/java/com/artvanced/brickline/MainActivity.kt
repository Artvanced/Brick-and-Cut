package com.artvanced.brickline

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.artvanced.brickline.ui.AppRoot
import com.artvanced.brickline.ui.glass.GlassTheme

class MainActivity : ComponentActivity() {
    companion object {
        /** Optional start tab: 0 = Brickifier, 1 = Cutliner. */
        const val EXTRA_TAB = "com.artvanced.brickline.TAB"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            GlassTheme {
                AppRoot(appContainer, initialTab = intent?.getIntExtra(EXTRA_TAB, 0) ?: 0)
            }
        }
    }
}
