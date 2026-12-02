package com.aarush.monoalarm

import com.aarush.monoalarm.data.AlarmEntity
import com.aarush.monoalarm.engine.AlarmMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmMathTest {

    @Test
    fun shrinkingSnoozeRespectsMinimumFloor() {
        assertEquals(10, AlarmMath.nextSnoozeMinutes(10, 3, 2, 0))
        assertEquals(7, AlarmMath.nextSnoozeMinutes(10, 3, 2, 1))
        assertEquals(4, AlarmMath.nextSnoozeMinutes(10, 3, 2, 2))
        assertEquals(2, AlarmMath.nextSnoozeMinutes(10, 3, 2, 3))
        assertEquals(2, AlarmMath.nextSnoozeMinutes(10, 3, 2, 6))
    }

    @Test
    fun snoozeLimitAllowsUnlimitedWhenZero() {
        assertTrue(AlarmMath.canSnoozeAgain(0, 99))
        assertTrue(AlarmMath.canSnoozeAgain(3, 2))
        assertFalse(AlarmMath.canSnoozeAgain(3, 3))
    }

    @Test
    fun crescendoStartsQuietAndHandlesZeroDuration() {
        val start = AlarmMath.crescendoVolume(0L, 30, 80)
        val mid = AlarmMath.crescendoVolume(15_000L, 30, 80)
        val end = AlarmMath.crescendoVolume(30_000L, 30, 80)
        assertTrue(start < mid)
        assertTrue(mid < end)
        assertEquals(0.80f, end, 0.01f)
        assertEquals(0.75f, AlarmMath.crescendoVolume(0L, 0, 75), 0.001f)
    }

    @Test
    fun zeroCodeTtsAssemblesNaturalPlainEnglishSentence() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 11, 28, 6, 30, 0, 0, zone).toInstant().toEpochMilli()
        val alarm = AlarmEntity(
            label = "Morning Study",
            maxSnoozeCount = 3,
            activeSnoozeCount = 1,
            ttsAnnounceTime = true,
            ttsReadLabel = true,
            ttsMentionSnoozesLeft = true,
            ttsCustomNote = "Drink water"
        )
        val spoken = AlarmMath.formatTtsMessage(alarm, now, zone)
        assertTrue(spoken.contains("6:30"))
        assertTrue(spoken.contains("Morning Study."))
        assertTrue(spoken.contains("Drink water."))
        assertTrue(spoken.contains("2 snoozes remaining."))

        val allOff = alarm.copy(ttsAnnounceTime = false, ttsReadLabel = false, ttsMentionSnoozesLeft = false, ttsCustomNote = "")
        val fallback = AlarmMath.formatTtsMessage(allOff, now, zone)
        assertTrue(fallback.contains("Morning Study."))
    }

    @Test
    fun nextTriggerMillisHandlesOnceAndSingleDayRepeat() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 11, 28, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val nextOnce = AlarmMath.nextTriggerMillis(6, 30, 0, now, zone)
        val expectedOnce = ZonedDateTime.of(2026, 11, 29, 6, 30, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expectedOnce, nextOnce)

        val satMask = 1 shl 5
        val nextSat = AlarmMath.nextTriggerMillis(6, 30, satMask, now, zone)
        val expectedSat = ZonedDateTime.of(2026, 12, 5, 6, 30, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expectedSat, nextSat)
    }

    @Test
    fun dstFallBackDoesNotScheduleInThePast() {
        val zone = ZoneId.of("America/New_York")
        val now = ZonedDateTime.of(2026, 11, 1, 1, 15, 0, 0, zone).withLaterOffsetAtOverlap().toInstant().toEpochMilli()
        val trigger = AlarmMath.nextTriggerMillis(1, 30, 0, now, zone)
        assertTrue(trigger > now)
    }
}
