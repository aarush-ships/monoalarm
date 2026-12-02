package com.aarush.monoalarm.ui.sounds

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aarush.monoalarm.data.SoundSource
import com.aarush.monoalarm.data.StudioCatalog
import com.aarush.monoalarm.engine.AudioCache
import com.aarush.monoalarm.engine.SystemToneItem
import com.aarush.monoalarm.ui.theme.InsetGroup
import com.aarush.monoalarm.ui.theme.MonoDimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SoundsScreen(
    systemTones: List<SystemToneItem>,
    previewingId: String?,
    onPreview: (SoundSource, String) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var localName by rememberSaveable { mutableStateOf<String?>(null) }
    var localPath by rememberSaveable { mutableStateOf<String?>(null) }
    var importError by rememberSaveable { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        importError = null
        scope.launch {
            val imported = withContext(Dispatchers.IO) { AudioCache.importLocalAudio(ctx, uri) }
            if (imported != null) {
                localName = imported.first
                localPath = imported.second
                onPreview(SoundSource.LOCAL_FILE, imported.second)
            } else {
                importError = "Could not load selected audio file"
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 112.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sounds", style = MaterialTheme.typography.headlineMedium)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    onClick = { picker.launch(arrayOf("audio/*")) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Import Audio", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            importError?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            }
        }

        val name = localName
        val path = localPath
        if (name != null && path != null) {
            item {
                InsetGroup(header = "Local Audio") {
                    SoundRow(
                        title = name,
                        subtitle = "Cached for Direct Boot",
                        playing = previewingId == path,
                        onClick = { onPreview(SoundSource.LOCAL_FILE, path) }
                    )
                }
            }
        }

        StudioCatalog.moodOrder.forEach { mood ->
            val groupTones = StudioCatalog.tones.filter { it.mood == mood }
            if (groupTones.isNotEmpty()) {
                item(key = mood) {
                    InsetGroup(header = mood) {
                        groupTones.forEachIndexed { idx, tone ->
                            SoundRow(
                                title = tone.title,
                                subtitle = tone.detail,
                                playing = previewingId == tone.id,
                                onClick = { onPreview(SoundSource.BUNDLED, tone.id) }
                            )
                            if (idx < groupTones.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 18.dp),
                                    thickness = MonoDimens.Hairline,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (systemTones.isNotEmpty()) {
            item(key = "system_tones") {
                InsetGroup(header = "System Alarm Sounds (${systemTones.size})") {
                    systemTones.forEachIndexed { idx, sys ->
                        SoundRow(
                            title = sys.title,
                            subtitle = "Android System",
                            playing = previewingId == sys.uri,
                            onClick = { onPreview(SoundSource.SYSTEM, sys.uri) }
                        )
                        if (idx < systemTones.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 18.dp),
                                thickness = MonoDimens.Hairline,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundRow(title: String, subtitle: String, playing: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (playing) {
            AudioPulseBars()
        } else {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AudioPulseBars() {
    val inf = rememberInfiniteTransition(label = "pulse")
    val h1 by inf.animateFloat(0.3f, 1.0f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val h2 by inf.animateFloat(0.9f, 0.25f, infiniteRepeatable(tween(340), RepeatMode.Reverse), label = "b2")
    val h3 by inf.animateFloat(0.4f, 0.95f, infiniteRepeatable(tween(510), RepeatMode.Reverse), label = "b3")

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(18.dp)
    ) {
        listOf(h1, h2, h3).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((18f * frac).dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}
