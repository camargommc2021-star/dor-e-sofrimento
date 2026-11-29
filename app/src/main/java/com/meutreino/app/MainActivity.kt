package com.meutreino.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meutreino.app.data.Prefs
import com.meutreino.app.ui.MeuTreinoTheme
import com.meutreino.app.ui.TreinoNavHost

class MainActivity : ComponentActivity() {

    /** Treino a abrir quando o app é aberto pela notificação do descanso. */
    private val pendingSessionId = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readIntent(intent)
        val prefs = (application as TreinoApp).prefs
        setContent {
            val theme by prefs.theme.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val dark = when (theme) {
                Prefs.THEME_LIGHT -> false
                Prefs.THEME_SYSTEM -> systemDark
                else -> true
            }
            // Ícones da barra de status claros no tema escuro e escuros no tema claro
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            MeuTreinoTheme(themeMode = theme) {
                TreinoNavHost(
                    openSessionId = pendingSessionId.value,
                    onSessionOpened = { pendingSessionId.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_SESSION_ID, 0L) ?: 0L
        if (id > 0) pendingSessionId.value = id
        intent?.removeExtra(EXTRA_SESSION_ID)
    }

    companion object {
        const val EXTRA_SESSION_ID = "session_id"
    }
}
