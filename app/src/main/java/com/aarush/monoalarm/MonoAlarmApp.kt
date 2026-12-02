package com.aarush.monoalarm

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.aarush.monoalarm.data.AlarmDatabase

class MonoAlarmApp : Application() {

    lateinit var db: AlarmDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        db = AlarmDatabase.get(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val activeChannel = NotificationChannel(
            CHANNEL_ALARM_ACTIVE,
            "Active Alarms",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Full-screen alert notifications for ringing alarms"
            setSound(null, null)
            enableVibration(false)
            setBypassDnd(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val statusChannel = NotificationChannel(
            CHANNEL_ALARM_STATUS,
            "Alarm Status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Snooze and missed-alarm status alerts"
        }

        nm.createNotificationChannel(activeChannel)
        nm.createNotificationChannel(statusChannel)
    }

    companion object {
        const val CHANNEL_ALARM_ACTIVE = "monoalarm_active"
        const val CHANNEL_ALARM_STATUS = "monoalarm_status"
    }
}
