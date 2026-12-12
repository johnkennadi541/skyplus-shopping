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

/**
 * The type scale.
 *
 * [displayMedium] is new in Phase 1: it exists for the single number a screen is about — the budget
 * on the list screen, the spend on the summary, the balance in the ledger. Everything else is
 * unchanged, so no existing style name moves.
 *
 * Nothing is smaller than 11 sp. At 200% font scale a fixed-width container is what clips text, not
 * the type scale, so the containers (chat bubble width in particular) are the thing to check in a
 * later phase.
 */
val SkyTypography = Typography(
    displayMedium = skyStyle(FontWeight.SemiBold, 34, 42),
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
