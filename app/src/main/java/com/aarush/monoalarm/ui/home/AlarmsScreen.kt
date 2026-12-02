package com.aarush.monoalarm.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aarush.monoalarm.data.AlarmEntity
import com.aarush.monoalarm.data.TtsTriggerMode
import com.aarush.monoalarm.engine.AlarmMath
import com.aarush.monoalarm.ui.theme.MonoDimens
import com.aarush.monoalarm.ui.theme.MonoSwitch
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun AlarmsScreen(
    alarms: List<AlarmEntity>,
    onAddClick: () -> Unit,
    onEditClick: (AlarmEntity) -> Unit,
    onToggle: (AlarmEntity, Boolean) -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val nextEnabled = alarms.filter { it.enabled && it.nextTriggerEpochMs > nowMs }
        .minByOrNull { it.nextTriggerEpochMs }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 112.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Alarms", style = MaterialTheme.typography.headlineMedium)
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    onClick = onAddClick
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Add alarm",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        if (nextEnabled != null) {
            item(key = "next_hero") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(MonoDimens.HeroRadius),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(MonoDimens.Hairline, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "NEXT ALARM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "In ${AlarmMath.formatCountdown(nextEnabled.nextTriggerEpochMs, nowMs)}",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                nextEnabled.label.ifBlank { "Alarm" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            String.format(Locale.US, "%02d:%02d", nextEnabled.hour, nextEnabled.minute),
                            style = MaterialTheme.typography.displayMedium
                        )
                    }
                }
            }
        }

        if (alarms.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 84.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("No Alarms", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Create an alarm with loop-back intervals and Talking Snooze.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = onAddClick, shape = CircleShape) {
                        Text("Add Alarm")
                    }
                }
            }
        } else {
            items(alarms, key = { it.id }) { alarm ->
                AlarmCard(
                    alarm = alarm,
                    onClick = { onEditClick(alarm) },
                    onToggle = { onToggle(alarm, it) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: AlarmEntity,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val timeText = String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute)
    val inkColor by animateColorAsState(
        targetValue = if (alarm.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "alarmInk"
    )
    val summary = buildList {
        add(alarm.soundTitle)
        add(if (alarm.loopCount == 0) "Loop ∞" else "Loop ${alarm.loopCount}x · ${alarm.loopGapSec}s")
        if (alarm.ttsTriggerMode != TtsTriggerMode.OFF.name) add("TTS")
        if (alarm.snoozeShrinkStepMin > 0) add("-${alarm.snoozeShrinkStepMin}m shrink")
    }.joinToString("  ·  ")

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(MonoDimens.GroupRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(MonoDimens.Hairline, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displayMedium,
                        color = inkColor
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${alarm.label.ifBlank { "Alarm" }}  ·  ${AlarmMath.formatDaysSummary(alarm.repeatDaysBitmask)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                MonoSwitch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggle,
                    description = "Toggle alarm ${alarm.label.ifBlank { "Alarm" }} at $timeText"
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
