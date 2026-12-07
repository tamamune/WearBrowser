package com.wearbrowser.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme

/**
 * 21st.dev の Indigo Dark / Modern Minimal Dark を OLED 円形画面に最適化したカラーパレット。
 */
object WearPalette {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF141418)
    val SurfaceElevated = Color(0xFF1E1E24)
    val Border = Color(0xFF2C2C34)
    val Primary = Color(0xFF3B82F6)
    val PrimaryLight = Color(0xFF60A5FA)
    val Accent = Color(0xFF06B6D4)
    val Destructive = Color(0xFFEF4444)
    val DestructiveSurface = Color(0xFF2B1114)
    val OnSurface = Color(0xFFF4F4F5)
    val Muted = Color(0xFFA1A1AA)
}

private val WearColorPalette = Colors(
    primary = WearPalette.Primary,
    primaryVariant = WearPalette.PrimaryLight,
    secondary = WearPalette.Accent,
    secondaryVariant = WearPalette.Accent,
    background = WearPalette.Background,
    surface = WearPalette.Surface,
    error = WearPalette.Destructive,
    onPrimary = Color.White,
    onSecondary = Color.Black,
    onBackground = WearPalette.OnSurface,
    onSurface = WearPalette.OnSurface,
    onSurfaceVariant = WearPalette.Muted,
    onError = Color.White
)

/**
 * WearBrowser Watch アプリ用テーマ。
 */
@Composable
fun WearBrowserTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colors = WearColorPalette,
        content = content
    )
}
