package com.example.gemini_travel

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object JapaneseColor {
    // 傳統日系配色
    val Background = Color(0xFFFDFCF8) // 生成色 (Ecru/Warm White)
    val Surface = Color(0xFFFFFFFF)    // 胡粉 (White)
    val SurfaceVariant = Color(0xFFF4F4F0) // 灰白

    // 紺色 (Navy Blue) - 穩重的主色
    val Primary = Color(0xFF2F4F4F)
    val PrimaryLight = Color(0xFF88A0A8)

    // 撫子色 (Pink) - 點綴色
    val Accent = Color(0xFFDB7093)

    val TextPrimary = Color(0xFF2B2B2B) // 墨色
    val TextSecondary = Color(0xFF696969) // 錫色
    val Divider = Color(0xFFE0E0E0)

    val ChartColors = listOf(
        Color(0xFFE57373), Color(0xFF64B5F6), Color(0xFFFFD54F),
        Color(0xFF4DB6AC), Color(0xFF9575CD), Color(0xFFA1887F)
    )
}

@Composable
fun TravelMateTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = JapaneseColor.Primary,
            onPrimary = Color.White,
            secondary = JapaneseColor.Accent,
            onSecondary = Color.White,
            background = JapaneseColor.Background,
            surface = JapaneseColor.Surface,
            onSurface = JapaneseColor.TextPrimary,
            surfaceVariant = JapaneseColor.SurfaceVariant,
            outline = JapaneseColor.PrimaryLight
        ),
        content = content
    )
}