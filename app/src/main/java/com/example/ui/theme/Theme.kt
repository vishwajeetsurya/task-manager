package com.example.ui.theme

import android.app.Activity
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

private val UdayaLightColorScheme = lightColorScheme(
    primary = UdayaPrimary,
    onPrimary = UdayaOnPrimary,
    primaryContainer = UdayaPrimaryContainerLight,
    onPrimaryContainer = UdayaOnPrimaryContainerLight,
    secondary = UdayaSecondary,
    onSecondary = UdayaOnSecondary,
    secondaryContainer = UdayaSecondaryContainerLight,
    onSecondaryContainer = UdayaOnSecondaryContainerLight,
    tertiary = UdayaTertiaryLight,
    onTertiary = UdayaOnTertiaryLight,
    tertiaryContainer = UdayaTertiaryContainerLight,
    onTertiaryContainer = UdayaOnTertiaryContainerLight,
    background = UdayaBgLight,
    onBackground = UdayaOnBgLight,
    surface = UdayaSurfaceLight,
    onSurface = UdayaOnBgLight,
    surfaceVariant = UdayaSurfaceVariantLight,
    onSurfaceVariant = UdayaOnSurfaceVariantLight,
    surfaceContainerLowest = UdayaSurfaceLight,
    surfaceContainerLow = UdayaSurfaceLowLight,
    surfaceContainer = UdayaSurfaceVariantLight,
    surfaceContainerHigh = UdayaSurfaceHighLight,
    surfaceContainerHighest = UdayaOutlineVariantLight,
    outline = UdayaOutlineLight,
    outlineVariant = UdayaOutlineVariantLight,
    error = UdayaErrorLight,
    onError = UdayaOnErrorLight,
    errorContainer = UdayaErrorContainerLight,
    onErrorContainer = UdayaOnErrorContainerLight
)

private val UdayaDarkColorScheme = darkColorScheme(
    primary = UdayaPrimaryDark,
    onPrimary = UdayaOnPrimaryDark,
    primaryContainer = UdayaPrimaryContainerDark,
    onPrimaryContainer = UdayaOnPrimaryContainerDark,
    secondary = UdayaSecondary,
    onSecondary = UdayaOnSecondary,
    secondaryContainer = UdayaSecondaryContainerDark,
    onSecondaryContainer = UdayaOnSecondaryContainerDark,
    tertiary = UdayaTertiaryDark,
    onTertiary = UdayaOnTertiaryDark,
    tertiaryContainer = UdayaTertiaryContainerDark,
    onTertiaryContainer = UdayaOnTertiaryContainerDark,
    background = UdayaBgDark,
    onBackground = UdayaOnBgDark,
    surface = UdayaSurfaceDark,
    onSurface = UdayaOnBgDark,
    surfaceVariant = UdayaSurfaceVariantDark,
    onSurfaceVariant = UdayaOnSurfaceVariantDark,
    surfaceContainerLowest = UdayaBgDark,
    surfaceContainerLow = UdayaSurfaceLowDark,
    surfaceContainer = UdayaSurfaceDark,
    surfaceContainerHigh = UdayaSurfaceVariantDark,
    surfaceContainerHighest = UdayaSurfaceHighDark,
    outline = UdayaOutlineDark,
    outlineVariant = UdayaOutlineVariantDark,
    error = UdayaErrorDark,
    onError = UdayaOnErrorDark,
    errorContainer = UdayaErrorContainerDark,
    onErrorContainer = UdayaOnErrorContainerDark
)

val UdayaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

object UdayaThemeExtras {
    val colors: UdayaExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalUdayaExtendedColors.current
}

@Composable
fun UdayaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    isDevanagariLocale: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> UdayaDarkColorScheme
        else -> UdayaLightColorScheme
    }

    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalUdayaExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = createUdayaTypography(isDevanagariLocale),
            shapes = UdayaShapes,
            content = content
        )
    }
}
