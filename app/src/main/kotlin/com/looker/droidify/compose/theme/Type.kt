package com.looker.droidify.compose.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.looker.droidify.R

private val baseline = Typography()

/** Roboto Flex, width 118 and weight 800, as the View titles (res/font/roboto_flex_title.ttf). */
private val titleFontFamily = FontFamily(Font(R.font.roboto_flex_title, FontWeight.ExtraBold))

private fun TextStyle.title() = copy(fontFamily = titleFontFamily, fontWeight = FontWeight.ExtraBold)

val Typography = Typography(
    displayLarge = baseline.displayLarge.title(),
    displayMedium = baseline.displayMedium.title(),
    displaySmall = baseline.displaySmall.title(),
    headlineLarge = baseline.headlineLarge.title(),
    headlineMedium = baseline.headlineMedium.title(),
    headlineSmall = baseline.headlineSmall,
    titleLarge = baseline.titleLarge.title(),
    titleMedium = baseline.titleMedium,
    titleSmall = baseline.titleSmall,
    bodyLarge = baseline.bodyLarge,
    bodyMedium = baseline.bodyMedium,
    bodySmall = baseline.bodySmall,
    labelLarge = baseline.labelLarge,
    labelMedium = baseline.labelMedium,
    labelSmall = baseline.labelSmall,
)
