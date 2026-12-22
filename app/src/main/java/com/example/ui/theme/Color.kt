package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand Core Tokens
val UdayaPrimary = Color(0xFF123B35)
val UdayaOnPrimary = Color(0xFFF7F5EF)
val UdayaPrimaryContainerLight = Color(0xFFD5E6E2)
val UdayaOnPrimaryContainerLight = Color(0xFF0A2420)
val UdayaPrimaryDark = Color(0xFF8CC9BD)
val UdayaOnPrimaryDark = Color(0xFF082420)
val UdayaPrimaryContainerDark = Color(0xFF1E5048)
val UdayaOnPrimaryContainerDark = Color(0xFFD5E6E2)

val UdayaSecondary = Color(0xFFF5B85B)
val UdayaOnSecondary = Color(0xFF2B1C04)
val UdayaSecondaryContainerLight = Color(0xFFFDEAC8)
val UdayaOnSecondaryContainerLight = Color(0xFF3F2A08)
val UdayaSecondaryContainerDark = Color(0xFF5A3F13)
val UdayaOnSecondaryContainerDark = Color(0xFFFDEAC8)

val UdayaSuccess = Color(0xFF16A36B)
val UdayaOnSuccess = Color(0xFFFFFFFF)
val UdayaSuccessContainerLight = Color(0xFFD5F2E5)
val UdayaOnSuccessContainerLight = Color(0xFF073B25)
val UdayaSuccessContainerDark = Color(0xFF124531)
val UdayaOnSuccessContainerDark = Color(0xFF97E8C3)

val UdayaTertiaryLight = Color(0xFF456D66)
val UdayaOnTertiaryLight = Color(0xFFFFFFFF)
val UdayaTertiaryContainerLight = Color(0xFFCDE5E0)
val UdayaOnTertiaryContainerLight = Color(0xFF102A26)

val UdayaTertiaryDark = Color(0xFF9DCAC1)
val UdayaOnTertiaryDark = Color(0xFF0F2D28)
val UdayaTertiaryContainerDark = Color(0xFF254741)
val UdayaOnTertiaryContainerDark = Color(0xFFCDE5E0)

// Neutral Surfaces
val UdayaBgLight = Color(0xFFF7F5EF)
val UdayaSurfaceLight = Color(0xFFFFFFFF)
val UdayaSurfaceLowLight = Color(0xFFFBF9F4)
val UdayaSurfaceVariantLight = Color(0xFFECE8DC)
val UdayaSurfaceHighLight = Color(0xFFE7E2D4)
val UdayaOnBgLight = Color(0xFF16211E)
val UdayaOnSurfaceVariantLight = Color(0xFF4E5B57)
val UdayaOutlineLight = Color(0xFFCEC9BC)
val UdayaOutlineVariantLight = Color(0xFFE4DFD3)

val UdayaBgDark = Color(0xFF17211F)
val UdayaSurfaceDark = Color(0xFF1D2926)
val UdayaSurfaceLowDark = Color(0xFF1B2623)
val UdayaSurfaceVariantDark = Color(0xFF253430)
val UdayaSurfaceHighDark = Color(0xFF2B3C38)
val UdayaOnBgDark = Color(0xFFECEAE2)
val UdayaOnSurfaceVariantDark = Color(0xFFA9B7B2)
val UdayaOutlineDark = Color(0xFF41544F)
val UdayaOutlineVariantDark = Color(0xFF2D3E3A)

val UdayaErrorLight = Color(0xFFBA3A32)
val UdayaOnErrorLight = Color(0xFFFFFFFF)
val UdayaErrorContainerLight = Color(0xFFFFDAD6)
val UdayaOnErrorContainerLight = Color(0xFF410002)

val UdayaErrorDark = Color(0xFFFFB4AB)
val UdayaOnErrorDark = Color(0xFF690005)
val UdayaErrorContainerDark = Color(0xFF93000A)
val UdayaOnErrorContainerDark = Color(0xFFFFDAD6)

@Immutable
data class UdayaExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val amberAccent: Color,
    val cardBorder: Color,
    val subtleSurface: Color
)

val LightExtendedColors = UdayaExtendedColors(
    success = UdayaSuccess,
    onSuccess = UdayaOnSuccess,
    successContainer = UdayaSuccessContainerLight,
    onSuccessContainer = UdayaOnSuccessContainerLight,
    amberAccent = UdayaSecondary,
    cardBorder = UdayaOutlineVariantLight,
    subtleSurface = UdayaSurfaceLowLight
)

val DarkExtendedColors = UdayaExtendedColors(
    success = UdayaSuccess,
    onSuccess = UdayaOnSuccess,
    successContainer = UdayaSuccessContainerDark,
    onSuccessContainer = UdayaOnSuccessContainerDark,
    amberAccent = UdayaSecondary,
    cardBorder = UdayaOutlineVariantDark,
    subtleSurface = UdayaSurfaceLowDark
)

val LocalUdayaExtendedColors = staticCompositionLocalOf { LightExtendedColors }
