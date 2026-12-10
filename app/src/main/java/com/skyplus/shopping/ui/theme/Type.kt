package com.skyplus.shopping.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.skyplus.shopping.R

/**
 * Brand font is Poppins. Poppins carries no Tamil glyphs, so Tamil text falls
 * back to the system font (Noto Sans Tamil on Android), which is what we want.
 */
val SkyFontFamily = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold)
)

private fun skyStyle(weight: FontWeight, sizeSp: Int, lineHeightSp: Int) = TextStyle(
    fontFamily = SkyFontFamily,
    fontWeight = weight,
    fontSize = sizeSp.sp,
    lineHeight = lineHeightSp.sp
)

val SkyTypography = Typography(
    headlineMedium = skyStyle(FontWeight.SemiBold, 28, 36),
    headlineSmall = skyStyle(FontWeight.SemiBold, 24, 32),
    titleLarge = skyStyle(FontWeight.SemiBold, 20, 28),
    titleMedium = skyStyle(FontWeight.Medium, 16, 24),
    titleSmall = skyStyle(FontWeight.Medium, 14, 20),
    bodyLarge = skyStyle(FontWeight.Normal, 16, 24),
    bodyMedium = skyStyle(FontWeight.Normal, 14, 22),
    bodySmall = skyStyle(FontWeight.Normal, 12, 18),
    labelLarge = skyStyle(FontWeight.Medium, 14, 20),
    labelMedium = skyStyle(FontWeight.Medium, 12, 16),
    labelSmall = skyStyle(FontWeight.Normal, 11, 16)
)

/**
 * Tabular figures, for anything that changes while the user is looking at it.
 *
 * Proportional digits change width as they change value, so a total that ticks from 11 to 18 makes
 * the row beside it jump. `tnum` asks the font for fixed-width digits, which stops the jump without
 * changing a single style in the scale above.
 *
 * This is a fragment, not a style: merge it onto whatever style the row already uses, so a money
 * row keeps its weight and size and only gains the figure fix.
 *
 *     style = MaterialTheme.typography.titleLarge.merge(SkyTabularNumbers)
 *
 * Poppins carries the `tnum` feature, so this needs no new font. If a fallback font is used (Tamil
 * text falls back to Noto Sans Tamil) the feature is simply ignored and the text still renders.
 */
val SkyTabularNumbers = TextStyle(fontFeatureSettings = "tnum")
