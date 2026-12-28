package com.makise.streamtie.ui.theme

import androidx.compose.material.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.makise.streamtie.core.FontChoice

val Typography = typographyFor(FontChoice.SYSTEM)

/** 字体族跟随「界面设计」设置；字号缩放由 LocalDensity.fontScale 统一作用于所有 sp 文本。 */
fun typographyFor(choice: FontChoice): Typography {
    val family = when (choice) {
        FontChoice.SYSTEM -> FontFamily.Default
        FontChoice.SANS -> FontFamily.SansSerif
        FontChoice.SERIF -> FontFamily.Serif
        FontChoice.MONO -> FontFamily.Monospace
    }
    return Typography(
        body1 = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 16.sp),
        body2 = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 14.sp),
        subtitle1 = TextStyle(fontFamily = family, fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 0.15.sp),
        subtitle2 = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 14.sp),
        button = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 0.15.sp),
        caption = TextStyle(fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 12.sp),
    )
}
