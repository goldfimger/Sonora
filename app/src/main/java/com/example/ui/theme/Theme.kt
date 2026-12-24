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
    primary = GoogleBlueDark,
    onPrimary = GoogleOnBlueDark,
    primaryContainer = GoogleBlueContainerDark,
    onPrimaryContainer = GoogleOnBlueContainerDark,
    secondary = GoogleCyanDark,
    onSecondary = GoogleOnCyanDark,
    secondaryContainer = GoogleCyanContainerDark,
    onSecondaryContainer = GoogleOnCyanContainerDark,
    tertiary = GoogleGreenDark,
    onTertiary = GoogleOnGreenDark,
    tertiaryContainer = GoogleGreenContainerDark,
    onTertiaryContainer = GoogleOnGreenContainerDark,
    background = Gm3DarkBg,
    onBackground = Gm3DarkTextPrimary,
    surface = Gm3DarkBg,
    onSurface = Gm3DarkTextPrimary,
    surfaceVariant = Gm3DarkSurfaceContainer,
    onSurfaceVariant = Gm3DarkTextSecondary,
    surfaceContainerLowest = Color(0xFF0E0E0F),
    surfaceContainerLow = Gm3DarkSurfaceLow,
    surfaceContainer = Gm3DarkSurfaceContainer,
    surfaceContainerHigh = Gm3DarkSurfaceHigh,
    surfaceContainerHighest = Gm3DarkSurfaceHighest,
    outline = Gm3DarkOutline,
    outlineVariant = Gm3DarkOutlineVariant,
    error = ErrorDark,
    onError = Color(0xFF601410),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFF9DEDC),
  )

private val SonoraLightColorScheme =
  lightColorScheme(
    primary = GoogleBlueLight,
    onPrimary = Color.White,
    primaryContainer = GoogleBlueContainerLight,
    onPrimaryContainer = GoogleOnBlueContainerLight,
    secondary = GoogleCyanLight,
    onSecondary = Color.White,
    secondaryContainer = GoogleCyanContainerLight,
    onSecondaryContainer = GoogleOnCyanContainerLight,
    tertiary = GoogleGreenLight,
    onTertiary = Color.White,
    tertiaryContainer = GoogleGreenContainerLight,
    onTertiaryContainer = GoogleOnGreenContainerLight,
    background = Gm3LightBg,
    onBackground = Gm3LightTextPrimary,
    surface = Color.White,
    onSurface = Gm3LightTextPrimary,
    surfaceVariant = Gm3LightSurfaceContainer,
    onSurfaceVariant = Gm3LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Gm3LightSurfaceLow,
    surfaceContainer = Gm3LightSurfaceContainer,
    surfaceContainerHigh = Gm3LightSurfaceHigh,
    surfaceContainerHighest = Gm3LightSurfaceHighest,
    outline = Gm3LightOutline,
    outlineVariant = Gm3LightOutlineVariant,
    error = ErrorLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF410E0B),
  )

@Composable
fun SonoraTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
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
