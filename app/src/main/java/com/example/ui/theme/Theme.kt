package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme =
  lightColorScheme(
    primary = DeepOceanBlue,
    onPrimary = CloudWhite,
    primaryContainer = SkyBlue,
    onPrimaryContainer = CharcoalInk,
    secondary = WarmAmber,
    onSecondary = CloudWhite,
    secondaryContainer = SunshineYellow,
    onSecondaryContainer = CharcoalInk,
    tertiary = BerryPink,
    onTertiary = CloudWhite,
    background = SoftCream,
    onBackground = CharcoalInk,
    surface = CloudWhite,
    onSurface = CharcoalInk,
    surfaceVariant = ColorTokens.LightPanel,
    onSurfaceVariant = MutedSlate,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = SkyBlue,
    onPrimary = CharcoalInk,
    primaryContainer = DeepOceanBlue,
    onPrimaryContainer = CloudWhite,
    secondary = SunshineYellow,
    onSecondary = CharcoalInk,
    tertiary = BerryPink,
    onTertiary = CloudWhite,
    background = NightSky,
    onBackground = CloudWhite,
    surface = NightSurface,
    onSurface = CloudWhite,
  )

private object ColorTokens {
  val LightPanel = androidx.compose.ui.graphics.Color(0xFFF3F6FA)
}

@Composable
fun FunKidsWorldTheme(
  darkTheme: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  MaterialTheme(colorScheme = colorScheme, typography = AppTypography, content = content)
}
