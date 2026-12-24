package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
  SYSTEM("System"),
  DARK("Dark"),
  LIGHT("Light"),
}

private val SonoraDarkColorScheme =
  darkColorScheme(
    primary = SignalTeal,
    onPrimary = OnSignalTeal,
    primaryContainer = SignalTealContainer,
    onPrimaryContainer = OnSignalTealContainer,
    secondary = StudioAmber,
    onSecondary = OnStudioAmber,
    secondaryContainer = StudioAmberContainer,
    onSecondaryContainer = OnStudioAmberContainer,
    tertiary = SlateBlueAccent,
    onTertiary = OnSlateBlue,
    tertiaryContainer = SlateBlueContainer,
    onTertiaryContainer = OnSlateBlueContainer,
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceContainer,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = ErrorDark,
    onError = Color(0xFF3E0505),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFDAD6),
  )

private val SonoraLightColorScheme =
  lightColorScheme(
    primary = TealLightPrimary,
    onPrimary = Color.White,
    primaryContainer = TealLightContainer,
    onPrimaryContainer = OnTealLightContainer,
    secondary = AmberLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = AmberLightContainer,
    onSecondaryContainer = OnAmberLightContainer,
    tertiary = BlueLightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = BlueLightContainer,
    onTertiaryContainer = OnBlueLightContainer,
    background = PorcelainBg,
    onBackground = PorcelainTextPrimary,
    surface = PorcelainSurface,
    onSurface = PorcelainTextPrimary,
    surfaceVariant = PorcelainSurfaceContainer,
    onSurfaceVariant = PorcelainTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PorcelainSurface,
    surfaceContainer = PorcelainSurfaceContainer,
    surfaceContainerHigh = PorcelainSurfaceHigh,
    surfaceContainerHighest = PorcelainSurfaceHighest,
    outline = PorcelainOutline,
    outlineVariant = PorcelainOutlineVariant,
    error = ErrorLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF410E0B),
  )

@Composable
fun SonoraTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val darkTheme =
    when (themeMode) {
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
    }

  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> SonoraDarkColorScheme
      else -> SonoraLightColorScheme
    }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !darkTheme
      controller.isAppearanceLightNavigationBars = !darkTheme
    }
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = SonoraTypography,
    shapes = SonoraShapes,
    content = content,
  )
}
