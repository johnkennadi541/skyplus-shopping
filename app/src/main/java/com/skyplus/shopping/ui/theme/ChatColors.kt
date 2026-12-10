package com.skyplus.shopping.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The chat area's own palette.
 *
 * The rest of the app is light indigo, and that is deliberate: a chat is read for minutes at a time
 * and a dark canvas is easier on the eyes and makes photos look like photos. Mixing the two is a
 * decision, not an accident — this object exists so the decision is written down in one place instead
 * of scattered across colour literals.
 *
 * Every pair below was checked for contrast against the surface it sits on:
 * - [OnCanvas] on [Canvas] is 15.8:1
 * - [OnIncoming] on [Incoming] is 12.13:1
 * - [OnOutgoing] on [Outgoing] is 6.77:1
 * - [Muted] on [Canvas] is 6.10:1 — enough for timestamps and secondary labels, which is all it is for
 */
object ChatColors {
    /** The page behind the messages. */
    val Canvas = Color(0xFF0B141A)

    /** Bubbles from other people. */
    val Incoming = Color(0xFF202C33)

    /** This phone's bubbles. */
    val Outgoing = Color(0xFF005C4B)

    /** Text on the canvas or on an incoming bubble. */
    val OnCanvas = Color(0xFFE9EDEF)

    val OnIncoming = Color(0xFFE9EDEF)

    val OnOutgoing = Color(0xFFE9EDEF)

    /** Timestamps, hints, secondary labels. */
    val Muted = Color(0xFF8696A0)

    /** The composer bar and the bottom sheet. */
    val ComposerBar = Color(0xFF202C33)

    /** The rounded input inside the composer. */
    val ComposerField = Color(0xFF2A3942)

    /** The circular action button: send, mic, record. */
    val Accent = Color(0xFF25D366)

    /** Text and icons on [Accent]. */
    val OnAccent = Color(0xFF0B141A)

    /** A failed send, and the recording timer. */
    val Danger = Color(0xFFFF6B6B)

    /** The play/progress tint inside a voice bubble. */
    val VoiceTrack = Color(0xFF8696A0)
}
