package com.arthistoryquiz.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.arthistoryquiz.app.ui.ArtHistoryQuizRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as ArtHistoryQuizApp).container
        setContent {
            ArtHistoryQuizRoot(container)
        }
    }
}
