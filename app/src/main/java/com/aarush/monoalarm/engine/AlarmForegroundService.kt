package com.aarush.monoalarm.engine

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.aarush.monoalarm.MonoAlarmApp
import com.aarush.monoalarm.R
import com.aarush.monoalarm.data.AlarmDatabase
import com.aarush.monoalarm.data.AlarmEntity
import com.aarush.monoalarm.data.TtsTriggerMode
import com.aarush.monoalarm.ui.ringing.RingingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ActiveAlarmUiState(
    val alarm: AlarmEntity? = null,
    val phase: String = "RINGING",
    val currentLoop: Int = 1,
    val gapSecondsRemaining: Int = 0,
    val spokenPreview: String = ""
)

class AlarmForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var audio: AudioController
    private lateinit var haptics: HapticController
    private var tts: TtsAnnouncer? = null
    private var startJob: Job? = null
    private var loopJob: Job? = null
    private var actionJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var activeAlarm: AlarmEntity? = null
    private var latestStartId: Int = 0

    override fun onCreate() {
        super.onCreate()
        audio = AudioController(this)
        haptics = HapticController(this)
        tts = TtsAnnouncer(this) { speaking -> audio.setDucked(speaking) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        val actionAlarmId = intent?.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L) ?: -1L
        val isTeardownAction = intent?.action == ACTION_SNOOZE || intent?.action == ACTION_DISMISS

        // Acquire WakeLock immediately before any async DB I/O
        acquireWakeLock(activeAlarm?.autoSilenceMin ?: 15)
        startForegroundCompat(
            buildNotification(activeAlarm, activeAlarm?.label ?: "MonoAlarm", actionAlarmId, includeFullScreen = !isTeardownAction)
        )

        when (intent?.action) {
            ACTION_SNOOZE -> {
                handleSnooze(actionAlarmId)
                return START_NOT_STICKY
            }
            ACTION_DISMISS -> {
                handleDismiss(actionAlarmId, resetSnooze = true)
                return START_NOT_STICKY
            }
        }

        if (actionAlarmId <= 0L) {
            stopSelf(latestStartId)
            return START_NOT_STICKY
        }
        val isSnooze = intent?.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false) ?: false

        startJob?.cancel()
        loopJob?.cancel()
        haptics.stop()
        startJob = scope.launch {
            val dao = AlarmDatabase.get(this@AlarmForegroundService).alarmDao()
            val incoming = withContext(Dispatchers.IO) { dao.getById(actionAlarmId) }
            if (incoming == null) {
                stopSelf(latestStartId)
                return@launch
            }

            activeAlarm?.let { prev ->
                if (prev.id != incoming.id) {
                    finalizeAlarmSchedule(prev)
                }
            }

            activeAlarm = incoming
            acquireWakeLock(incoming.autoSilenceMin)
            startForegroundCompat(buildNotification(incoming, incoming.label, incoming.id, includeFullScreen = true))
            launchLockscreenUi(incoming.id)
            runLoopBackMachine(incoming, isSnooze)
        }
        return START_NOT_STICKY
    }

    private fun runLoopBackMachine(alarm: AlarmEntity, isSnoozeTrigger: Boolean) {
        loopJob?.cancel()
        loopJob = scope.launch {
            val deadlineMs = System.currentTimeMillis() + (alarm.autoSilenceMin.coerceAtLeast(1) * 60_000L)
            val maxLoops = if (alarm.loopCount <= 0) Int.MAX_VALUE else alarm.loopCount
            val ttsMode = runCatching { TtsTriggerMode.valueOf(alarm.ttsTriggerMode) }
                .getOrDefault(TtsTriggerMode.OFF)

            for (cycle in 1..maxLoops) {
                if (!isActive || System.currentTimeMillis() >= deadlineMs) break

                val msg = AlarmMath.formatTtsMessage(alarm)
                _state.value = ActiveAlarmUiState(
                    alarm = alarm,
                    phase = "RINGING",
                    currentLoop = cycle,
                    spokenPreview = if (ttsMode != TtsTriggerMode.OFF) msg else ""
                )

                if (cycle == 1 || !audio.resumeAfterLoopGap(alarm, this)) {
                    audio.start(alarm, this)
                }
                if (alarm.vibrateEnabled) haptics.start(alarm.vibrationPattern)

                val shouldSpeak = when (ttsMode) {
                    TtsTriggerMode.BOTH -> true
                    TtsTriggerMode.ON_RING -> !isSnoozeTrigger
                    TtsTriggerMode.ON_SNOOZE -> isSnoozeTrigger
                    TtsTriggerMode.OFF -> false
                }
                if (shouldSpeak) {
                    delay(450L)
                    tts?.speak(msg, alarm.ttsPitch, alarm.ttsSpeechRate)
                }

                val ringEnd = minOf(deadlineMs, System.currentTimeMillis() + alarm.ringDurationSec.coerceAtLeast(5) * 1000L)
                while (isActive && System.currentTimeMillis() < ringEnd) {
                    delay(250L)
                }

                if (cycle == maxLoops || System.currentTimeMillis() >= deadlineMs) break

                audio.pauseForLoopGap()
                haptics.stop()
                val gapSec = alarm.loopGapSec.coerceAtLeast(0)
                for (rem in gapSec downTo 1) {
                    if (!isActive || System.currentTimeMillis() >= deadlineMs) break
                    _state.value = _state.value.copy(phase = "LOOP_GAP", gapSecondsRemaining = rem)
                    delay(1000L)
                }
            }

            if (actionJob?.isActive != true) {
                handleDismiss(alarm.id, resetSnooze = true)
            }
        }
    }

    private fun handleSnooze(targetId: Long) {
        if (actionJob?.isActive == true) return
        val current = activeAlarm
        if (current != null && targetId > 0L && current.id != targetId) return

        startJob?.cancel()
        loopJob?.cancel()
        audio.stop()
        haptics.stop()
        activeAlarm = null

        actionJob = scope.launch {
            val dao = AlarmDatabase.get(this@AlarmForegroundService).alarmDao()
            val alarm = current ?: withContext(Dispatchers.IO) {
                if (targetId > 0L) dao.getById(targetId) else null
            } ?: run {
                stopSelf(latestStartId)
                return@launch
            }

            if (!AlarmMath.canSnoozeAgain(alarm.maxSnoozeCount, alarm.activeSnoozeCount)) {
                finalizeAlarmSchedule(alarm)
                stopSelf(latestStartId)
                return@launch
            }

            val snoozeMin = AlarmMath.nextSnoozeMinutes(
                alarm.snoozeDurationMin,
                alarm.snoozeShrinkStepMin,
                alarm.minSnoozeDurationMin,
                alarm.activeSnoozeCount
            )
            val nextCount = alarm.activeSnoozeCount + 1
            val triggerMs = System.currentTimeMillis() + snoozeMin * 60_000L
            val updated = alarm.copy(activeSnoozeCount = nextCount, nextTriggerEpochMs = triggerMs)

            withContext(Dispatchers.IO) { dao.update(updated) }
            AlarmScheduler.schedule(this@AlarmForegroundService, updated, triggerMs, isSnooze = true)

            val ttsMode = runCatching { TtsTriggerMode.valueOf(alarm.ttsTriggerMode) }
                .getOrDefault(TtsTriggerMode.OFF)
            if (ttsMode == TtsTriggerMode.ON_SNOOZE || ttsMode == TtsTriggerMode.BOTH) {
                tts?.speakAndAwait(
                    "Snoozed for $snoozeMin minutes",
                    alarm.ttsPitch,
                    alarm.ttsSpeechRate,
                    timeoutMs = 4500L
                )
            }
            stopSelf(latestStartId)
        }
    }

    private fun handleDismiss(targetId: Long, resetSnooze: Boolean) {
        if (actionJob?.isActive == true) return
        val current = activeAlarm
        if (current != null && targetId > 0L && current.id != targetId) return

        startJob?.cancel()
        loopJob?.cancel()
        audio.stop()
        haptics.stop()
        activeAlarm = null

        actionJob = scope.launch {
            val dao = AlarmDatabase.get(this@AlarmForegroundService).alarmDao()
            val alarm = current ?: withContext(Dispatchers.IO) {
                if (targetId > 0L) dao.getById(targetId) else null
            }
            if (alarm != null) {
                finalizeAlarmSchedule(alarm, resetSnooze)
            }
            stopSelf(latestStartId)
        }
    }

    private suspend fun finalizeAlarmSchedule(alarm: AlarmEntity, resetSnooze: Boolean = true) {
        val dao = AlarmDatabase.get(this).alarmDao()
        if (alarm.repeatDaysBitmask == 0) {
            withContext(Dispatchers.IO) {
                dao.update(alarm.copy(enabled = false, activeSnoozeCount = 0))
            }
            AlarmScheduler.cancel(this, alarm.id)
        } else {
            val nextMs = AlarmMath.nextTriggerMillis(alarm.hour, alarm.minute, alarm.repeatDaysBitmask)
            val updated = alarm.copy(
                activeSnoozeCount = if (resetSnooze) 0 else alarm.activeSnoozeCount,
                nextTriggerEpochMs = nextMs
            )
            withContext(Dispatchers.IO) { dao.update(updated) }
            AlarmScheduler.schedule(this, updated, nextMs, isSnooze = false)
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIF_ID, notification, type)
    }

    private fun buildNotification(
        alarm: AlarmEntity?,
        title: String,
        fallbackId: Long,
        includeFullScreen: Boolean
    ): Notification {
        val alarmId = alarm?.id ?: fallbackId
        val builder = NotificationCompat.Builder(this, MonoAlarmApp.CHANNEL_ALARM_ACTIVE)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title.ifBlank { "MonoAlarm" })
            .setContentText(alarm?.soundTitle ?: "Alarm active")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)

        if (includeFullScreen) {
            val fsIntent = Intent(this, RingingActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            }
            val optsBundle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                ActivityOptions.makeBasic().apply {
                    setPendingIntentCreatorBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                }.toBundle()
            } else null

            val fsPending = PendingIntent.getActivity(
                this, 1001, fsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                optsBundle
            )
            val snoozeIntent = Intent(this, AlarmForegroundService::class.java).apply {
                action = ACTION_SNOOZE
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            }
            val dismissIntent = Intent(this, AlarmForegroundService::class.java).apply {
                action = ACTION_DISMISS
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            }
            val snoozePi = PendingIntent.getForegroundService(
                this, 1002, snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val dismissPi = PendingIntent.getForegroundService(
                this, 1003, dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setFullScreenIntent(fsPending, true)
                .addAction(0, "Snooze", snoozePi)
                .addAction(0, "Dismiss", dismissPi)
        }
        return builder.build()
    }

    private fun launchLockscreenUi(alarmId: Long) {
        val i = Intent(this, RingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
        }
        runCatching { startActivity(i) }
    }

    private fun acquireWakeLock(timeoutMin: Int) {
        wakeLock?.let { if (it.isHeld) it.release() }
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MonoAlarm:RingLock").apply {
            acquire((timeoutMin.coerceAtLeast(1) + 2) * 60_000L)
        }
    }

    override fun onDestroy() {
        startJob?.cancel()
        loopJob?.cancel()
        actionJob?.cancel()
        audio.stop()
        haptics.stop()
        tts?.shutdown()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        activeAlarm = null
        _state.value = ActiveAlarmUiState()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SNOOZE = "com.aarush.monoalarm.ACTION_SNOOZE"
        const val ACTION_DISMISS = "com.aarush.monoalarm.ACTION_DISMISS"
        private const val NOTIF_ID = 4201

        private val _state = MutableStateFlow(ActiveAlarmUiState())
        val state: StateFlow<ActiveAlarmUiState> = _state
    }
}
