package com.meutreino.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.meutreino.app.R
import com.meutreino.app.TreinoApp
import com.meutreino.app.data.Prefs

/**
 * Cronômetro de descanso que continua funcionando com o app fechado:
 * - uma notificação mostra a contagem regressiva;
 * - um alarme dispara no fim e mostra uma notificação com som e vibração.
 */
object RestTimer {
    const val ACTION_DONE = "com.meutreino.app.REST_DONE"
    const val ACTION_SKIP = "com.meutreino.app.REST_SKIP"
    const val ACTION_ADD = "com.meutreino.app.REST_ADD"

    private fun prefs(context: Context): Prefs = (context.applicationContext as TreinoApp).prefs

    fun start(context: Context, seconds: Int, sessionId: Long) {
        val p = prefs(context)
        val end = System.currentTimeMillis() + seconds * 1000L
        p.restEndAt = end
        p.restTotal = seconds
        p.restSessionId = sessionId
        Notifications.cancel(context, Notifications.ID_REST_DONE)
        schedule(context, end)
        showRunning(context, end, sessionId)
    }

    fun adjust(context: Context, deltaSeconds: Int) {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        if (p.restEndAt <= now) return
        val end = p.restEndAt + deltaSeconds * 1000L
        if (end <= now + 500) {
            cancel(context)
            return
        }
        p.restEndAt = end
        val remaining = ((end - now) / 1000).toInt()
        if (remaining > p.restTotal) p.restTotal = remaining
        schedule(context, end)
        showRunning(context, end, p.restSessionId)
    }

    fun cancel(context: Context) {
        prefs(context).restEndAt = 0L
        alarmManager(context)?.cancel(donePendingIntent(context))
        Notifications.cancel(context, Notifications.ID_REST)
    }

    /** Milissegundos restantes (0 se não há descanso rodando). */
    fun remainingMs(context: Context): Long =
        (prefs(context).restEndAt - System.currentTimeMillis()).coerceAtLeast(0L)

    fun restoreAfterBoot(context: Context) {
        val p = prefs(context)
        if (p.restEndAt > System.currentTimeMillis()) schedule(context, p.restEndAt) else p.restEndAt = 0L
    }

    internal fun onAlarm(context: Context) {
        val p = prefs(context)
        if (p.restEndAt == 0L) return
        val left = p.restEndAt - System.currentTimeMillis()
        if (left > 1500) { // disparou cedo (o tempo foi aumentado)
            schedule(context, p.restEndAt)
            return
        }
        val sessionId = p.restSessionId
        p.restEndAt = 0L
        Notifications.cancel(context, Notifications.ID_REST)
        val notification = NotificationCompat.Builder(context, Notifications.CH_REST_DONE)
            .setSmallIcon(R.drawable.ic_stat_dumbbell)
            .setContentTitle("Descanso acabou! 💪")
            .setContentText("Bora pra próxima série.")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVibrate(longArrayOf(0, 400, 200, 400, 200, 400))
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .setContentIntent(Notifications.openApp(context, sessionId))
            .build()
        Notifications.show(context, Notifications.ID_REST_DONE, notification)
    }

    private fun showRunning(context: Context, end: Long, sessionId: Long) {
        val notification = NotificationCompat.Builder(context, Notifications.CH_REST_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_dumbbell)
            .setContentTitle("Descansando…")
            .setContentText("Toque para voltar ao treino")
            .setWhen(end)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setTimeoutAfter((end - System.currentTimeMillis()).coerceAtLeast(1000L) + 2000L)
            .setContentIntent(Notifications.openApp(context, sessionId))
            .addAction(0, "+30s", actionIntent(context, ACTION_ADD, 1))
            .addAction(0, "Pular", actionIntent(context, ACTION_SKIP, 2))
            .build()
        Notifications.show(context, Notifications.ID_REST, notification)
    }

    private fun schedule(context: Context, end: Long) {
        val am = alarmManager(context) ?: return
        val pi = donePendingIntent(context)
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi)
        }
    }

    private fun alarmManager(context: Context): AlarmManager? = context.getSystemService(AlarmManager::class.java)

    private fun donePendingIntent(context: Context): PendingIntent =
        actionIntent(context, ACTION_DONE, 0)

    private fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, RestAlarmReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            RestTimer.ACTION_DONE -> RestTimer.onAlarm(context)
            RestTimer.ACTION_SKIP -> RestTimer.cancel(context)
            RestTimer.ACTION_ADD -> RestTimer.adjust(context, 30)
        }
    }
}
