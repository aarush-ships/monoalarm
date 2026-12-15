package com.aarush.monoalarm.engine

import android.app.AlarmManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aarush.monoalarm.data.AlarmDatabase
import com.aarush.monoalarm.data.AlarmEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** What happens to saved alarms when the phone reboots (or the clock or app changes). */
@RunWith(AndroidJUnit4::class)
class BootReschedulerTest {

    private lateinit var context: Context
    private lateinit var db: AlarmDatabase
    private val alarmManager get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AlarmDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun repeatingAlarmIsRegisteredAgainAfterReboot() = runTest {
        val id = db.alarmDao().upsert(AlarmEntity(hour = 7, minute = 0, repeatDaysBitmask = 0b1111111))
        val now = System.currentTimeMillis()

        BootRescheduler.rescheduleAll(context, db.alarmDao(), now, currentlyRingingId = null)

        val next = shadowOf(alarmManager).nextScheduledAlarm
        assertTrue("an alarm clock should be registered with the system", next != null)
        val saved = db.alarmDao().getById(id)!!
        assertTrue(saved.enabled)
        assertTrue("next trigger should be in the future", saved.nextTriggerEpochMs > now)
        assertEquals(saved.nextTriggerEpochMs, next!!.triggerAtTime)
    }

    @Test
    fun oneShotAlarmThatAlreadyPassedIsTurnedOffNotRung() = runTest {
        val now = System.currentTimeMillis()
        val id = db.alarmDao().upsert(
            AlarmEntity(repeatDaysBitmask = 0, nextTriggerEpochMs = now - 60_000L)
        )

        BootRescheduler.rescheduleAll(context, db.alarmDao(), now, currentlyRingingId = null)

        assertFalse(db.alarmDao().getById(id)!!.enabled)
        assertEquals(0, shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun pendingSnoozeKeepsItsOriginalTime() = runTest {
        val now = System.currentTimeMillis()
        val snoozeAt = now + 5 * 60_000L
        val id = db.alarmDao().upsert(
            AlarmEntity(activeSnoozeCount = 1, nextTriggerEpochMs = snoozeAt)
        )

        BootRescheduler.rescheduleAll(context, db.alarmDao(), now, currentlyRingingId = null)

        assertEquals(snoozeAt, shadowOf(alarmManager).nextScheduledAlarm!!.triggerAtTime)
        assertEquals(1, db.alarmDao().getById(id)!!.activeSnoozeCount)
    }

    @Test
    fun disabledAlarmsStayUnscheduled() = runTest {
        db.alarmDao().upsert(AlarmEntity(enabled = false))

        BootRescheduler.rescheduleAll(context, db.alarmDao(), System.currentTimeMillis(), currentlyRingingId = null)

        assertEquals(0, shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun alarmThatIsRingingRightNowIsLeftAlone() = runTest {
        val id = db.alarmDao().upsert(AlarmEntity(repeatDaysBitmask = 0b1111111))

        BootRescheduler.rescheduleAll(context, db.alarmDao(), System.currentTimeMillis(), currentlyRingingId = id)

        assertEquals(0, shadowOf(alarmManager).scheduledAlarms.size)
    }
}
