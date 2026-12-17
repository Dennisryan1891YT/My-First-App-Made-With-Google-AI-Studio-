package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VhsStudioDarkColorScheme = darkColorScheme(
  primary = AnalogAmber,
  onPrimary = CrtObsidian,
  primaryContainer = AnalogAmberContainer,
  onPrimaryContainer = AnalogAmberSoft,
  secondary = PhosphorCyan,
  onSecondary = CrtObsidian,
  secondaryContainer = PhosphorCyanContainer,
  onSecondaryContainer = PhosphorCyan,
  tertiary = VhsCrimson,
  onTertiary = TapeLabelCream,
  tertiaryContainer = VhsCrimsonContainer,
  onTertiaryContainer = TapeLabelCream,
  background = CrtObsidian,
  onBackground = TapeLabelCream,
  surface = CrtDeckCharcoal,
  onSurface = TapeLabelCream,
  surfaceVariant = CrtElevatedSurface,
  onSurfaceVariant = TapeMutedText,
  surfaceContainerLow = CrtDeckCharcoal,
  surfaceContainer = CrtElevatedSurface,
  surfaceContainerHigh = CrtSurfaceBright,
  outline = TapeSubtleBorder,
  outlineVariant = TapeSubtleBorder,
  error = VhsCrimson,
  onError = TapeLabelCream,
)

private val VhsStudioShapes = Shapes(
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VhsStudioTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = VhsStudioDarkColorScheme,
    typography = VhsStudioTypography,
    shapes = VhsStudioShapes,
    content = content,
  )
}
