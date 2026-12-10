package com.skyplus.shopping.ui

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * Motion tokens. Short on purpose: the app is used one-handed in a supermarket
 * aisle, so an animation must never delay a tap.
 *
 * Three durations, and nothing else. A screen that wants a fourth is telling you it has not decided
 * what the motion is for.
 */
object Motion {
    /** A control acknowledging a press, or an icon swapping. */
    const val FAST = 150

    /** An in-place state change: a value updating, a row settling. */
    const val NORMAL = 220

    /**
     * Something arriving or leaving the screen: a sheet, a shared element, a navigation transition.
     *
     * [STANDARD] is the same number as [NORMAL] under the name the design brief uses. They are one
     * token with two names, not two values that can drift apart.
     */
    const val STANDARD = NORMAL

    /** The longest an animation is allowed to be. Nothing in this app needs longer. */
    const val EMPHASIZED = 300
}

/**
 * The spring used wherever a physical settle reads better than a straight line: an item landing in
 * a list, a bubble expanding to fit its content.
 *
 * ## Why the damping ratio is 0.72 and not 28
 *
 * The brief specifies a spring of stiffness 380 and damping coefficient 28. Compose has no damping
 * coefficient: `spring()` takes a **damping ratio**, which is the coefficient normalised against
 * critical damping.
 *
 *     zeta = c / (2 * sqrt(k * m))    with c = 28, k = 380, m = 1
 *          = 28 / (2 * 19.4936)
 *          = 0.7182
 *
 * 0.72 is that number. Passing 28 straight into `dampingRatio` would be a ratio twenty-eight times
 * critical damping - the animation would not move at all.
 */
object SkyMotion {

    /** Spring stiffness, from the approved specification. */
    const val SPRING_STIFFNESS = 380f

    /** Damping coefficient, from the approved specification. Not a Compose parameter. */
    const val SPRING_DAMPING_COEFFICIENT = 28f

    /** The same spring as a Compose damping ratio: 28 / (2 * sqrt(380)). */
    const val SPRING_DAMPING_RATIO = 0.72f

    /** A press-scale or badge pop. */
    const val SCALE = 180

    /** How far content rises as it fades in. Small on purpose: 8 dp reads as a settle, not a slide. */
    const val SLIDE_OFFSET_DP = 8
}

/**
 * The single reduced-motion decision, as a pure function so it can be tested without a Compose
 * runtime.
 *
 * Every duration and every animation spec in the app ends up here: when the system "remove
 * animations" setting is on, the answer is zero and the change happens instantly. State still
 * changes, feedback still happens - only the travel is removed.
 */
fun motionDurationOrZero(baseMillis: Int, animationsEnabled: Boolean): Int =
    if (animationsEnabled) baseMillis else 0

/**
 * Follows the system "remove animations" accessibility setting. When animations
 * are switched off, durations collapse to zero instead of being ignored.
 */
@Composable
fun animationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            true
        }
    }
}

@Composable
fun motionDuration(baseMillis: Int): Int = motionDurationOrZero(baseMillis, animationsEnabled())

/**
 * A tween with the app's easing, collapsed to zero when reduced motion is on.
 *
 * Pure, so the reduced-motion contract can be asserted in a JVM test rather than assumed.
 */
fun <T> skyTween(durationMillis: Int, reducedMotion: Boolean): TweenSpec<T> =
    tween(
        durationMillis = motionDurationOrZero(durationMillis, animationsEnabled = !reducedMotion),
        easing = FastOutSlowInEasing,
    )

/**
 * The spring, or a zero-length tween when reduced motion is on.
 *
 * This is what replaces Material's default spring: the default is invisible to the app's motion
 * settings, so a reduced-motion user still got a bouncy list. Here the reduced-motion branch returns
 * a tween of zero, which is not an animation at all.
 */
fun <T> skySpring(reducedMotion: Boolean): FiniteAnimationSpec<T> =
    if (reducedMotion) {
        skyTween(durationMillis = Motion.FAST, reducedMotion = true)
    } else {
        spring<T>(
            dampingRatio = SkyMotion.SPRING_DAMPING_RATIO,
            stiffness = SkyMotion.SPRING_STIFFNESS,
        )
    }

/** The spring spec for the current motion setting, remembered so it is not rebuilt every frame. */
@Composable
fun <T> rememberSkySpec(): FiniteAnimationSpec<T> {
    val enabled = animationsEnabled()
    return remember(enabled) { skySpring<T>(reducedMotion = !enabled) }
}

/**
 * The spec for `Modifier.animateContentSize()`: a row growing to fit a second line, a pill resizing.
 *
 * Replaces the bare `animateContentSize()`, whose default spring ignores the system setting.
 */
@Composable
fun skyContentSizeSpec(): FiniteAnimationSpec<IntSize> = rememberSkySpec()

/** The spec for a list item fading in or out. */
@Composable
fun skyFadeSpec(): FiniteAnimationSpec<Float> = rememberSkySpec()

/** The spec for a list item moving to a new position. */
@Composable
fun skyPlacementSpec(): FiniteAnimationSpec<IntOffset> = rememberSkySpec()

/**
 * The spec for a press-scale or a badge pop.
 *
 * A tween rather than a spring on purpose: a control shrinking under a finger should arrive, not
 * bounce. Springs are for things that land.
 */
@Composable
fun skyScaleSpec(): FiniteAnimationSpec<Float> {
    val enabled = animationsEnabled()
    return remember(enabled) {
        skyTween<Float>(SkyMotion.SCALE, reducedMotion = !enabled)
    }
}

/** The spec for content sliding in from an edge, or a shared-axis screen change. */
@Composable
fun skySlideSpec(): FiniteAnimationSpec<IntOffset> {
    val enabled = animationsEnabled()
    return remember(enabled) {
        skyTween<IntOffset>(Motion.NORMAL, reducedMotion = !enabled)
    }
}
