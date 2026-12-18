package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SurveillanceDarkColorScheme = darkColorScheme(
  primary = ElectricCyan,
  onPrimary = OnElectricCyan,
  primaryContainer = ElectricCyanContainer,
  onPrimaryContainer = ElectricCyan,
  secondary = SignalTeal,
  onSecondary = OnElectricCyan,
  secondaryContainer = SignalTealContainer,
  onSecondaryContainer = SignalTeal,
  tertiary = AmberTelemetry,
  onTertiary = OnElectricCyan,
  tertiaryContainer = AmberContainer,
  onTertiaryContainer = AmberTelemetry,
  error = AlertCrimson,
  onError = SlateTextPrimary,
  errorContainer = AlertCrimsonContainer,
  onErrorContainer = AlertCrimson,
  background = ObsidianBg,
  onBackground = SlateTextPrimary,
  surface = ObsidianSurface,
  onSurface = SlateTextPrimary,
  surfaceVariant = ObsidianSurfaceElevated,
  onSurfaceVariant = SlateTextSecondary,
  surfaceContainerLowest = ObsidianBg,
  surfaceContainerLow = ObsidianSurface,
  surfaceContainer = ObsidianSurfaceElevated,
  surfaceContainerHigh = ObsidianSurfaceHighest,
  outline = ObsidianOutline,
  outlineVariant = ObsidianOutline,
)

private val SurveillanceLightColorScheme = lightColorScheme(
  primary = LightPrimary,
  onPrimary = LightSurface,
  primaryContainer = LightPrimaryContainer,
  onPrimaryContainer = LightPrimary,
  secondary = SignalTeal,
  onSecondary = LightSurface,
  secondaryContainer = LightPrimaryContainer,
  onSecondaryContainer = SignalTeal,
  tertiary = AmberTelemetry,
  onTertiary = LightSurface,
  error = AlertCrimson,
  onError = LightSurface,
  errorContainer = AlertCrimsonContainer,
  onErrorContainer = AlertCrimson,
  background = LightBg,
  onBackground = LightTextPrimary,
  surface = LightSurface,
  onSurface = LightTextPrimary,
  surfaceVariant = LightSurfaceElevated,
  onSurfaceVariant = LightTextSecondary,
  surfaceContainerLowest = LightSurface,
  surfaceContainerLow = LightBg,
  surfaceContainer = LightSurfaceElevated,
  surfaceContainerHigh = LightSurfaceElevated,
  outline = LightOutline,
  outlineVariant = LightOutline,
)

val AppShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun CamViewProTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) SurveillanceDarkColorScheme else SurveillanceLightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    shapes = AppShapes,
    content = content,
  )
}
