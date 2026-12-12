package com.skyplus.shopping.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/**
 * The chat palette — approved by Decision 2 on 11 December 2026.
 *
 * WhatsApp's colours are gone. Chat keeps a dark canvas, because a chat is read for minutes at a
 * time and photos look like photos on it, but the canvas and the bubbles are now brand colours:
 * Deep Navy underneath, Sage for what you sent, a lighter navy for what arrived.
 *
 * Every object and property name that existed before is still here, with the same meaning, so no
 * call site had to change. What changed is the value behind each name.
 *
 * Every ratio below was computed with the WCAG 2.2 formula on these exact values, not estimated.
 */
object ChatColors {

    /** The page behind the messages. Deep Navy, the same navy the rest of the app is built on. */
    val Canvas = Color(0xFF172B3A)

    /**
     * Bubbles from other people.
     *
     * A lighter navy, because two navy surfaces have to be told apart by tone and by the highlight
     * edge: at 1.85:1 against the canvas the fill alone is only just visible, which is why
     * [BubbleHighlight] and [BubbleShadowElevation] exist.
     */
    val Incoming = Color(0xFF31566B)

    /** This phone's bubbles. Sage, with Deep Navy text on top: 9.45:1. */
    val Outgoing = Color(0xFFB7D8C5)

    /** Text on the canvas itself: 13.26:1. */
    val OnCanvas = Color(0xFFF2F5F3)

    /** Text inside an incoming bubble: white on #31566B, 7.85:1. */
    val OnIncoming = Color(0xFFFFFFFF)

    /** Text inside an outgoing bubble: Deep Navy on Sage, 9.45:1. */
    val OnOutgoing = Color(0xFF172B3A)

    /**
     * Timestamps and secondary labels on the canvas: 6.86:1.
     *
     * This is the canvas tone. The two surfaces below need their own, because one grey cannot pass
     * on all three: [Muted] inside an incoming bubble measures 3.70:1 and fails.
     */
    val Muted = Color(0xFFA8B4BA)

    /** Timestamps inside an incoming bubble: 4.55:1 on #31566B. */
    val TimestampIncoming = Color(0xFFBCC7CC)

    /** Timestamps inside an outgoing Sage bubble: 4.90:1. */
    val TimestampOutgoing = Color(0xFF3E5A50)

    /** The composer bar. It is the canvas, so the two never seam. */
    val ComposerBar = Canvas

    /** The rounded input inside the composer. */
    val ComposerField = Color(0xFF31566B)

    /**
     * The 1 dp edge of the composer field.
     *
     * Measured: 4.00:1 against the composer bar, so the field's boundary is visible against what is
     * behind it; 2.16:1 against the field's own fill. If the boundary must read against the fill as
     * well, the value becomes #A8B4BA — one line, on request.
     */
    val ComposerFieldBorder = Color(0xFF6E8A9C)

    /** The circular action button: send, mic, record. Champagne, and only for what matters. */
    val Accent = Color(0xFFE8B968)

    /** Text and icons on [Accent]: Deep Navy, 8.02:1. */
    val OnAccent = Color(0xFF172B3A)

    /**
     * A failed send, and the recording timer.
     *
     * 7.37:1 on the canvas. On an incoming bubble it is 3.98:1, so this tone is for the canvas: a
     * failure that sits inside a bubble uses [OnIncoming] instead.
     */
    val Danger = Color(0xFFF0A5A5)

    /** The play/progress tint inside a voice bubble on the canvas or in an incoming bubble. 3.70:1. */
    val VoiceTrack = Color(0xFFA8B4BA)

    /** The same tint inside an outgoing Sage bubble: 4.90:1. */
    val VoiceTrackOnOutgoing = Color(0xFF3E5A50)

    /**
     * The one-pixel highlight along a bubble's top edge, white at 12%.
     *
     * This is what makes a borderless bubble read as a bubble. The tone difference between the
     * incoming fill and the canvas is 1.85:1; the edge is what the eye actually catches.
     */
    val BubbleHighlight: Color = SkyBubbleColor.Highlight

    /** The soft shadow under a bubble: 2 dp, never a hard drop shadow. */
    val BubbleShadowElevation: Dp = SkyElevation.Bubble
}
