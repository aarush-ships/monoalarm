package com.aarush.monoalarm.ui.editor

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aarush.monoalarm.data.AlarmEntity
import com.aarush.monoalarm.data.SoundSource
import com.aarush.monoalarm.data.StudioCatalog
import com.aarush.monoalarm.data.TtsTriggerMode
import com.aarush.monoalarm.data.VibrationPattern
import com.aarush.monoalarm.engine.AlarmMath
import com.aarush.monoalarm.engine.AudioCache
import com.aarush.monoalarm.engine.SystemToneItem
import com.aarush.monoalarm.engine.TtsAnnouncer
import com.aarush.monoalarm.ui.theme.InsetGroup
import com.aarush.monoalarm.ui.theme.MonoDimens
import com.aarush.monoalarm.ui.theme.MonoSwitch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditorSheet(
    initial: AlarmEntity,
    systemTones: List<SystemToneItem>,
    onPreviewTone: (SoundSource, String) -> Unit,
    onStopPreview: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (AlarmEntity) -> Unit,
    onDelete: ((AlarmEntity) -> Unit)?
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var voicePreviewing by remember { mutableStateOf(false) }
    val ttsPreview = remember { TtsAnnouncer(ctx) { voicePreviewing = it } }

    DisposableEffect(Unit) {
        onDispose {
            onStopPreview()
            ttsPreview.shutdown()
        }
    }

    var hour by rememberSaveable(initial.id) { mutableIntStateOf(initial.hour) }
    var minute by rememberSaveable(initial.id) { mutableIntStateOf(initial.minute) }
    var label by rememberSaveable(initial.id) { mutableStateOf(initial.label) }
    var daysMask by rememberSaveable(initial.id) { mutableIntStateOf(initial.repeatDaysBitmask) }

    var soundSource by rememberSaveable(initial.id) { mutableStateOf(initial.soundSource) }
    var soundUri by rememberSaveable(initial.id) { mutableStateOf(initial.soundUri) }
    var cachedPath by rememberSaveable(initial.id) { mutableStateOf(initial.cachedLocalPath) }
    var soundTitle by rememberSaveable(initial.id) { mutableStateOf(initial.soundTitle) }
    var importStatus by rememberSaveable(initial.id) { mutableStateOf<String?>(null) }

    var loopCount by rememberSaveable(initial.id) { mutableIntStateOf(initial.loopCount) }
    var ringDur by rememberSaveable(initial.id) { mutableIntStateOf(initial.ringDurationSec) }
    var loopGap by rememberSaveable(initial.id) { mutableIntStateOf(initial.loopGapSec) }
    var crescendo by rememberSaveable(initial.id) { mutableIntStateOf(initial.crescendoSec) }
    var maxVol by rememberSaveable(initial.id) { mutableIntStateOf(initial.maxVolumePercent) }
    var autoSilence by rememberSaveable(initial.id) { mutableIntStateOf(initial.autoSilenceMin) }
    var vibrate by rememberSaveable(initial.id) { mutableStateOf(initial.vibrateEnabled) }
    var vibPattern by rememberSaveable(initial.id) { mutableStateOf(initial.vibrationPattern) }
    var holdDismiss by rememberSaveable(initial.id) { mutableStateOf(initial.holdToDismiss) }

    var snoozeMin by rememberSaveable(initial.id) { mutableIntStateOf(initial.snoozeDurationMin) }
    var maxSnooze by rememberSaveable(initial.id) { mutableIntStateOf(initial.maxSnoozeCount) }
    var shrinkStep by rememberSaveable(initial.id) { mutableIntStateOf(initial.snoozeShrinkStepMin) }
    var minSnooze by rememberSaveable(initial.id) { mutableIntStateOf(initial.minSnoozeDurationMin.coerceAtMost(initial.snoozeDurationMin)) }
    var ttsMode by rememberSaveable(initial.id) { mutableStateOf(initial.ttsTriggerMode) }
    var ttsAnnounceTime by rememberSaveable(initial.id) { mutableStateOf(initial.ttsAnnounceTime) }
    var ttsReadLabel by rememberSaveable(initial.id) { mutableStateOf(initial.ttsReadLabel) }
    var ttsMentionSnoozes by rememberSaveable(initial.id) { mutableStateOf(initial.ttsMentionSnoozesLeft) }
    var ttsCustomNote by rememberSaveable(initial.id) { mutableStateOf(initial.ttsCustomNote) }
    var ttsPitch by rememberSaveable(initial.id) { mutableFloatStateOf(initial.ttsPitch) }
    var ttsRate by rememberSaveable(initial.id) { mutableFloatStateOf(initial.ttsSpeechRate) }
    var ttsDuck by rememberSaveable(initial.id) { mutableIntStateOf(initial.ttsDuckVolumePercent) }

    var showAdvancedAudio by rememberSaveable(initial.id) { mutableStateOf(false) }

    val draftPreviewAlarm = AlarmEntity(
        label = label.trim().ifBlank { "Alarm" },
        maxSnoozeCount = maxSnooze,
        activeSnoozeCount = 0,
        ttsAnnounceTime = ttsAnnounceTime,
        ttsReadLabel = ttsReadLabel,
        ttsMentionSnoozesLeft = ttsMentionSnoozes,
        ttsCustomNote = ttsCustomNote
    )
    val liveSpokenPreview = AlarmMath.formatTtsMessage(draftPreviewAlarm)

    val mp3Picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            importStatus = "Importing audio..."
            scope.launch {
                val imported = withContext(Dispatchers.IO) { AudioCache.importLocalAudio(ctx, uri) }
                if (imported != null) {
                    soundSource = SoundSource.LOCAL_FILE.name
                    soundUri = uri.toString()
                    soundTitle = imported.first
                    cachedPath = imported.second
                    importStatus = "Ready for offline & Direct Boot playback"
                } else {
                    importStatus = "Could not read selected file"
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (initial.id == 0L) "New Alarm" else "Edit Alarm", style = MaterialTheme.typography.headlineMedium)
                    Button(
                        onClick = {
                            onSave(
                                initial.copy(
                                    hour = hour,
                                    minute = minute,
                                    label = label.trim().ifBlank { "Alarm" },
                                    repeatDaysBitmask = daysMask,
                                    enabled = true,
                                    soundSource = soundSource,
                                    soundUri = soundUri,
                                    cachedLocalPath = if (soundSource == SoundSource.LOCAL_FILE.name) cachedPath else null,
                                    soundTitle = soundTitle,
                                    loopCount = loopCount,
                                    ringDurationSec = ringDur,
                                    loopGapSec = loopGap,
                                    crescendoSec = crescendo,
                                    maxVolumePercent = maxVol,
                                    autoSilenceMin = autoSilence,
                                    vibrateEnabled = vibrate,
                                    vibrationPattern = vibPattern,
                                    holdToDismiss = holdDismiss,
                                    snoozeDurationMin = snoozeMin,
                                    maxSnoozeCount = maxSnooze,
                                    snoozeShrinkStepMin = shrinkStep,
                                    minSnoozeDurationMin = minSnooze.coerceAtMost(snoozeMin),
                                    ttsTriggerMode = ttsMode,
                                    ttsAnnounceTime = ttsAnnounceTime,
                                    ttsReadLabel = ttsReadLabel,
                                    ttsMentionSnoozesLeft = ttsMentionSnoozes,
                                    ttsCustomNote = ttsCustomNote.trim(),
                                    ttsPitch = ttsPitch,
                                    ttsSpeechRate = ttsRate,
                                    ttsDuckVolumePercent = ttsDuck
                                )
                            )
                        },
                        shape = CircleShape
                    ) { Text("Save") }
                }
            }

            // One-tap Quick Presets for effortless setup
            item {
                InsetGroup(header = "Quick Presets") {
                    FlowRow(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectChip("Gentle Wake", loopCount == 2 && crescendo >= 30) {
                            soundSource = SoundSource.BUNDLED.name
                            soundUri = "stillness"
                            soundTitle = "Stillness"
                            loopCount = 2; ringDur = 40; loopGap = 45; crescendo = 40; maxVol = 75
                            snoozeMin = 10; shrinkStep = 0; ttsMode = TtsTriggerMode.ON_SNOOZE.name
                        }
                        SelectChip("Balanced", loopCount == 3 && shrinkStep == 2) {
                            soundSource = SoundSource.BUNDLED.name
                            soundUri = "monolith"
                            soundTitle = "Monolith"
                            loopCount = 3; ringDur = 45; loopGap = 30; crescendo = 25; maxVol = 85
                            snoozeMin = 10; shrinkStep = 2; minSnooze = 2; ttsMode = TtsTriggerMode.BOTH.name
                        }
                        SelectChip("Heavy Sleeper", loopCount == 0 && maxVol == 100) {
                            soundSource = SoundSource.BUNDLED.name
                            soundUri = "klaxon_surge"
                            soundTitle = "Klaxon Surge"
                            loopCount = 0; ringDur = 60; loopGap = 15; crescendo = 5; maxVol = 100
                            vibPattern = VibrationPattern.ESCALATING.name
                            snoozeMin = 5; shrinkStep = 1; minSnooze = 2; maxSnooze = 2; ttsMode = TtsTriggerMode.BOTH.name
                        }
                    }
                }
            }

            // Apple HIG Snap-Scrolling Rotary Time Wheel
            item {
                InsetGroup(header = "Time & Repeat") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(44.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    RoundedCornerShape(12.dp)
                                )
                        )
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RotaryNumberWheel(24, hour, "Hour") { hour = it }
                            Text(":", style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(horizontal = 8.dp))
                            RotaryNumberWheel(60, minute, "Minute") { minute = it }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = MonoDimens.Hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    val fullDayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { idx, d ->
                            val active = (daysMask and (1 shl idx)) != 0
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .semantics {
                                        role = Role.Checkbox
                                        selected = active
                                        contentDescription = fullDayNames[idx]
                                    }
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        daysMask = daysMask xor (1 shl idx)
                                    },
                                shape = CircleShape,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        d,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Alarm name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                InsetGroup(header = "Sound · $soundTitle") {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        importStatus?.let {
                            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val aggressiveTones = StudioCatalog.tones.filter { it.mood == "Aggressive Wake" }
                        val classicTones = StudioCatalog.tones.filter { it.mood != "Aggressive Wake" }
                        Text("AGGRESSIVE WAKE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            aggressiveTones.forEach { t ->
                                val sel = soundSource == SoundSource.BUNDLED.name && soundUri == t.id
                                SelectChip(t.title, sel) {
                                    soundSource = SoundSource.BUNDLED.name
                                    soundUri = t.id
                                    soundTitle = t.title
                                    cachedPath = null
                                    onPreviewTone(SoundSource.BUNDLED, t.id)
                                }
                            }
                        }
                        Text("CLASSIC STUDIO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            classicTones.forEach { t ->
                                val sel = soundSource == SoundSource.BUNDLED.name && soundUri == t.id
                                SelectChip(t.title, sel) {
                                    soundSource = SoundSource.BUNDLED.name
                                    soundUri = t.id
                                    soundTitle = t.title
                                    cachedPath = null
                                    onPreviewTone(SoundSource.BUNDLED, t.id)
                                }
                            }
                            SelectChip("Silent", soundSource == SoundSource.SILENT.name) {
                                onStopPreview()
                                soundSource = SoundSource.SILENT.name
                                soundUri = ""
                                soundTitle = "Silent"
                                cachedPath = null
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { mp3Picker.launch(arrayOf("audio/*")) }, shape = CircleShape) {
                                Text("Pick Local MP3")
                            }
                            if (systemTones.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        val currentIdx = systemTones.indexOfFirst { it.uri == soundUri }
                                        val next = systemTones[(currentIdx + 1) % systemTones.size]
                                        soundSource = SoundSource.SYSTEM.name
                                        soundUri = next.uri
                                        soundTitle = next.title
                                        cachedPath = null
                                        onPreviewTone(SoundSource.SYSTEM, next.uri)
                                    },
                                    shape = CircleShape
                                ) { Text("System Tone (${systemTones.size})") }
                            }
                        }
                    }
                }
            }

            // Loop-Back & Volume (Plain English labels)
            item {
                InsetGroup(header = "Loop-Back & Sound") {
                    Column(Modifier.padding(16.dp)) {
                        SliderRow("Repeat loops", if (loopCount == 0) "Until dismissed" else "${loopCount} times", loopCount.toFloat(), 0f..10f, steps = 9) {
                            loopCount = it.roundToInt()
                        }
                        SliderRow("Ring length", "${ringDur} sec", ringDur.toFloat(), 10f..180f) { ringDur = it.roundToInt() }
                        SliderRow("Wait between loops", "${loopGap} sec", loopGap.toFloat(), 0f..300f) { loopGap = it.roundToInt() }
                        SliderRow("Gradual volume fade-in", "${crescendo} sec", crescendo.toFloat(), 0f..90f) { crescendo = it.roundToInt() }
                        SliderRow("Maximum volume", "$maxVol%", maxVol.toFloat(), 15f..100f) { maxVol = it.roundToInt() }
                        SliderRow("Stop ringing after", "${autoSilence} min", autoSilence.toFloat(), 1f..60f) { autoSilence = it.roundToInt() }
                        HorizontalDivider(Modifier.padding(vertical = 8.dp), thickness = MonoDimens.Hairline, color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Vibrate", style = MaterialTheme.typography.bodyLarge)
                            MonoSwitch(checked = vibrate, onCheckedChange = { vibrate = it }, description = "Toggle alarm vibration")
                        }
                        AnimatedVisibility(visible = vibrate, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                            FlowRow(
                                modifier = Modifier.padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VibrationPattern.entries.forEach { p ->
                                    SelectChip(p.label, vibPattern == p.name) { vibPattern = p.name }
                                }
                            }
                        }
                    }
                }
            }

            // Zero-Code Talking Snooze (Plain English Toggles + Live Preview + Voice Test)
            item {
                InsetGroup(header = "Talking Snooze") {
                    Column(Modifier.padding(16.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TtsTriggerMode.entries.forEach { mode ->
                                SelectChip(mode.label, ttsMode == mode.name) {
                                    ttsMode = mode.name
                                }
                            }
                        }
                        SliderRow("Snooze length", "${snoozeMin} min", snoozeMin.toFloat(), 1f..30f) {
                            snoozeMin = it.roundToInt()
                            if (minSnooze > snoozeMin) minSnooze = snoozeMin
                        }
                        SliderRow("Snooze limit", if (maxSnooze == 0) "Unlimited" else "${maxSnooze} times", maxSnooze.toFloat(), 0f..10f, steps = 9) {
                            maxSnooze = it.roundToInt()
                        }
                        SliderRow("Shorten each snooze by", if (shrinkStep == 0) "Off" else "${shrinkStep} min", shrinkStep.toFloat(), 0f..10f, steps = 9) {
                            shrinkStep = it.roundToInt()
                        }
                        val floorCap = minOf(15, snoozeMin).coerceAtLeast(1)
                        AnimatedVisibility(visible = shrinkStep > 0 && floorCap > 1) {
                            SliderRow("Shortest snooze allowed", "${minSnooze} min", minSnooze.coerceAtMost(floorCap).toFloat(), 1f..floorCap.toFloat()) {
                                minSnooze = it.roundToInt().coerceAtMost(snoozeMin)
                            }
                        }

                        AnimatedVisibility(visible = ttsMode != TtsTriggerMode.OFF.name) {
                            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HorizontalDivider(thickness = MonoDimens.Hairline, color = MaterialTheme.colorScheme.outlineVariant)
                                Text("What it says", style = MaterialTheme.typography.titleMedium)
                                ToggleLine("Speak current time", ttsAnnounceTime) { ttsAnnounceTime = it }
                                ToggleLine("Read alarm name", ttsReadLabel) { ttsReadLabel = it }
                                ToggleLine("Mention snoozes left", ttsMentionSnoozes) { ttsMentionSnoozes = it }

                                OutlinedTextField(
                                    value = ttsCustomNote,
                                    onValueChange = { ttsCustomNote = it },
                                    label = { Text("Optional spoken reminder") },
                                    placeholder = { Text("e.g. Drink water and start studying") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                // Live plain-English preview card + 1-tap voice test
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(MonoDimens.Hairline, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("VOICE PREVIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary,
                                                onClick = {
                                                    if (!voicePreviewing) {
                                                        ttsPreview.speak(liveSpokenPreview, ttsPitch, ttsRate)
                                                    }
                                                }
                                            ) {
                                                Text(
                                                    if (voicePreviewing) "Speaking..." else "Listen",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "\u201C$liveSpokenPreview\u201D",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }

                                TextButton(onClick = { showAdvancedAudio = !showAdvancedAudio }) {
                                    Text(if (showAdvancedAudio) "Hide voice tuning" else "Tune voice speed, pitch & ducking")
                                }
                                AnimatedVisibility(visible = showAdvancedAudio) {
                                    Column {
                                        SliderRow("Ringtone volume while speaking", "$ttsDuck%", ttsDuck.toFloat(), 0f..60f) { ttsDuck = it.roundToInt() }
                                        SliderRow("Voice pitch", String.format(Locale.US, "%.1fx", ttsPitch), ttsPitch, 0.6f..1.6f, steps = 9) {
                                            ttsPitch = (it * 10f).roundToInt() / 10f
                                        }
                                        SliderRow("Voice speed", String.format(Locale.US, "%.1fx", ttsRate), ttsRate, 0.6f..1.6f, steps = 9) {
                                            ttsRate = (it * 10f).roundToInt() / 10f
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(Modifier.padding(vertical = 10.dp), thickness = MonoDimens.Hairline, color = MaterialTheme.colorScheme.outlineVariant)
                        ToggleLine("Hold to dismiss", holdDismiss) { holdDismiss = it }
                    }
                }
            }

            if (onDelete != null && initial.id != 0L) {
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { onDelete(initial) }) {
                            Text("Delete Alarm", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

@Composable
private fun ToggleLine(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        MonoSwitch(checked = checked, onCheckedChange = onCheckedChange, description = label)
    }
}

@Composable
private fun RotaryNumberWheel(
    count: Int,
    initialValue: Int,
    label: String,
    onValueChanged: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val totalItems = count * 200
    val startIndex = (count * 100) + initialValue.coerceIn(0, count - 1)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val fling = rememberSnapFlingBehavior(lazyListState = state)

    val centerIndex by remember { derivedStateOf { state.firstVisibleItemIndex } }

    LaunchedEffect(centerIndex) {
        val v = ((centerIndex % count) + count) % count
        onValueChanged(v)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    LazyColumn(
        state = state,
        flingBehavior = fling,
        contentPadding = PaddingValues(vertical = 66.dp),
        modifier = Modifier
            .width(96.dp)
            .height(176.dp)
            .semantics { contentDescription = "$label wheel" }
    ) {
        items(totalItems) { index ->
            val value = index % count
            val dist = abs(index - centerIndex)
            val alphaVal = when (dist) {
                0 -> 1f
                1 -> 0.42f
                else -> 0.18f
            }
            val scaleVal = if (dist == 0) 1.0f else 0.84f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .graphicsLayer {
                        alpha = alphaVal
                        scaleX = scaleVal
                        scaleY = scaleVal
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = String.format(Locale.US, "%02d", value),
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp)
                )
            }
        }
    }
}

@Composable
private fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            }
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(MonoDimens.Hairline, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onChange: (Float) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = valueLabel
            }
        )
    }
}
