package com.meutreino.app.notify

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationManagerCompat
import com.meutreino.app.MainActivity

object Notifications {
    const val CH_REST_RUNNING = "rest_running"
    const val CH_REST_DONE = "rest_done"
    const val CH_REMINDER = "reminder"

    const val ID_REST = 1001
    const val ID_REST_DONE = 1002
    const val ID_REMINDER = 1003

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        nm.createNotificationChannel(
            NotificationChannel(CH_REST_RUNNING, "Cronômetro de descanso", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Contagem regressiva enquanto você descansa"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_REST_DONE, "Fim do descanso", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Avisa quando é hora da próxima série"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 400)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_REMINDER, "Lembretes de treino", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Lembra você nos dias de treino"
            }
        )
    }

    fun canNotify(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    @SuppressLint("MissingPermission")
    fun show(context: Context, id: Int, notification: Notification) {
        if (!canNotify(context)) return
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // sem permissão de notificação: ignora
        }
    }

    fun cancel(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)

    fun openApp(context: Context, sessionId: Long? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (sessionId != null) putExtra(MainActivity.EXTRA_SESSION_ID, sessionId)
        }
        return PendingIntent.getActivity(
            context,
            (sessionId ?: 0L).toInt(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
