package com.skyplus.shopping.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * SKYPLUS brand palette — approved 11 December 2026 (Decision 1).
 *
 * Deep Navy, Soft Ivory, Sage Green and Champagne. Midnight Sapphire is not part of this product
 * and must not be reintroduced. This file is the only place in the app where a hex colour may
 * appear; every screen reads colours from MaterialTheme.
 *
 * Every ratio written in a comment below was computed with the WCAG 2.2 formula on the actual
 * values, not estimated by eye, and the full table is in the audit document (section 7).
 */

// ---------------------------------------------------------------------------------------------
// Light theme roles
// ---------------------------------------------------------------------------------------------

/** The brand ink and the light theme's primary. 13.66:1 on [BrandSoftIvory], 14.55:1 on white. */
internal val BrandDeepNavy = Color(0xFF172B3A)

/** The page behind everything in the light theme. */
internal val BrandSoftIvory = Color(0xFFF7F8F6)

/** The brand's calm accent: bubble fills, selected pills, quiet containers. Navy on it is 9.45:1. */
internal val BrandSage = Color(0xFFB7D8C5)

/** The brand's highlight: badges, progress, one important thing per screen. Navy on it is 8.02:1. */
internal val BrandChampagne = Color(0xFFE8B968)

internal val BrandWhite = Color(0xFFFFFFFF)

/**
 * Secondary accent that carries text. 4.94:1 on white, so it is readable as a label.
 *
 * A mid tone was not chosen: the previous teal measured 3.74:1 on white, which is why this is
 * darker. It is deliberately not [BrandSage] — Sage on white is 1.53:1 and cannot carry text.
 */
internal val BrandSageInk = Color(0xFF4A7A62)

/** Secondary text, captions and hints. 5.17:1 on Soft Ivory. Replaces the brief's #687780 (4.34:1). */
internal val BrandInkSecondary = Color(0xFF5C6B74)

/** A pale champagne wash for a container that must stay quiet. Navy on it is 12.71:1. */
internal val BrandChampagneTint = Color(0xFFF7EFDC)

/** Quiet fills: chips, OTP boxes, progress tracks. Secondary ink on it is 4.64:1. */
internal val BrandSurfaceVariant = Color(0xFFE6EDEA)

/** Control boundaries and focus rings. 3.14:1 on Soft Ivory, 3.35:1 on white. */
internal val BrandOutline = Color(0xFF7E8F99)

/** Decorative hairlines and dividers only. Never a control boundary: 1.30:1 on white. */
internal val BrandHairline = Color(0xFFDDE3DF)

/** Over budget and destructive actions. 4.83:1 on white, 4.53:1 on Soft Ivory. */
internal val BrandError = Color(0xFFDC2626)

internal val BrandErrorContainer = Color(0xFFFBE9E9)

/** 8.56:1 on [BrandErrorContainer]. */
internal val BrandOnErrorContainer = Color(0xFF7F1D1D)

// ---------------------------------------------------------------------------------------------
// Dark theme roles
//
// Derived from the same four brand colours. Deep Navy becomes the surface family and the light
// tones become the ink, because a dark navy used as ink on a dark navy page is unreadable — the
// previous dark scheme did exactly that at 1.82:1.
// ---------------------------------------------------------------------------------------------

/** The page behind everything in the dark theme. */
internal val DarkBackground = Color(0xFF0E1A24)

/** Cards, sheets and the chat canvas. */
internal val DarkSurface = Color(0xFF172B3A)

/** A surface that floats above [DarkSurface]: a bubble, a raised card, a sheet. */
internal val DarkSurfaceElevated = Color(0xFF1E3644)

/** A quieter container on a dark surface. Light ink on it is 7.75:1. */
internal val DarkSurfaceContainer = Color(0xFF2E5162)

/** Dark theme body text. 16.05:1 on [DarkBackground], 13.26:1 on [DarkSurface]. */
internal val DarkOnBackground = Color(0xFFF2F5F3)

/** Dark theme secondary text. 8.31:1 on [DarkBackground], 6.86:1 on [DarkSurface]. */
internal val DarkOnSurfaceVariant = Color(0xFFA8B4BA)

/** Dark theme control boundaries. 4.00:1 on [DarkSurface], 4.85:1 on [DarkBackground]. */
internal val DarkOutline = Color(0xFF6E8A9C)

/** Dark theme decorative hairlines only. */
internal val DarkHairline = Color(0xFF2E4A5C)

/** Dark theme error text, lightened so it can be read on navy. 7.37:1 on [DarkSurface]. */
internal val DarkError = Color(0xFFF0A5A5)

internal val DarkErrorContainer = Color(0xFF3A2226)

/** 9.64:1 on [DarkErrorContainer]. */
internal val DarkOnErrorContainer = Color(0xFFF7C6C6)

// ---------------------------------------------------------------------------------------------
// Money semantics
// ---------------------------------------------------------------------------------------------

/** Money saved or under budget. Unchanged from the previous palette. */
internal val SkyPositive = Color(0xFF16A34A)

/** Money over budget. The brand error is the same red the app already used. */
internal val SkyNegative = BrandError

// ---------------------------------------------------------------------------------------------
// Legacy aliases — compatibility only
//
// Nothing outside ui/theme referenced these, but they are kept so that no reference anywhere in
// the project breaks, as the Phase 1 scope requires. They now resolve to brand colours, so a
// forgotten reference renders the new identity instead of the old indigo one.
//
// They are dead weight and should be deleted in Phase 7 once every screen reads MaterialTheme.
// ---------------------------------------------------------------------------------------------

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyIndigo = BrandDeepNavy

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyTeal = BrandSageInk

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyYellow = BrandChampagne

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyAmberInk = BrandOnErrorContainer

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyBackgroundLight = BrandSoftIvory

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkySurfaceLight = BrandWhite

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyInkLight = BrandDeepNavy

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyMutedLight = BrandInkSecondary

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyOutlineLight = BrandOutline

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkySurfaceVariantLight = BrandSurfaceVariant

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyBackgroundDark = DarkBackground

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkySurfaceDark = DarkSurface

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyInkDark = DarkOnBackground

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyMutedDark = DarkOnSurfaceVariant

@Deprecated("Read the colour from MaterialTheme. Kept only so old references still compile.")
internal val SkyOutlineDark = DarkHairline
