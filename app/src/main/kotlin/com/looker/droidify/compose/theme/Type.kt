package com.looker.droidify.compose.theme

import android.content.Context
import android.content.res.TypedArray
import android.graphics.Typeface
import android.util.TypedValue
import androidx.annotation.StyleRes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.res.use
import com.looker.droidify.R

// Read the original sp value so Compose applies the user's font scale exactly once.
private fun TypedArray.readSp(index: Int) =
    TypedValue.complexToFloat(requireNotNull(peekValue(index)).data).sp

private fun Context.appearance(@StyleRes style: Int): TextStyle =
    obtainStyledAttributes(style, R.styleable.OpenStoreType).use { attrs ->
        val styleFlags = attrs.getInt(R.styleable.OpenStoreType_android_textStyle, 0)
        val fallback = if (styleFlags and Typeface.BOLD != 0) FontWeight.Bold else FontWeight.Normal
        TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = attrs.readSp(R.styleable.OpenStoreType_android_textSize),
            lineHeight = attrs.readSp(R.styleable.OpenStoreType_lineHeight),
            letterSpacing = attrs.getFloat(R.styleable.OpenStoreType_android_letterSpacing, 0f).em,
            fontWeight = FontWeight(
                attrs.getInt(R.styleable.OpenStoreType_android_textFontWeight, fallback.weight),
            ),
        )
    }

internal fun Context.openStoreTypography(): Typography {
    val screen = appearance(R.style.TextAppearance_OpenStore_ScreenTitle)
    val toolbar = appearance(R.style.TextAppearance_OpenStore_ToolbarTitle)
    val section = appearance(R.style.TextAppearance_OpenStore_Section)
    val name = appearance(R.style.TextAppearance_OpenStore_Name)
    val caption = appearance(R.style.TextAppearance_OpenStore_Caption)
    return Typography(
        displayLarge = screen,
        displayMedium = screen,
        displaySmall = screen,
        headlineLarge = screen,
        headlineMedium = toolbar,
        headlineSmall = section,
        titleLarge = section,
        titleMedium = name,
        titleSmall = name,
        bodyLarge = appearance(R.style.TextAppearance_OpenStore_Body),
        bodyMedium = appearance(R.style.TextAppearance_OpenStore_Secondary),
        bodySmall = caption,
        labelLarge = appearance(R.style.TextAppearance_OpenStore_Button),
        labelMedium = caption,
        labelSmall = caption,
    )
}
