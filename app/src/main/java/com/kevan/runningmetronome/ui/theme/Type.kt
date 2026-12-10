package com.kevan.runningmetronome.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Base = Typography()

val Typography = Typography(
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.Medium),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = Base.labelMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 1.4.sp),
)

/** Crisp tabular numerals for the tempo readout. */
val TempoNumber = TextStyle(
    fontSize = 92.sp,
    lineHeight = 92.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-3.2).sp,
    fontFeatureSettings = "tnum",
)

/** Tabular numerals for session stats. */
val StatNumber = TextStyle(
    fontSize = 24.sp,
    lineHeight = 28.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.4).sp,
    fontFeatureSettings = "tnum",
)
