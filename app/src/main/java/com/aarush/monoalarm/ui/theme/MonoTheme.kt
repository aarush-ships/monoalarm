package com.aarush.monoalarm.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object MonoDimens {
    val Hairline = 0.5.dp
    val GroupRadius = 18.dp
    val HeroRadius = 22.dp
}

object MonoPalette {
    // True iOS Grouped Table Light Mode
    val LightBg = Color(0xFFF2F2F7)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSunken = Color(0xFFE5E5EA)
    val LightControlOutline = Color(0xFF767680)
    val LightHairline = Color(0x2E3C3C43)
    val LightInk = Color(0xFF000000)
    val LightMuted = Color(0xFF5A5A5E) // >= 4.5:1 on LightSunken & LightSurface

    // True OLED Dark Ladder
    val DarkBg = Color(0xFF000000)
    val DarkLow = Color(0xFF111113)
    val DarkSurface = Color(0xFF1C1C1E)
    val DarkHigh = Color(0xFF2C2C2E)
    val DarkHighest = Color(0xFF3A3A3C)
    val DarkControlOutline = Color(0xFF636366)
    val DarkHairline = Color(0x66545458)
    val DarkInk = Color(0xFFF5F5F7)
    val DarkMuted = Color(0xFF98989D)

    val DangerLight = Color(0xFFB42318)
    val DangerDark = Color(0xFFFF453A)
}

private val LightColors = lightColorScheme(
    primary = MonoPalette.LightInk,
    onPrimary = MonoPalette.LightSurface,
    primaryContainer = MonoPalette.LightSunken,
    onPrimaryContainer = MonoPalette.LightInk,
    secondary = MonoPalette.LightMuted,
    onSecondary = MonoPalette.LightSurface,
    secondaryContainer = MonoPalette.LightSunken,
    onSecondaryContainer = MonoPalette.LightInk,
    background = MonoPalette.LightBg,
    onBackground = MonoPalette.LightInk,
    surface = MonoPalette.LightSurface,
    onSurface = MonoPalette.LightInk,
    surfaceVariant = MonoPalette.LightSunken,
    onSurfaceVariant = MonoPalette.LightMuted,
    surfaceContainerLowest = MonoPalette.LightSurface,
    surfaceContainerLow = MonoPalette.LightBg,
    surfaceContainer = MonoPalette.LightSurface,
    surfaceContainerHigh = MonoPalette.LightSunken,
    surfaceContainerHighest = MonoPalette.LightSunken,
    outline = MonoPalette.LightControlOutline,
    outlineVariant = MonoPalette.LightHairline,
    error = MonoPalette.DangerLight
)

private val DarkColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = MonoPalette.DarkHigh,
    onPrimaryContainer = MonoPalette.DarkInk,
    secondary = MonoPalette.DarkMuted,
    onSecondary = Color.Black,
    secondaryContainer = MonoPalette.DarkHigh,
    onSecondaryContainer = MonoPalette.DarkInk,
    background = MonoPalette.DarkBg,
    onBackground = MonoPalette.DarkInk,
    surface = MonoPalette.DarkSurface,
    onSurface = MonoPalette.DarkInk,
    surfaceVariant = MonoPalette.DarkHigh,
    onSurfaceVariant = MonoPalette.DarkMuted,
    surfaceContainerLowest = MonoPalette.DarkBg,
    surfaceContainerLow = MonoPalette.DarkLow,
    surfaceContainer = MonoPalette.DarkSurface,
    surfaceContainerHigh = MonoPalette.DarkHigh,
    surfaceContainerHighest = MonoPalette.DarkHighest,
    outline = MonoPalette.DarkControlOutline,
    outlineVariant = MonoPalette.DarkHairline,
    error = MonoPalette.DangerDark
)

private val MonoTypography = Typography(
    displayLarge = TextStyle(fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp, fontFeatureSettings = "tnum"),
    displayMedium = TextStyle(fontSize = 42.sp, lineHeight = 46.sp, fontWeight = FontWeight.Light, letterSpacing = (-1.4).sp, fontFeatureSettings = "tnum"),
    headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp)
)

@Composable
fun MonoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        label = "switchTrack"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "switchThumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "switchOffset"
    )

    Box(
        modifier = modifier
            .size(width = 51.dp, height = 48.dp)
            .semantics {
                role = Role.Switch
                contentDescription = description
                stateDescription = if (checked) "On" else "Off"
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(51.dp)
                .height(31.dp)
                .clip(CircleShape)
                .background(trackColor)
                .border(MonoDimens.Hairline, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(27.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

@Composable
fun InsetGroup(
    header: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (header != null) {
            Text(
                text = header.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MonoDimens.GroupRadius),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(MonoDimens.Hairline, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun MonoAlarmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = MonoTypography,
        content = content
    )
}
