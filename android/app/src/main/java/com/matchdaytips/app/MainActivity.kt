package com.matchdaytips.app

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.matchdaytips.app.ui.MainViewModel
import com.matchdaytips.app.ui.MatchdayApp
import com.matchdaytips.app.ui.MatchdayTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = getSharedPreferences("settings", Context.MODE_PRIVATE)
        val openWatch = intent.getBooleanExtra(OPEN_WATCH, false)
        setContent {
            var dark by remember { mutableStateOf(settings.getBoolean("dark", true)) }
            LaunchedEffect(dark) {
                // Light status and navigation bar icons on the dark theme, dark ones on the light theme.
                val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(bars, bars)
            }
            MatchdayTheme(dark) {
                MatchdayApp(
                    viewModel,
                    dark = dark,
                    onDark = {
                        dark = it
                        settings.edit().putBoolean("dark", it).apply()
                    },
                    openWatch = openWatch,
                )
            }
        }
    }

    companion object {
        const val OPEN_WATCH = "openWatch"
    }
}
