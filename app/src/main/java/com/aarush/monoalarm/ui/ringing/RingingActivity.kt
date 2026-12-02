package com.aarush.monoalarm.ui.ringing

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.aarush.monoalarm.engine.AlarmForegroundService
import com.aarush.monoalarm.engine.AlarmMath
import com.aarush.monoalarm.engine.AlarmScheduler
import com.aarush.monoalarm.ui.theme.MonoAlarmTheme
import com.aarush.monoalarm.ui.theme.MonoDimens
import java.util.Locale

class RingingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        enableLockscreenWake()
        val intentAlarmId = intent?.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L) ?: -1L

        setContent {
            BackHandler(enabled = true) {}
            MonoAlarmTheme(darkTheme = true) {
                val state by AlarmForegroundService.state.collectAsState()
                var hadActiveAlarm by remember { mutableStateOf(false) }

                LaunchedEffect(state.alarm) {
                    if (state.alarm != null) {
                        hadActiveAlarm = true
                    } else if (hadActiveAlarm) {
                        finishAndRemoveTask()
                    }
                }

                val currentId = state.alarm?.id ?: intentAlarmId
                RingingScreen(
                    label = state.alarm?.label ?: "Alarm",
                    timeText = state.alarm?.let { String.format(Locale.US, "%02d:%02d", it.hour, it.minute) } ?: "--:--",
                    soundTitle = state.alarm?.soundTitle ?: "",
                    phase = state.phase,
                    currentLoop = state.currentLoop,
                    loopCount = state.alarm?.loopCount ?: 1,
                    gapSecondsRemaining = state.gapSecondsRemaining,
                    spokenText = state.spokenPreview,
                    snoozeMinutes = state.alarm?.let {
                        AlarmMath.nextSnoozeMinutes(it.snoozeDurationMin, it.snoozeShrinkStepMin, it.minSnoozeDurationMin, it.activeSnoozeCount)
                    } ?: 10,
                    canSnooze = state.alarm?.let { AlarmMath.canSnoozeAgain(it.maxSnoozeCount, it.activeSnoozeCount) } ?: true,
                    holdToDismiss = state.alarm?.holdToDismiss ?: true,
                    onSnooze = {
                        val i = Intent(this, AlarmForegroundService::class.java)
                            .setAction(AlarmForegroundService.ACTION_SNOOZE)
                            .putExtra(AlarmScheduler.EXTRA_ALARM_ID, currentId)
                        ContextCompat.startForegroundService(this, i)
                        finishAndRemoveTask()
                    },
                    onDismiss = {
                        val i = Intent(this, AlarmForegroundService::class.java)
                            .setAction(AlarmForegroundService.ACTION_DISMISS)
                            .putExtra(AlarmScheduler.EXTRA_ALARM_ID, currentId)
                        ContextCompat.startForegroundService(this, i)
                        finishAndRemoveTask()
                    }
                )
            }
        }
    }

    private fun enableLockscreenWake() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun RingingScreen(
    label: String,
    timeText: String,
    soundTitle: String,
    phase: String,
    currentLoop: Int,
    loopCount: Int,
    gapSecondsRemaining: Int,
    spokenText: String,
    snoozeMinutes: Int,
    canSnooze: Boolean,
    holdToDismiss: Boolean,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val latestDismiss by rememberUpdatedState(onDismiss)
    var holding by remember { mutableStateOf(false) }
    val fillAnim = remember { Animatable(0f) }
    val pressScale by animateFloatAsState(if (holding) 0.97f else 1f, label = "pressScale")

    val inf = rememberInfiniteTransition(label = "ringPulse")
    val ringScale by inf.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
        label = "ringScale"
    )

    LaunchedEffect(holding, holdToDismiss) {
        if (holding && holdToDismiss) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            fillAnim.animateTo(1f, animationSpec = tween(1100, easing = LinearEasing))
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            latestDismiss()
        } else {
            fillAnim.snapTo(0f)
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                contentAlignment = Alignment.Center
            ) {
                val ringColor = MaterialTheme.colorScheme.onBackground
                Canvas(modifier = Modifier.size(250.dp)) {
                    val baseR = size.minDimension / 2f
                    listOf(0.68f to 0.14f, 0.84f to 0.09f, 1.0f to 0.05f).forEach { (mult, a) ->
                        drawCircle(
                            color = ringColor.copy(alpha = a),
                            radius = baseR * mult * ringScale,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        timeText,
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 92.sp, lineHeight = 96.sp, letterSpacing = (-3).sp)
                    )
                    Spacer(Modifier.height(14.dp))
                    if (loopCount in 2..8) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            for (i in 1..loopCount) {
                                val w by animateDpAsState(if (i == currentLoop) 20.dp else 6.dp, label = "dotW")
                                Box(
                                    modifier = Modifier
                                        .width(w)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (i <= currentLoop) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    val sub = if (phase == "LOOP_GAP") "Next loop in ${gapSecondsRemaining}s" else soundTitle
                    if (sub.isNotBlank()) {
                        Text(sub, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            AnimatedVisibility(visible = spokenText.isNotBlank(), enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    shape = RoundedCornerShape(MonoDimens.HeroRadius),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(MonoDimens.Hairline, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "SPEAKING ON ALARM STREAM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "\u201C$spokenText\u201D",
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (canSnooze) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSnooze()
                        },
                        modifier = Modifier.fillMaxWidth().height(60.dp),
                        shape = CircleShape
                    ) {
                        Text("Snooze  ·  $snoozeMinutes min", style = MaterialTheme.typography.titleMedium)
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clip(CircleShape)
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            onClick(label = "Dismiss alarm") {
                                latestDismiss()
                                true
                            }
                        }
                        .pointerInput(holdToDismiss) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (holdToDismiss) {
                                    holding = true
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val ch = ev.changes.firstOrNull { it.id == down.id }
                                        val inside = ch != null &&
                                            ch.position.x in 0f..size.width.toFloat() &&
                                            ch.position.y in 0f..size.height.toFloat()
                                        if (ch == null || !ch.pressed || !inside) {
                                            holding = false
                                            break
                                        }
                                    }
                                } else {
                                    var inside = true
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val ch = ev.changes.firstOrNull { it.id == down.id }
                                        if (ch == null || !ch.pressed) {
                                            if (inside) latestDismiss()
                                            break
                                        }
                                        inside = ch.position.x in 0f..size.width.toFloat() &&
                                            ch.position.y in 0f..size.height.toFloat()
                                    }
                                }
                            }
                        },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(MonoDimens.Hairline, MaterialTheme.colorScheme.outline)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (fillAnim.value > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fillAnim.value)
                                    .align(Alignment.CenterStart)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                            )
                        }
                        Text(
                            if (holdToDismiss) "Hold to Dismiss" else "Dismiss",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}
