package com.aarush.monoalarm.ui

import android.app.Application
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aarush.monoalarm.data.AlarmDatabase
import com.aarush.monoalarm.data.AlarmEntity
import com.aarush.monoalarm.data.SoundSource
import com.aarush.monoalarm.data.StudioCatalog
import com.aarush.monoalarm.engine.AlarmScheduler
import com.aarush.monoalarm.engine.AudioCache
import com.aarush.monoalarm.engine.SystemToneItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = AlarmDatabase.get(app).alarmDao()
    private var previewPlayer: MediaPlayer? = null
    private var previewJob: Job? = null

    val alarms: StateFlow<List<AlarmEntity>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _systemTones = MutableStateFlow<List<SystemToneItem>>(emptyList())
    val systemTones: StateFlow<List<SystemToneItem>> = _systemTones

    private val _previewingId = MutableStateFlow<String?>(null)
    val previewingId: StateFlow<String?> = _previewingId

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _systemTones.value = AudioCache.listSystemAlarmTones(app)
        }
    }

    fun saveAlarm(alarm: AlarmEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleaned = if (alarm.soundSource != SoundSource.LOCAL_FILE.name) {
                alarm.copy(cachedLocalPath = null)
            } else alarm
            val id = dao.upsert(cleaned)
            val saved = cleaned.copy(id = if (cleaned.id == 0L) id else cleaned.id)
            if (saved.enabled) {
                val triggerMs = AlarmScheduler.schedule(getApplication(), saved)
                dao.update(saved.copy(nextTriggerEpochMs = triggerMs))
            } else {
                AlarmScheduler.cancel(getApplication(), saved.id)
            }
            pruneOrphanAudio()
        }
    }

    fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        saveAlarm(alarm.copy(enabled = enabled, activeSnoozeCount = 0))
    }

    fun deleteAlarm(alarm: AlarmEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            AlarmScheduler.cancel(getApplication(), alarm.id)
            dao.delete(alarm)
            pruneOrphanAudio()
        }
    }

    private suspend fun pruneOrphanAudio() {
        val used = dao.getAllCachedPaths().toSet()
        AudioCache.pruneUnreferenced(getApplication(), used)
    }

    fun previewTone(source: SoundSource, uriOrId: String) {
        if (_previewingId.value == uriOrId) {
            stopPreview()
            return
        }
        stopPreview()
        if (source == SoundSource.SILENT) return

        previewJob = viewModelScope.launch {
            val ctx = getApplication<Application>()
            val prepared = withContext(Dispatchers.IO) {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setOnCompletionListener { stopPreview() }
                }
                try {
                    when (source) {
                        SoundSource.BUNDLED -> {
                            val afd = ctx.resources.openRawResourceFd(StudioCatalog.byId(uriOrId).rawResId)
                            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                            afd.close()
                        }
                        SoundSource.SYSTEM -> mp.setDataSource(ctx, Uri.parse(uriOrId))
                        SoundSource.LOCAL_FILE -> mp.setDataSource(uriOrId)
                        SoundSource.SILENT -> return@withContext null
                    }
                    mp.prepare()
                    ensureActive()
                    mp
                } catch (e: CancellationException) {
                    runCatching { mp.release() }
                    throw e
                } catch (_: Exception) {
                    runCatching { mp.release() }
                    null
                }
            } ?: return@launch

            previewPlayer = prepared
            _previewingId.value = uriOrId
            prepared.start()
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        runCatching { previewPlayer?.stop() }
        runCatching { previewPlayer?.release() }
        previewPlayer = null
        _previewingId.value = null
    }

    override fun onCleared() {
        stopPreview()
        super.onCleared()
    }
}
