package com.melo.music.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// Сочная «музыкальная» палитра-фолбэк (когда динамический цвет недоступен/выключен).
private val Purple = Color(0xFF7C4DFF)
private val Magenta = Color(0xFFE5446D)
private val Teal = Color(0xFF00C2A8)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA3E3B7),
    onPrimary = Color(0xFF00391C),
    primaryContainer = Color(0xFF12512E),
    onPrimaryContainer = Color(0xFFC6FED6),
    secondary = Color(0xFFC5D9CB),
    secondaryContainer = Color(0xFF3A4B3F),
    onSecondaryContainer = Color(0xFFE1F6E7),
    tertiary = Color(0xFF1E4D54),
    tertiaryContainer = Color(0xFF1E4D54),
    onTertiaryContainer = Color(0xFFCEF8FF),
    background = Color(0xFF101411),
    surface = Color(0xFF101411),
    surfaceVariant = Color(0xFF272B28),
    surfaceContainerLow = Color(0xFF181C1A),
    surfaceContainer = Color(0xFF1C211E),
    surfaceContainerHigh = Color(0xFF272B28),
    surfaceContainerHighest = Color(0xFF313633),
    onSurface = Color(0xFFDEE4E0),
    onSurfaceVariant = Color(0xFFCBD8CE),
    outline = Color(0xFFA2AEA5),
    outlineVariant = Color(0xFF6E7A71),
    inverseSurface = Color(0xFFDEE4E0),
    inverseOnSurface = Color(0xFF2D312E),
    inversePrimary = Color(0xFF2E6A45),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

private val LightColors = lightColorScheme(
    primary = Purple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9DEFF),
    onPrimaryContainer = Color(0xFF22005D),
    secondary = Magenta,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E1),
    onSecondaryContainer = Color(0xFF3E001A),
    tertiary = Teal,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFB6FFEF),
    onTertiaryContainer = Color(0xFF00201A),
    background = Color(0xFFFBF8FF),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFEDE7F4),
    onSurfaceVariant = Color(0xFF49454F),
    surfaceContainerLow = Color(0xFFF6F2FA),
    surfaceContainer = Color(0xFFF0EBF6),
    surfaceContainerHigh = Color(0xFFEAE4F2),
    surfaceContainerHighest = Color(0xFFE4DDEC),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

// Крупные «expressive»-скругления.
private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MeloTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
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
        shapes = ExpressiveShapes,
        motionScheme = MotionScheme.expressive(),
        content = {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.foundation.LocalIndication provides M3EPressIndication,
                content = content,
            )
        },
    )
}
