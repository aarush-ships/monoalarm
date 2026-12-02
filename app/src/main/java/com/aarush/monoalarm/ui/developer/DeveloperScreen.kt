package com.aarush.monoalarm.ui.developer

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aarush.monoalarm.BuildConfig
import com.aarush.monoalarm.engine.AlarmScheduler
import com.aarush.monoalarm.engine.AudioCache
import com.aarush.monoalarm.engine.TtsAnnouncer
import com.aarush.monoalarm.ui.theme.InsetGroup
import com.aarush.monoalarm.ui.theme.MonoDimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DeveloperScreen() {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    fun checkExact() = AlarmScheduler.canScheduleExact(ctx)
    fun checkFsi(): Boolean {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) nm.canUseFullScreenIntent() else true
    }
    fun checkBattery(): Boolean {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(ctx.packageName)
    }

    var exactOk by remember { mutableStateOf(checkExact()) }
    var fsiOk by remember { mutableStateOf(checkFsi()) }
    var batteryOk by remember { mutableStateOf(checkBattery()) }
    var cachedCount by remember { mutableIntStateOf(0) }
    var ttsSpeaking by remember { mutableStateOf(false) }

    val ttsTester = remember { TtsAnnouncer(ctx) { ttsSpeaking = it } }
    DisposableEffect(Unit) { onDispose { ttsTester.shutdown() } }

    fun refreshCacheCount() {
        scope.launch {
            cachedCount = withContext(Dispatchers.IO) { AudioCache.cachedFileCount(ctx) }
        }
    }

    LaunchedEffect(Unit) { refreshCacheCount() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactOk = checkExact()
                fsiOk = checkFsi()
                batteryOk = checkBattery()
                refreshCacheCount()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text("Developer", style = MaterialTheme.typography.headlineMedium)

        // Aarush Gupta Monogram Identity Card
        InsetGroup {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(MonoDimens.Hairline, MaterialTheme.colorScheme.outline)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "A",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Aarush", style = MaterialTheme.typography.titleLarge)
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(MonoDimens.Hairline, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Creator & Lead Engineer · MonoAlarm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "com.aarush.monoalarm · MIT",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // System Reliability Health & Live TTS Check
        InsetGroup(header = "System Reliability Health") {
            HealthRow(
                label = "Exact Alarm Permission",
                status = if (exactOk) "Granted" else "Grant",
                healthy = exactOk,
                enabled = !exactOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching {
                        ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(Uri.parse("package:${ctx.packageName}")))
                    }
                }
            }
            InsetDivider()
            HealthRow(
                label = "Full-Screen Lockscreen Intent",
                status = if (fsiOk) "Granted" else "Grant",
                healthy = fsiOk,
                enabled = !fsiOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    runCatching {
                        ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).setData(Uri.parse("package:${ctx.packageName}")))
                    }
                }
            }
            InsetDivider()
            HealthRow(
                label = "Battery Optimization",
                status = if (batteryOk) "Exempt" else "Exempt Now",
                healthy = batteryOk,
                enabled = !batteryOk
            ) {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }
            InsetDivider()
            HealthRow(
                label = "Direct Boot Audio Cache",
                status = if (cachedCount == 0) "16 Studio" else "$cachedCount + 16",
                healthy = true,
                enabled = true
            ) {
                refreshCacheCount()
            }
            InsetDivider()
            HealthRow(
                label = "Talking Snooze Voice Check",
                status = if (ttsSpeaking) "Speaking..." else "Test Voice",
                healthy = ttsSpeaking,
                enabled = !ttsSpeaking
            ) {
                ttsTester.speak("MonoAlarm Talking Snooze voice check. Ready.")
            }
        }

        InsetGroup(header = "Engineering & Philosophy") {
            Text(
                text = "Designed and built by Aarush. MonoAlarm is an offline-first, zero-ad monochrome Android alarm engine combining Direct Boot scheduling, configurable loop-back intervals, Talking Snooze (TTS), and 16 studio-synthesized tones led by psychoacoustic aggressive wake-up alarms.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(18.dp)
            )
        }
    }
}

@Composable
private fun InsetDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 18.dp),
        thickness = MonoDimens.Hairline,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

@Composable
private fun HealthRow(
    label: String,
    status: String,
    healthy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            shape = CircleShape,
            color = if (healthy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            border = if (healthy) null else BorderStroke(MonoDimens.Hairline, MaterialTheme.colorScheme.outline)
        ) {
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = if (healthy) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}
