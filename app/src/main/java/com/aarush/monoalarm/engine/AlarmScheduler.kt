package com.aarush.monoalarm.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.aarush.monoalarm.data.AlarmEntity
import com.aarush.monoalarm.ui.MainActivity

object AlarmScheduler {

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
    }

    fun schedule(context: Context, alarm: AlarmEntity, triggerOverrideMs: Long? = null, isSnooze: Boolean = false): Long {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!isSnooze) {
            cancelSlot(context, am, alarm.id, isSnooze = true)
        }
        val triggerMs = triggerOverrideMs ?: AlarmMath.nextTriggerMillis(
            alarm.hour, alarm.minute, alarm.repeatDaysBitmask
        )

        val showIntent = PendingIntent.getActivity(
            context,
            alarm.id.toInt(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val fireIntent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        val operation = PendingIntent.getBroadcast(
            context,
            requestCode(alarm.id, isSnooze),
            fireIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val info = AlarmManager.AlarmClockInfo(triggerMs, showIntent)
        try {
            am.setAlarmClock(info, operation)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, operation)
        }
        return triggerMs
    }

    fun cancel(context: Context, alarmId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelSlot(context, am, alarmId, false)
        cancelSlot(context, am, alarmId, true)
    }

    private fun cancelSlot(context: Context, am: AlarmManager, alarmId: Long, isSnooze: Boolean) {
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode(alarmId, isSnooze),
            Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    private fun requestCode(alarmId: Long, isSnooze: Boolean): Int {
        val base = (alarmId and 0x0FFFFFFF).toInt()
        return if (isSnooze) base or 0x40000000 else base
    }
}
