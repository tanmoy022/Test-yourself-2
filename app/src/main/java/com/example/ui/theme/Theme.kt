package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class AppThemeMode(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val previewBg: Color,
    val previewSurface: Color,
    val previewAccent: Color
) {
    BLACK_WHITE(
        id = "black_white",
        displayName = "Black + White",
        subtitle = "Minimal obsidian monochrome",
        previewBg = BWBackground,
        previewSurface = BWSurfaceVariant,
        previewAccent = BWPrimary
    ),
    BLACK_LAVENDER(
        id = "black_lavender",
        displayName = "Black + Lavender",
        subtitle = "Deep onyx with soft violet",
        previewBg = LVBackground,
        previewSurface = LVSurfaceVariant,
        previewAccent = LVPrimary
    ),
    DARK_BABY_PINK(
        id = "dark_baby_pink",
        displayName = "Dark Baby Pink",
        subtitle = "Velvet charcoal with blush pink",
        previewBg = BPBackground,
        previewSurface = BPSurfaceVariant,
        previewAccent = BPPrimary
    );

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: BLACK_WHITE
    }
}

@Immutable
data class StatusColors(
    val success: Color = StatusSuccess,
    val successContainer: Color = StatusSuccessContainer,
    val error: Color = StatusError,
    val errorContainer: Color = StatusErrorContainer,
    val warning: Color = StatusWarning,
    val warningContainer: Color = StatusWarningContainer,
    val info: Color = StatusInfo,
    val infoContainer: Color = StatusInfoContainer
)

val LocalStatusColors = staticCompositionLocalOf { StatusColors() }

private val BlackWhiteColorScheme = darkColorScheme(
    primary = BWPrimary,
    onPrimary = BWOnPrimary,
    primaryContainer = BWPrimaryContainer,
    onPrimaryContainer = BWOnPrimaryContainer,
    secondary = BWSecondary,
    onSecondary = BWOnSecondary,
    secondaryContainer = BWSecondaryContainer,
    onSecondaryContainer = BWOnSecondaryContainer,
    tertiary = BWSecondary,
    onTertiary = BWOnSecondary,
    background = BWBackground,
    onBackground = BWOnBackground,
    surface = BWSurface,
    onSurface = BWOnSurface,
    surfaceVariant = BWSurfaceVariant,
    onSurfaceVariant = BWOnSurfaceVariant,
    surfaceContainerLowest = BWBackground,
    surfaceContainerLow = BWSurface,
    surfaceContainer = BWSurfaceVariant,
    surfaceContainerHigh = BWSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF2E2E36),
    outline = BWOutline,
    outlineVariant = BWOutlineVariant,
    error = StatusError,
    onError = Color(0xFF2E0710),
    errorContainer = StatusErrorContainer,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val BlackLavenderColorScheme = darkColorScheme(
    primary = LVPrimary,
    onPrimary = LVOnPrimary,
    primaryContainer = LVPrimaryContainer,
    onPrimaryContainer = LVOnPrimaryContainer,
    secondary = LVSecondary,
    onSecondary = LVOnSecondary,
    secondaryContainer = LVSecondaryContainer,
    onSecondaryContainer = LVOnSecondaryContainer,
    tertiary = Color(0xFFE9D5FF),
    onTertiary = LVOnPrimary,
    background = LVBackground,
    onBackground = LVOnBackground,
    surface = LVSurface,
    onSurface = LVOnSurface,
    surfaceVariant = LVSurfaceVariant,
    onSurfaceVariant = LVOnSurfaceVariant,
    surfaceContainerLowest = LVBackground,
    surfaceContainerLow = LVSurface,
    surfaceContainer = LVSurfaceVariant,
    surfaceContainerHigh = LVSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF302744),
    outline = LVOutline,
    outlineVariant = LVOutlineVariant,
    error = StatusError,
    onError = Color(0xFF2E0710),
    errorContainer = StatusErrorContainer,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val DarkBabyPinkColorScheme = darkColorScheme(
    primary = BPPrimary,
    onPrimary = BPOnPrimary,
    primaryContainer = BPPrimaryContainer,
    onPrimaryContainer = BPOnPrimaryContainer,
    secondary = BPSecondary,
    onSecondary = BPOnSecondary,
    secondaryContainer = BPSecondaryContainer,
    onSecondaryContainer = BPOnSecondaryContainer,
    tertiary = Color(0xFFFDE2EC),
    onTertiary = BPOnPrimary,
    background = BPBackground,
    onBackground = BPOnBackground,
    surface = BPSurface,
    onSurface = BPOnSurface,
    surfaceVariant = BPSurfaceVariant,
    onSurfaceVariant = BPOnSurfaceVariant,
    surfaceContainerLowest = BPBackground,
    surfaceContainerLow = BPSurface,
    surfaceContainer = BPSurfaceVariant,
    surfaceContainerHigh = BPSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF3A2632),
    outline = BPOutline,
    outlineVariant = BPOutlineVariant,
    error = StatusError,
    onError = Color(0xFF2E0710),
    errorContainer = StatusErrorContainer,
    onErrorContainer = Color(0xFFFFD9DF)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun colorSchemeFor(mode: AppThemeMode): ColorScheme = when (mode) {
    AppThemeMode.BLACK_WHITE -> BlackWhiteColorScheme
    AppThemeMode.BLACK_LAVENDER -> BlackLavenderColorScheme
    AppThemeMode.DARK_BABY_PINK -> DarkBabyPinkColorScheme
}

@Composable
fun TestYourselfTheme(
    themeMode: AppThemeMode = AppThemeMode.BLACK_WHITE,
    content: @Composable () -> Unit
) {
    val colorScheme = colorSchemeFor(themeMode)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    CompositionLocalProvider(LocalStatusColors provides StatusColors()) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
