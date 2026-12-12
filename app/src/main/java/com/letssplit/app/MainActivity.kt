package com.letssplit.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.letssplit.app.ui.LetsSplitApp
import com.letssplit.app.ui.theme.LetsSplitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LetsSplitTheme {
                LetsSplitApp()
            }
        }
    }
}
