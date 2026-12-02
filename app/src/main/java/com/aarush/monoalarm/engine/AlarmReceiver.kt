package com.aarush.monoalarm.engine

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.aarush.monoalarm.MonoAlarmApp
import com.aarush.monoalarm.R
import com.aarush.monoalarm.ui.ringing.RingingActivity

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
        if (alarmId <= 0L) return
        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val handoffLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MonoAlarm:Handoff")
        handoffLock.acquire(10_000L)

        val svcIntent = Intent(context, AlarmForegroundService::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmScheduler.EXTRA_IS_SNOOZE, isSnooze)
        }
        try {
            ContextCompat.startForegroundService(context, svcIntent)
        } catch (_: Exception) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val pi = PendingIntent.getActivity(
                context, alarmId.toInt(),
                Intent(context, RingingActivity::class.java)
                    .putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                    .putExtra(AlarmScheduler.EXTRA_IS_SNOOZE, isSnooze),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val fallback = NotificationCompat.Builder(context, MonoAlarmApp.CHANNEL_ALARM_ACTIVE)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle("MonoAlarm")
                .setContentText("Tap to open alarm")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setFullScreenIntent(pi, true)
                .build()
            nm.notify(4202 + (alarmId.toInt() and 0x0FFF), fallback)
        } finally {
            if (handoffLock.isHeld) handoffLock.release()
        }
    }
}
