package com.wearbrowser.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 21st.dev の Modern Minimal（ライト）と Indigo Dark（ダーク）をベースにした拡張カラー定義。
 */
@Immutable
data class WearBrowserExtendedColors(
    val border: Color,
    val mutedSurface: Color,
    val mutedForeground: Color,
    val success: Color,
    val successContainer: Color,
    val successBorder: Color,
    val warning: Color,
    val warningContainer: Color,
    val warningBorder: Color,
    val consoleBg: Color,
    val consoleText: Color
)

private val LightExtendedColors = WearBrowserExtendedColors(
    border = Color(0xFFE2E8F0),
    mutedSurface = Color(0xFFF1F5F9),
    mutedForeground = Color(0xFF64748B),
    success = Color(0xFF10B981),
    successContainer = Color(0xFFECFDF5),
    successBorder = Color(0xFFA7F3D0),
    warning = Color(0xFFF59E0B),
    warningContainer = Color(0xFFFFFBEB),
    warningBorder = Color(0xFFFDE68A),
    consoleBg = Color(0xFF0F172A),
    consoleText = Color(0xFF38BDF8)
)

private val DarkExtendedColors = WearBrowserExtendedColors(
    border = Color(0xFF27272A),
    mutedSurface = Color(0xFF18181B),
    mutedForeground = Color(0xFFA1A1AA),
    success = Color(0xFF10B981),
    successContainer = Color(0xFF052E1F),
    successBorder = Color(0xFF065F46),
    warning = Color(0xFFF59E0B),
    warningContainer = Color(0xFF2B1B05),
    warningBorder = Color(0xFF78350F),
    consoleBg = Color(0xFF050508),
    consoleText = Color(0xFF38BDF8)
)

val LocalWearBrowserColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF06B6D4),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFFE2E8F0),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFBFDBFE),
    secondary = Color(0xFF06B6D4),
    onSecondary = Color(0xFF083344),
    background = Color(0xFF09090B),
    onBackground = Color(0xFFF4F4F5),
    surface = Color(0xFF121216),
    onSurface = Color(0xFFF4F4F5),
    surfaceVariant = Color(0xFF18181B),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF27272A),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF)
)

private val WearBrowserTypography = Typography(
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium
    )
)

/**
 * 拡張カラーへのアクセス用オブジェクト。
 */
object WearBrowserTheme {
    val extendedColors: WearBrowserExtendedColors
        @Composable
        get() = LocalWearBrowserColors.current
}

/**
 * WearBrowser スマホコンパニオンアプリ用テーマ。
 */
@Composable
fun WearBrowserTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalWearBrowserColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WearBrowserTypography,
            content = content
        )
    }
}
