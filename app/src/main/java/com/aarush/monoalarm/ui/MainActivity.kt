package com.aarush.monoalarm.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aarush.monoalarm.data.AlarmEntity
import com.aarush.monoalarm.ui.developer.DeveloperScreen
import com.aarush.monoalarm.ui.editor.AlarmEditorSheet
import com.aarush.monoalarm.ui.home.AlarmsScreen
import com.aarush.monoalarm.ui.sounds.SoundsScreen
import com.aarush.monoalarm.ui.theme.MonoAlarmTheme
import com.aarush.monoalarm.ui.theme.MonoDimens

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    private val notifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            MonoAlarmTheme {
                var selectedTab by rememberSaveable { mutableIntStateOf(0) }
                var editingAlarmId by rememberSaveable { mutableStateOf<Long?>(null) }

                val alarms by vm.alarms.collectAsState()
                val systemTones by vm.systemTones.collectAsState()
                val previewingId by vm.previewingId.collectAsState()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                        label = "tabTransition"
                    ) { tab ->
                        when (tab) {
                            0 -> AlarmsScreen(
                                alarms = alarms,
                                onAddClick = { editingAlarmId = -1L },
                                onEditClick = { editingAlarmId = it.id },
                                onToggle = { a, on -> vm.toggleAlarm(a, on) }
                            )
                            1 -> SoundsScreen(
                                systemTones = systemTones,
                                previewingId = previewingId,
                                onPreview = { src, id -> vm.previewTone(src, id) }
                            )
                            2 -> DeveloperScreen()
                        }
                    }

                    FloatingCapsuleTabBar(
                        selectedTab = selectedTab,
                        onSelect = { idx ->
                            if (idx != 1) vm.stopPreview()
                            selectedTab = idx
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                    )

                    val target = when (val id = editingAlarmId) {
                        null -> null
                        -1L -> AlarmEntity()
                        else -> alarms.firstOrNull { it.id == id }
                    }
                    if (target != null) {
                        AlarmEditorSheet(
                            initial = target,
                            systemTones = systemTones,
                            onPreviewTone = { src, id -> vm.previewTone(src, id) },
                            onStopPreview = { vm.stopPreview() },
                            onDismiss = {
                                vm.stopPreview()
                                editingAlarmId = null
                            },
                            onSave = {
                                vm.stopPreview()
                                vm.saveAlarm(it)
                                editingAlarmId = null
                            },
                            onDelete = if (target.id != 0L) {
                                {
                                    vm.stopPreview()
                                    vm.deleteAlarm(it)
                                    editingAlarmId = null
                                }
                            } else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingCapsuleTabBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val items = listOf(
        Triple(0, "Alarms", Icons.Rounded.Alarm),
        Triple(1, "Sounds", Icons.Rounded.MusicNote),
        Triple(2, "Developer", Icons.Rounded.Code)
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(MonoDimens.Hairline, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .height(60.dp)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (idx, label, icon) ->
                CapsuleTabItem(
                    label = label,
                    icon = icon,
                    isSelected = selectedTab == idx,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(idx)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CapsuleTabItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "tabTint"
    )
    val bg by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent,
        label = "tabBg"
    )
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(bg)
            .semantics {
                role = Role.Tab
                selected = isSelected
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}
