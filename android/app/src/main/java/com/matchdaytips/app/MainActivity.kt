package com.matchdaytips.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.matchdaytips.app.ui.MainViewModel
import com.matchdaytips.app.ui.MatchdayApp
import com.matchdaytips.app.ui.MatchdayTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MatchdayTheme {
                MatchdayApp(viewModel)
            }
        }
    }
}
