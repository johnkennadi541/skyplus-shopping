package com.skyplus.shopping.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * SKYPLUS brand palette. This file is the only place in the app where a hex
 * colour may appear; every screen reads colours from MaterialTheme.
 */
internal val SkyIndigo = Color(0xFF1E3A8A)        // primary
internal val SkyTeal = Color(0xFF0D9488)          // secondary
internal val SkyYellow = Color(0xFFFACC15)        // accent only
internal val SkyAmberInk = Color(0xFF854D0E)      // accent text on light surfaces

internal val SkyBackgroundLight = Color(0xFFF8FAFC)
internal val SkySurfaceLight = Color(0xFFFFFFFF)
internal val SkyInkLight = Color(0xFF0F172A)
internal val SkyMutedLight = Color(0xFF64748B)
internal val SkyOutlineLight = Color(0xFFCBD5E1)
internal val SkySurfaceVariantLight = Color(0xFFE2E8F0)

internal val SkyBackgroundDark = Color(0xFF0B1120)
internal val SkySurfaceDark = Color(0xFF1E293B)
internal val SkyInkDark = Color(0xFFF8FAFC)
internal val SkyMutedDark = Color(0xFF94A3B8)
internal val SkyOutlineDark = Color(0xFF334155)

/**
 * Positive green for the light theme - "money saved", "under budget".
 *
 * It started at `#16A34A`, which measured 3.30:1 on white and 3.15:1 on the page: below the 4.5:1
 * floor, for text a user is meant to read. Darkened two steps to `#15803D`, measured against every
 * light surface in the app:
 *   on surface    #FFFFFF ...... 5.02:1
 *   on background #F8FAFC ...... 4.79:1
 *   on raised     #FFFFFF ...... 5.02:1
 * Worst case 4.79:1. Unlike the dark green it also works as a container with white text (5.02:1), so
 * a positive chip is safe either way round.
 */
internal val SkyPositive = Color(0xFF15803D)

/**
 * Positive green for the dark theme.
 *
 * [SkyPositive] is a dark green. It is currently **not wired into either colour scheme and is used
 * by no screen**, so nothing renders it today - but it is the colour the "money saved / under
 * budget" figures will use, and it did not clear the floor on a dark surface:
 *   on background #0B1120 ...... 5.71:1  (passes)
 *   on surface    #1E293B ...... 4.44:1  (fails)
 *   on raised     #243043 ...... 4.04:1  (fails)
 *
 * This is the green-400 step, chosen to sit at the same perceived weight as [SkyNegativeDark]'s
 * red-400, so the two status colours read as a pair rather than one shouting louder than the other:
 *   on background #0B1120 ...... 10.81:1
 *   on surface    #1E293B ....... 8.40:1
 *   on raised     #243043 ....... 7.63:1
 * Worst case 7.63:1. Used as a container it takes dark ink, not white: white on it is 1.74:1 while
 * `SkyInkLight` is 10.25:1.
 */
internal val SkyPositiveDark = Color(0xFF4ADE80)
internal val SkyNegative = Color(0xFFDC2626)      // money over budget, light theme

/**
 * Error red for the dark theme.
 *
 * [SkyNegative] is a dark red. On the light background it is fine - 4.83:1 on white, 4.62:1 on the
 * page - but on a dark surface it disappears: 3.03:1 on `surface`, 2.75:1 on `raised`, 3.90:1 on
 * `background`. Every one of those is below the 4.5:1 WCAG AA floor for normal text, and `error` is
 * used as *text* in thirteen places (form errors, the sign-out button, the over-budget figure), so
 * the failure was visible, not theoretical.
 *
 * This is the same red, two steps lighter. Measured against every dark surface in the app:
 *   on background #0B1120 ...... 6.81:1
 *   on surface    #1E293B ...... 5.29:1
 *   on raised     #243043 ...... 4.81:1
 * Worst case 4.81:1, which clears the floor with margin on all three.
 *
 * The light theme keeps [SkyNegative] unchanged; nothing about light-mode rendering moves.
 */
internal val SkyNegativeDark = Color(0xFFF87171)

/*
 * ---- The surface ladder (Gamma UI, Phase 1) ------------------------------------------------
 *
 * Depth in this app comes from surface tint, not from borders and not from shadows: a 1 dp
 * outline is exactly what the borderless direction forbids, and a shadow renders differently on
 * every OEM skin. So there are three steps, and nothing else:
 *
 *     background  ->  the page
 *     surface     ->  a bubble that holds content
 *     raised      ->  a bubble that floats over content (field, sheet, dialog)
 *
 * `raised` is a step above `surface` in both themes. In light it happens to equal `surface`
 * because the page (#F8FAFC) already sits one step below white; the token exists so a component
 * can be written once for both themes instead of branching on the theme itself.
 *
 * Measured contrast (WCAG 2.1, computed from these hex values):
 *   SkyInkLight #0F172A on raised #FFFFFF ......... 17.85:1
 *   SkyMutedLight #64748B on raised #FFFFFF .......  4.76:1
 *   SkyInkDark #F8FAFC on raised #243043 .......... 12.71:1
 *   SkyMutedDark #94A3B8 on raised #243043 ........  5.19:1
 * All four clear 4.5:1 for body text.
 */
internal val SkySurfaceRaisedLight = Color(0xFFFFFFFF)
internal val SkySurfaceRaisedDark = Color(0xFF243043)

/*
 * A focus ring, and only a focus ring. Nothing in the app draws a border at rest; a field that is
 * being edited draws this one instead, so the border still carries information rather than
 * decoration.
 *
 *   SkyOutlineFocusLight #1E3A8A on #FFFFFF ..... 10.36:1
 *   SkyOutlineFocusDark  #93C5FD on #0B1120 ..... 10.44:1
 */
internal val SkyOutlineFocusLight = Color(0xFF1E3A8A)
internal val SkyOutlineFocusDark = Color(0xFF93C5FD)

/*
 * Known limitation, recorded here rather than fixed in a foundations phase:
 * SkyIndigo #1E3A8A as a *foreground* on the dark surface #1E293B measures 1.41:1, which is
 * unreadable. The dark scheme is still safe because primary is only used as a container with
 * onPrimary = White (10.36:1). Any future screen that wants indigo text on a dark surface must
 * use a lighter tint instead. Changing the dark scheme is a visual change and is out of scope.
 */
