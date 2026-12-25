package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = MotoBlue,
    onPrimary = Color.White,
    primaryContainer = MotoBlueContainerLight,
    onPrimaryContainer = OnMotoBlueContainerLight,
    secondary = SlateTeal,
    onSecondary = Color.White,
    secondaryContainer = SlateTealContainerLight,
    onSecondaryContainer = Color(0xFF06372F),
    tertiary = AmberWarm,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = Color(0xFF3A2000),
    error = CoralDestructive,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = Color(0xFF5D0E14),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFFDFE6F3),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
)

private val DarkColors = darkColorScheme(
    primary = MotoBlueDark,
    onPrimary = Color(0xFF0B1C54),
    primaryContainer = MotoBlueContainerDark,
    onPrimaryContainer = OnMotoBlueContainerDark,
    secondary = SlateTealLight,
    onSecondary = Color(0xFF042620),
    secondaryContainer = SlateTealContainerDark,
    onSecondaryContainer = Color(0xFFADF2E4),
    tertiary = Color(0xFFFFCA6B),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = Color(0xFFFFE5B5),
    error = Color(0xFFFF868D),
    onError = Color(0xFF47060C),
    errorContainer = CoralContainerDark,
    onErrorContainer = Color(0xFFFFD8DB),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0A0D12),
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF2B3447),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

val GalleryShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun GalleryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GalleryTypography,
        shapes = GalleryShapes,
        content = content,
    )
}
