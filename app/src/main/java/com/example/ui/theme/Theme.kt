package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = VioletaPrimario,
    onPrimary = PureWhite,
    primaryContainer = LavandaActiva,
    onPrimaryContainer = VioletaProfundo,
    secondary = MagentaMarca,
    onSecondary = PureWhite,
    secondaryContainer = RosaPastel,
    onSecondaryContainer = RosaFucsia,
    tertiary = VioletaVibrante,
    onTertiary = PureWhite,
    background = CanvasBase,
    onBackground = SlateDarkBg,
    surface = PureWhite,
    onSurface = SlateDarkBg,
    surfaceVariant = SuperficieSuave,
    onSurfaceVariant = SlateMutedText,
    outline = BordeTarjeta,
    outlineVariant = BordeFuerte,
    error = CarmesiError,
    onError = PureWhite,
    errorContainer = CarmesiFondo,
    onErrorContainer = CarmesiError,
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF1E103C),
    primaryContainer = VioletaProfundo,
    onPrimaryContainer = LavandaActiva,
    secondary = RosaSecundario,
    onSecondary = Color(0xFF3E0A26),
    secondaryContainer = Color(0xFF6B1545),
    onSecondaryContainer = RosaPastel,
    tertiary = VioletaSplash,
    onTertiary = PureWhite,
    background = SlateDarkBg,
    onBackground = DarkTextPrimary,
    surface = SlateDarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = SlateDarkVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = SlateBorderDark,
    outlineVariant = Color(0xFF475569),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519),
    errorContainer = Color(0xFF881337),
    onErrorContainer = Color(0xFFFFE4E6),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

data class MjAccessibilityConfig(
    val isDark: Boolean = false,
    val compactMode: Boolean = false,
    val highReadability: Boolean = false,
)

val LocalMjAccessibility = staticCompositionLocalOf { MjAccessibilityConfig() }

@Composable
fun MariaJoseAppTheme(
    appearance: String = "Sistema",
    textSize: String = "Normal",
    highReadability: Boolean = false,
    compactMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (appearance) {
        "Oscuro" -> true
        "Claro" -> false
        else -> systemDark
    }

    val scale = when (textSize) {
        "Grande" -> 1.12f
        "Extra Grande" -> 1.24f
        else -> 1.0f
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val typography = buildTypography(scale = scale, highReadability = highReadability)

    CompositionLocalProvider(
        LocalMjAccessibility provides MjAccessibilityConfig(
            isDark = darkTheme,
            compactMode = compactMode,
            highReadability = highReadability,
        )
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
