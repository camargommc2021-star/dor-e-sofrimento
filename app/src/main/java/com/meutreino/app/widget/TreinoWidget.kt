package com.meutreino.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.action.actionStartActivity
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.meutreino.app.MainActivity
import com.meutreino.app.TreinoApp
import com.meutreino.app.data.WidgetInfo

class TreinoWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val info = (context.applicationContext as TreinoApp).repository.widgetInfo()
        provideContent { WidgetContent(info) }
    }
}

class TreinoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TreinoWidget()
}

private val Bg = Color(0xFF16161B)
private val Accent = Color(0xFFFF5A3C)
private val TextMain = Color(0xFFF2EFEE)
private val TextDim = Color(0xFFB4AFAD)

@Composable
private fun WidgetContent(info: WidgetInfo) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(Bg)
            .padding(16.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "DOR E SOFRIMENTO",
            style = TextStyle(color = ColorProvider(Accent), fontSize = 11.sp, fontWeight = FontWeight.Bold),
        )
        Spacer(GlanceModifier.height(6.dp))
        val title = when {
            info.activeRoutine != null -> "Treino em andamento"
            info.nextRoutine != null -> "Hoje: ${info.nextRoutine}"
            else -> "Monte sua primeira ficha"
        }
        Text(
            title,
            maxLines = 2,
            style = TextStyle(color = ColorProvider(TextMain), fontSize = 18.sp, fontWeight = FontWeight.Bold),
        )
        Spacer(GlanceModifier.height(4.dp))
        val last = when (val d = info.daysSinceLast) {
            null -> "Nenhum treino ainda"
            0L -> "Treinou hoje"
            1L -> "Último treino: ontem"
            else -> "Último treino: há $d dias"
        }
        if (info.cycleTotal > 0) {
            Text(
                "Ciclo ${info.cycleNumber} · ${info.cycleDone} de ${info.cycleTotal} fichas",
                style = TextStyle(color = ColorProvider(Accent), fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
        }
        Text(
            "🔥 ${info.streakWeeks} sem. seguidas · ${info.weekCount} nesta semana",
            style = TextStyle(color = ColorProvider(TextDim), fontSize = 12.sp),
        )
        Text(last, style = TextStyle(color = ColorProvider(TextDim), fontSize = 12.sp))
    }
}
