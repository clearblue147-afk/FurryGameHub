package com.inkshelf.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** 与主软件一致的薄荷色系；Compose 页面从这里取色，不再复制一套 hex。 */
data class InkColors(
    val dark: Boolean,
    val bg: Int,
    val surface: Int,
    val surfaceAlt: Int,
    val text: Int,
    val textSub: Int,
    val primary: Int,
    val onPrimary: Int,
    val divider: Int,
    val danger: Int
)

val LocalInkColors = staticCompositionLocalOf<InkColors> {
    error("InkColors 未提供，请在外层包 InkTheme")
}

private val LightInk = InkColors(
    dark = false, bg = 0xFFF2FBF8.toInt(), surface = 0xFFFFFFFF.toInt(), surfaceAlt = 0xFFE4F6F0.toInt(),
    text = 0xFF0B1A16.toInt(), textSub = 0xFF5A6B66.toInt(), primary = 0xFF16B98C.toInt(),
    onPrimary = 0xFFFFFFFF.toInt(), divider = 0xFFD3EAE3.toInt(), danger = 0xFFC0392B.toInt()
)

private val DarkInk = InkColors(
    dark = true, bg = 0xFF0F1614.toInt(), surface = 0xFF18211E.toInt(), surfaceAlt = 0xFF1F2B27.toInt(),
    text = 0xFFFFFFFF.toInt(), textSub = 0xFFB3C9C1.toInt(), primary = 0xFF57DFB8.toInt(),
    onPrimary = 0xFF06201A.toInt(), divider = 0xFF2A3733.toInt(), danger = 0xFFFF6B6B.toInt()
)

@Composable
fun InkTheme(dark: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkInk else LightInk
    val scheme = if (dark) darkColorScheme(
        primary = Color(c.primary), onPrimary = Color(c.onPrimary), background = Color(c.bg),
        surface = Color(c.surface), onBackground = Color(c.text), onSurface = Color(c.text),
        error = Color(c.danger)
    ) else lightColorScheme(
        primary = Color(c.primary), onPrimary = Color(c.onPrimary), background = Color(c.bg),
        surface = Color(c.surface), onBackground = Color(c.text), onSurface = Color(c.text),
        error = Color(c.danger)
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalInkColors provides c) {
            Box(Modifier.fillMaxSize().background(Color(c.bg))) { content() }
        }
    }
}
