package com.aarush.monoalarm.engine

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class TtsAnnouncer(
    context: Context,
    private val onSpeakingChanged: (Boolean) -> Unit
) {
    private val lock = Any()
    private var tts: TextToSpeech? = null
    private var ready = false
    private var initFailed = false
    private var isShutdown = false
    private var pending: PendingSpeech? = null
    private var activeUtteranceId: String? = null
    private val waiters = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    private data class PendingSpeech(
        val id: String,
        val text: String,
        val pitch: Float,
        val rate: Float
    )

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            synchronized(lock) {
                if (isShutdown) return@synchronized
                if (status == TextToSpeech.SUCCESS) {
                    ready = true
                    tts?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            synchronized(lock) { activeUtteranceId = utteranceId }
                            onSpeakingChanged(true)
                        }
                        override fun onDone(utteranceId: String?) = finishUtterance(utteranceId)
                        override fun onStop(utteranceId: String?, interrupted: Boolean) = finishUtterance(utteranceId)
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) = finishUtterance(utteranceId)
                        override fun onError(utteranceId: String?, errorCode: Int) = finishUtterance(utteranceId)
                    })
                    val queued = pending
                    pending = null
                    if (queued != null) dispatchSpeakLocked(queued)
                } else {
                    initFailed = true
                    pending = null
                    waiters.values.forEach { it.complete(Unit) }
                    waiters.clear()
                }
            }
        }
    }

    private fun finishUtterance(utteranceId: String?) {
        val shouldUnduck = synchronized(lock) {
            if (utteranceId == null || utteranceId == activeUtteranceId) {
                activeUtteranceId = null
                true
            } else {
                false
            }
        }
        if (shouldUnduck) onSpeakingChanged(false)
        utteranceId?.let { waiters.remove(it)?.complete(Unit) }
    }

    fun speak(text: String, pitch: Float = 1.0f, rate: Float = 1.0f): String? {
        if (text.isBlank()) return null
        val item = PendingSpeech(UUID.randomUUID().toString(), text, pitch, rate)
        synchronized(lock) {
            if (isShutdown || initFailed) return null
            if (!ready) {
                pending?.let { waiters.remove(it.id)?.complete(Unit) }
                pending = item
            } else {
                dispatchSpeakLocked(item)
            }
        }
        return item.id
    }

    suspend fun speakAndAwait(text: String, pitch: Float = 1.0f, rate: Float = 1.0f, timeoutMs: Long = 4500L) {
        if (text.isBlank()) return
        val deferred = CompletableDeferred<Unit>()
        val id = UUID.randomUUID().toString()
        val item = PendingSpeech(id, text, pitch, rate)
        val shouldWait = synchronized(lock) {
            if (isShutdown || initFailed) {
                false
            } else {
                waiters[id] = deferred
                if (!ready) {
                    pending?.let { waiters.remove(it.id)?.complete(Unit) }
                    pending = item
                } else {
                    dispatchSpeakLocked(item)
                }
                true
            }
        }
        if (shouldWait) {
            val completed = withTimeoutOrNull(timeoutMs) { deferred.await() }
            waiters.remove(id)
            if (completed == null) {
                synchronized(lock) {
                    if (activeUtteranceId == id) {
                        activeUtteranceId = null
                        runCatching { tts?.stop() }
                    }
                }
                onSpeakingChanged(false)
            }
        }
    }

    private fun dispatchSpeakLocked(item: PendingSpeech) {
        val engine = tts ?: run {
            waiters.remove(item.id)?.complete(Unit)
            return
        }
        activeUtteranceId = item.id
        engine.setPitch(item.pitch.coerceIn(0.5f, 2.0f))
        engine.setSpeechRate(item.rate.coerceIn(0.5f, 2.0f))
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, android.media.AudioManager.STREAM_ALARM)
        }
        val res = engine.speak(item.text, TextToSpeech.QUEUE_FLUSH, params, item.id)
        if (res != TextToSpeech.SUCCESS) {
            if (activeUtteranceId == item.id) activeUtteranceId = null
            waiters.remove(item.id)?.complete(Unit)
        }
    }

    fun shutdown() {
        synchronized(lock) {
            isShutdown = true
            ready = false
            pending = null
            activeUtteranceId = null
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
        }
        onSpeakingChanged(false)
        waiters.values.forEach { it.complete(Unit) }
        waiters.clear()
    }
}
