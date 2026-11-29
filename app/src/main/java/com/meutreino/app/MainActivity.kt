package com.meutreino.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.meutreino.app.ui.MeuTreinoTheme
import com.meutreino.app.ui.TreinoNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MeuTreinoTheme {
                TreinoNavHost()
            }
        }
    }
}
