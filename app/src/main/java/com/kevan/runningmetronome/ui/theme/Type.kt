package com.kevan.runningmetronome.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Base = Typography()

val Typography = Typography(
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = Base.labelMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 1.sp),
)

/** Big tabular numerals for the tempo readout. */
val TempoNumber = TextStyle(
    fontSize = 76.sp,
    lineHeight = 76.sp,
    fontWeight = FontWeight.Black,
    letterSpacing = (-2).sp,
    fontFeatureSettings = "tnum",
)
