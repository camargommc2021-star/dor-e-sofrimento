package com.meutreino.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.meutreino.app.R
import com.meutreino.app.TreinoApp
import com.meutreino.app.data.ReminderConfig
import com.meutreino.app.data.Stats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/** Lembretes nos dias de treino escolhidos. */
object Reminders {
    const val ACTION_REMIND = "com.meutreino.app.REMIND"

    fun reschedule(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(context)
        am.cancel(pi)
        val config = (context.applicationContext as TreinoApp).prefs.reminder.value
        val next = nextTrigger(config) ?: return
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
    }

    fun nextTrigger(config: ReminderConfig, now: ZonedDateTime = ZonedDateTime.now()): Long? {
        if (!config.enabled || config.days.isEmpty()) return null
        for (offset in 0..7) {
            val day = now.toLocalDate().plusDays(offset.toLong())
            if (day.dayOfWeek.value !in config.days) continue
            val time = day.atTime(config.hour, config.minute).atZone(now.zone)
            if (time.isAfter(now)) return time.toInstant().toEpochMilli()
        }
        return null
    }

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            10,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Reminders.ACTION_REMIND -> {
                val pending = goAsync()
                val app = context.applicationContext as TreinoApp
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val repo = app.repository
                        val last = repo.dao.getLastFinishedSession()
                        val trainedToday = last != null && Stats.daysSince(last.startedAt) == 0L
                        val active = repo.dao.getActiveSession()
                        if (!trainedToday && active == null) {
                            val next = repo.nextRoutine()?.name
                            val notification = NotificationCompat.Builder(context, Notifications.CH_REMINDER)
                                .setSmallIcon(R.drawable.ic_stat_dumbbell)
                                .setContentTitle("Hora da dor e do sofrimento 💀")
                                .setContentText(if (next != null) "Hoje é dia de $next. Bora?" else "Bora treinar?")
                                .setAutoCancel(true)
                                .setContentIntent(Notifications.openApp(context))
                                .build()
                            Notifications.show(context, Notifications.ID_REMINDER, notification)
                        }
                        Reminders.reschedule(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Reminders.reschedule(context)
                RestTimer.restoreAfterBoot(context)
            }
        }
    }
}
