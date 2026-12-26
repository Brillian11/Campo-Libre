package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.MeasurementUnit
import com.example.core.WeatherUnit

@Immutable
data class NomadExtendedColors(
    val ok: Color,
    val okContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val warn: Color,
    val warnContainer: Color,
    val mapGrid: Color,
    val mapContourMinor: Color,
    val mapContourMajor: Color,
    val mapTerrainFill: Color,
    val scrimDark: Color
)

private val DarkExtendedColors = NomadExtendedColors(
    ok = FieldSage,
    okContainer = FieldSageContainer,
    info = SignalCyan,
    infoContainer = SignalCyanContainer,
    warn = SafetyAmber,
    warnContainer = SafetyAmberContainer,
    mapGrid = Color(0xFF283430),
    mapContourMinor = Color(0xFF2F3F39),
    mapContourMajor = Color(0xFF4B6158),
    mapTerrainFill = Color(0xFF18201D),
    scrimDark = Color(0xB80E1211)
)

private val LightExtendedColors = NomadExtendedColors(
    ok = LightSageSecondary,
    okContainer = LightSageContainer,
    info = Color(0xFF1E5F6E),
    infoContainer = Color(0xFFD0E7EC),
    warn = LightAmberPrimary,
    warnContainer = LightAmberContainer,
    mapGrid = Color(0xFFCFC6B3),
    mapContourMinor = Color(0xFFD5CCB8),
    mapContourMajor = Color(0xFFB5A990),
    mapTerrainFill = Color(0xFFE7E0D0),
    scrimDark = Color(0x99F5F1E8)
)

val LocalNomadColors = staticCompositionLocalOf { DarkExtendedColors }
val LocalMeasurementUnit = compositionLocalOf { MeasurementUnit.METRIC }
val LocalWeatherUnit = compositionLocalOf { WeatherUnit.CELSIUS }

private val ExpeditionDarkScheme = darkColorScheme(
    primary = SafetyAmber,
    onPrimary = Color(0xFF221400),
    primaryContainer = SafetyAmberContainer,
    onPrimaryContainer = SafetyAmberOnContainer,
    secondary = FieldSage,
    onSecondary = Color(0xFF0A2016),
    secondaryContainer = FieldSageContainer,
    onSecondaryContainer = FieldSageOnContainer,
    tertiary = SignalCyan,
    onTertiary = Color(0xFF062026),
    tertiaryContainer = SignalCyanContainer,
    onTertiaryContainer = Color(0xFFC3ECF3),
    background = SlateVoid,
    onBackground = ParchmentText,
    surface = SlateSurface,
    onSurface = ParchmentText,
    surfaceVariant = OliveContainerHigh,
    onSurfaceVariant = ParchmentMuted,
    surfaceContainerLowest = SlateVoid,
    surfaceContainerLow = SlateContainerLow,
    surfaceContainer = SlateContainer,
    surfaceContainerHigh = OliveContainerHigh,
    surfaceContainerHighest = OliveContainerHighest,
    outline = SlateOutline,
    outlineVariant = SlateOutlineVariant,
    error = SignalRed,
    onError = Color(0xFF2A0804),
    errorContainer = SignalRedContainer,
    onErrorContainer = Color(0xFFFFCFC8)
)

private val DaylightParchmentScheme = lightColorScheme(
    primary = LightAmberPrimary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = LightAmberContainer,
    onPrimaryContainer = LightAmberOnContainer,
    secondary = LightSageSecondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = LightSageContainer,
    onSecondaryContainer = LightSageOnContainer,
    tertiary = Color(0xFF1E5F6E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD0E7EC),
    onTertiaryContainer = Color(0xFF062730),
    background = ParchmentBg,
    onBackground = InkCharcoal,
    surface = ParchmentSurface,
    onSurface = InkCharcoal,
    surfaceVariant = ParchmentCard,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = ParchmentSurface,
    surfaceContainer = ParchmentCard,
    surfaceContainerHigh = ParchmentCardHigh,
    surfaceContainerHighest = Color(0xFFDAD0BC),
    outline = ParchmentOutline,
    outlineVariant = Color(0xFFD9D0BE),
    error = LightError,
    onError = Color(0xFFFFFFFF),
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF420D07)
)

val NomadShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NOMADTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) ExpeditionDarkScheme else DaylightParchmentScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors
    CompositionLocalProvider(LocalNomadColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = NomadTypography,
            shapes = NomadShapes,
            content = content
        )
    }
}

object NomadTheme {
    val colors: NomadExtendedColors
        @Composable get() = LocalNomadColors.current
}
