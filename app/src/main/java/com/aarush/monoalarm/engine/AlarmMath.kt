package com.aarush.monoalarm.engine

import com.aarush.monoalarm.data.AlarmEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.pow

object AlarmMath {

    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")

    fun nextTriggerMillis(
        hour: Int,
        minute: Int,
        repeatDaysBitmask: Int,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val nowZdt = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val targetTime = LocalTime.of(hour, minute)

        fun resolveFutureEpoch(date: LocalDate): Long? {
            val base = ZonedDateTime.of(date, targetTime, zone)
            val earlyEpoch = base.toInstant().toEpochMilli()
            if (earlyEpoch > nowMillis) return earlyEpoch
            val laterEpoch = base.withLaterOffsetAtOverlap().toInstant().toEpochMilli()
            return if (laterEpoch > nowMillis) laterEpoch else null
        }

        if (repeatDaysBitmask == 0) {
            return resolveFutureEpoch(nowZdt.toLocalDate())
                ?: ZonedDateTime.of(nowZdt.toLocalDate().plusDays(1), targetTime, zone).toInstant().toEpochMilli()
        }

        for (offset in 0..7) {
            val date = nowZdt.toLocalDate().plusDays(offset.toLong())
            val bit = dayBit(date.dayOfWeek)
            if ((repeatDaysBitmask and (1 shl bit)) == 0) continue
            val epoch = resolveFutureEpoch(date)
            if (epoch != null) return epoch
        }
        return ZonedDateTime.of(nowZdt.toLocalDate().plusDays(1), targetTime, zone).toInstant().toEpochMilli()
    }

    fun dayBit(day: DayOfWeek): Int = when (day) {
        DayOfWeek.MONDAY -> 0
        DayOfWeek.TUESDAY -> 1
        DayOfWeek.WEDNESDAY -> 2
        DayOfWeek.THURSDAY -> 3
        DayOfWeek.FRIDAY -> 4
        DayOfWeek.SATURDAY -> 5
        DayOfWeek.SUNDAY -> 6
    }

    fun nextSnoozeMinutes(
        baseMin: Int,
        shrinkStepMin: Int,
        minSnoozeMin: Int,
        currentSnoozeCount: Int
    ): Int {
        val floor = minSnoozeMin.coerceIn(1, baseMin.coerceAtLeast(1))
        val raw = baseMin - (currentSnoozeCount * shrinkStepMin)
        return raw.coerceAtLeast(floor)
    }

    fun canSnoozeAgain(maxSnoozeCount: Int, currentSnoozeCount: Int): Boolean {
        return maxSnoozeCount == 0 || currentSnoozeCount < maxSnoozeCount
    }

    fun crescendoVolume(elapsedMs: Long, crescendoSec: Int, maxVolumePercent: Int): Float {
        val ceiling = (maxVolumePercent.coerceIn(5, 100)) / 100f
        if (crescendoSec <= 0) return ceiling
        val fraction = (elapsedMs.toFloat() / (crescendoSec * 1000f)).coerceIn(0f, 1f)
        val db = -40f + (40f * fraction)
        val gain = 10.0.pow((db / 20.0)).toFloat().coerceIn(0.01f, 1f)
        return (gain * ceiling).coerceIn(0.01f, ceiling)
    }

    fun formatTtsMessage(
        alarm: AlarmEntity,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val parts = mutableListOf<String>()
        if (alarm.ttsAnnounceTime) {
            val nowStr = Instant.ofEpochMilli(nowMillis).atZone(zone).format(timeFmt)
            parts.add("It is $nowStr.")
        }
        if (alarm.ttsReadLabel) {
            parts.add("${alarm.label.ifBlank { "Alarm" }}.")
        }
        val customNote = alarm.ttsCustomNote.trim()
        if (customNote.isNotEmpty()) {
            parts.add(if (customNote.endsWith(".") || customNote.endsWith("!")) customNote else "$customNote.")
        }
        if (alarm.ttsMentionSnoozesLeft) {
            val snoozePhrase = when {
                alarm.maxSnoozeCount == 0 -> "Snooze is available."
                else -> {
                    val left = (alarm.maxSnoozeCount - alarm.activeSnoozeCount).coerceAtLeast(0)
                    when (left) {
                        0 -> "Final ring, no snoozes left."
                        1 -> "One snooze remaining."
                        else -> "$left snoozes remaining."
                    }
                }
            }
            parts.add(snoozePhrase)
        }
        if (parts.isEmpty()) {
            val nowStr = Instant.ofEpochMilli(nowMillis).atZone(zone).format(timeFmt)
            return "It is $nowStr. ${alarm.label.ifBlank { "Alarm" }}."
        }
        return parts.joinToString(" ")
    }

    fun formatCountdown(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diffMin = ((targetMillis - nowMillis) / 60_000L).coerceAtLeast(0)
        val days = diffMin / (60 * 24)
        val hours = (diffMin % (60 * 24)) / 60
        val mins = diffMin % 60
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${mins}m"
            else -> "${mins.coerceAtLeast(1)}m"
        }
    }

    fun formatDaysSummary(bitmask: Int): String = when (bitmask) {
        0 -> "Once"
        0b1111111 -> "Daily"
        0b0011111 -> "Weekdays"
        0b1100000 -> "Weekends"
        else -> {
            val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            names.filterIndexed { idx, _ -> (bitmask and (1 shl idx)) != 0 }.joinToString(", ")
        }
    }
}
