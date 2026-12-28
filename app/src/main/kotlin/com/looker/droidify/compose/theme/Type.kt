package com.looker.droidify.compose.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.looker.droidify.R

private val baseline = Typography()

private val nunito = FontFamily(
    Font(R.font.nunito_regular, FontWeight.Normal),
    Font(R.font.nunito_medium, FontWeight.Medium),
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold),
)

private fun TextStyle.nunito(weight: FontWeight) = copy(fontFamily = nunito, fontWeight = weight)

val Typography = Typography(
    displayLarge = baseline.displayLarge.nunito(FontWeight.SemiBold),
    displayMedium = baseline.displayMedium.nunito(FontWeight.SemiBold),
    displaySmall = baseline.displaySmall.nunito(FontWeight.SemiBold),
    headlineLarge = baseline.headlineLarge.nunito(FontWeight.SemiBold),
    headlineMedium = baseline.headlineMedium.nunito(FontWeight.SemiBold),
    headlineSmall = baseline.headlineSmall.nunito(FontWeight.SemiBold),
    titleLarge = baseline.titleLarge.nunito(FontWeight.SemiBold),
    titleMedium = baseline.titleMedium.nunito(FontWeight.SemiBold),
    titleSmall = baseline.titleSmall.nunito(FontWeight.SemiBold),
    bodyLarge = baseline.bodyLarge.nunito(FontWeight.Normal),
    bodyMedium = baseline.bodyMedium.nunito(FontWeight.Normal),
    bodySmall = baseline.bodySmall.nunito(FontWeight.Normal),
    labelLarge = baseline.labelLarge.nunito(FontWeight.SemiBold),
    labelMedium = baseline.labelMedium.nunito(FontWeight.Medium),
    labelSmall = baseline.labelSmall.nunito(FontWeight.Medium),
)

// Settings titles retain the body scale and tracking of the original rows.
internal val settingTitle = baseline.bodyLarge.nunito(FontWeight.SemiBold)
