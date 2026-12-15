package com.aarush.monoalarm.engine

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aarush.monoalarm.data.AlarmDao
import com.aarush.monoalarm.data.AlarmDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    @SuppressLint("InlinedApi")
    private val allowedActions = setOf(
        Intent.ACTION_LOCKED_BOOT_COMPLETED,
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
        AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
    )

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in allowedActions) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                BootRescheduler.rescheduleAll(
                    context,
                    AlarmDatabase.get(context).alarmDao(),
                    now = System.currentTimeMillis(),
                    currentlyRingingId = AlarmForegroundService.state.value.alarm?.id
                )
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * Re-registers every enabled alarm after a reboot, clock change or app update.
 * Kept separate from the receiver so it can be tested without a real boot.
 */
internal object BootRescheduler {
    suspend fun rescheduleAll(context: Context, dao: AlarmDao, now: Long, currentlyRingingId: Long?) {
        dao.getEnabled().forEach { alarm ->
            if (alarm.id == currentlyRingingId) return@forEach
            val hasPendingSnooze = alarm.activeSnoozeCount > 0 && alarm.nextTriggerEpochMs > now
            val expiredOneShot = alarm.repeatDaysBitmask == 0 && alarm.nextTriggerEpochMs in 1..now
            when {
                hasPendingSnooze -> {
                    AlarmScheduler.schedule(
                        context, alarm,
                        triggerOverrideMs = alarm.nextTriggerEpochMs,
                        isSnooze = true
                    )
                }
                expiredOneShot -> {
                    AlarmScheduler.cancel(context, alarm.id)
                    dao.update(alarm.copy(enabled = false, activeSnoozeCount = 0))
                }
                else -> {
                    val nextMs = AlarmScheduler.schedule(context, alarm)
                    dao.update(alarm.copy(nextTriggerEpochMs = nextMs, activeSnoozeCount = 0))
                }
            }
        }
    }
}
