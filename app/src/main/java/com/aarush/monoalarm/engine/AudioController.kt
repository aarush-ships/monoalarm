package com.aarush.monoalarm.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import com.aarush.monoalarm.data.AlarmEntity
import com.aarush.monoalarm.data.SoundSource
import com.aarush.monoalarm.data.StudioCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AudioController(private val context: Context) {

    private val lock = Any()
    private var player: MediaPlayer? = null
    private var rampJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Volatile private var currentBaseVolume: Float = 0.85f
    @Volatile private var isDucked: Boolean = false
    @Volatile private var duckFactor: Float = 0.2f

    private val alarmAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    suspend fun start(alarm: AlarmEntity, scope: CoroutineScope) {
        stop()
        if (alarm.soundSource == SoundSource.SILENT.name) return

        duckFactor = (alarm.ttsDuckVolumePercent.coerceIn(0, 100)) / 100f

        val prepared = withContext(Dispatchers.IO) {
            prepareWithFallback(alarm)
        } ?: return

        try {
            scope.ensureActive()
            synchronized(lock) {
                runCatching { player?.stop() }
                runCatching { player?.release() }
                isDucked = false
                requestFocusLocked()
                player = prepared
                currentBaseVolume = AlarmMath.crescendoVolume(0L, alarm.crescendoSec, alarm.maxVolumePercent)
                applyVolumeLocked(prepared)
                prepared.start()
            }
            launchCrescendo(alarm, scope)
        } catch (e: CancellationException) {
            runCatching { prepared.release() }
            throw e
        }
    }

    private fun prepareWithFallback(alarm: AlarmEntity): MediaPlayer? {
        val mp = MediaPlayer().apply {
            setAudioAttributes(alarmAttrs)
            isLooping = true
        }
        try {
            if (loadSource(mp, alarm)) {
                mp.prepare()
                return mp
            }
        } catch (e: CancellationException) {
            runCatching { mp.release() }
            throw e
        } catch (_: Exception) {}

        // Guaranteed bundled fallback if primary source or prepare() failed
        return try {
            loadFallback(mp)
            mp.prepare()
            mp
        } catch (_: Exception) {
            runCatching { mp.release() }
            null
        }
    }

    fun resumeAfterLoopGap(alarm: AlarmEntity, scope: CoroutineScope): Boolean {
        val resumed = synchronized(lock) {
            val mp = player ?: return@synchronized false
            runCatching {
                isDucked = false
                requestFocusLocked()
                mp.seekTo(0)
                currentBaseVolume = AlarmMath.crescendoVolume(0L, alarm.crescendoSec, alarm.maxVolumePercent)
                applyVolumeLocked(mp)
                mp.start()
                true
            }.getOrDefault(false)
        }
        if (resumed) launchCrescendo(alarm, scope)
        return resumed
    }

    private fun launchCrescendo(alarm: AlarmEntity, scope: CoroutineScope) {
        rampJob?.cancel()
        if (alarm.crescendoSec <= 0) return
        rampJob = scope.launch {
            val startElapsed = SystemClock.elapsedRealtime()
            while (isActive) {
                val elapsed = SystemClock.elapsedRealtime() - startElapsed
                synchronized(lock) {
                    currentBaseVolume = AlarmMath.crescendoVolume(
                        elapsed, alarm.crescendoSec, alarm.maxVolumePercent
                    )
                    player?.let { applyVolumeLocked(it) }
                }
                if (elapsed >= alarm.crescendoSec * 1000L) break
                delay(50L)
            }
        }
    }

    fun setDucked(ducked: Boolean) {
        synchronized(lock) {
            isDucked = ducked
            player?.let { applyVolumeLocked(it) }
        }
    }

    fun pauseForLoopGap() {
        rampJob?.cancel()
        synchronized(lock) {
            runCatching { player?.let { if (it.isPlaying) it.pause() } }
            abandonFocusLocked()
        }
    }

    fun stop() {
        rampJob?.cancel()
        rampJob = null
        synchronized(lock) {
            isDucked = false
            runCatching { player?.stop() }
            runCatching { player?.release() }
            player = null
            abandonFocusLocked()
        }
    }

    private fun applyVolumeLocked(mp: MediaPlayer) {
        val v = if (isDucked) (currentBaseVolume * duckFactor).coerceIn(0.0f, 1.0f) else currentBaseVolume
        runCatching { mp.setVolume(v, v) }
    }

    private fun loadSource(mp: MediaPlayer, alarm: AlarmEntity): Boolean = try {
        when (SoundSource.valueOf(alarm.soundSource)) {
            SoundSource.BUNDLED -> {
                val tone = StudioCatalog.byId(alarm.soundUri)
                val afd = context.resources.openRawResourceFd(tone.rawResId)
                try {
                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                } finally {
                    afd.close()
                }
                true
            }
            SoundSource.LOCAL_FILE -> {
                val cached = alarm.cachedLocalPath?.let { File(it) }
                when {
                    cached != null && cached.exists() -> {
                        mp.setDataSource(cached.absolutePath)
                        true
                    }
                    alarm.soundUri.isNotBlank() -> {
                        mp.setDataSource(context, Uri.parse(alarm.soundUri))
                        true
                    }
                    else -> false
                }
            }
            SoundSource.SYSTEM -> {
                mp.setDataSource(context, Uri.parse(alarm.soundUri))
                true
            }
            SoundSource.SILENT -> false
        }
    } catch (_: Exception) {
        false
    }

    private fun loadFallback(mp: MediaPlayer) {
        mp.reset()
        mp.setAudioAttributes(alarmAttrs)
        mp.isLooping = true
        val afd = context.resources.openRawResourceFd(StudioCatalog.tones.first().rawResId)
        try {
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        } finally {
            afd.close()
        }
    }

    private fun requestFocusLocked() {
        abandonFocusLocked()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(alarmAttrs)
            .build()
        audioManager.requestAudioFocus(req)
        focusRequest = req
    }

    private fun abandonFocusLocked() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }
}
