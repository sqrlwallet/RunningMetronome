package com.kevan.runningmetronome

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kevan.runningmetronome.ui.MetronomeScreen
import com.kevan.runningmetronome.ui.theme.RunningMetronomeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Metronome.init(this)
        // Portrait has lime under the status bar (dark icons); landscape keeps it on a dark strip.
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        enableEdgeToEdge(
            statusBarStyle = if (landscape) SystemBarStyle.dark(Color.TRANSPARENT)
            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            RunningMetronomeTheme {
                MetronomeScreen()
            }
        }
    }
}
