package com.skyplus.shopping.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * The Motion Foundation contract, asserted rather than assumed.
 *
 * The point of P0 was that six animations used Material's default spring and therefore ignored the
 * system "remove animations" setting. A test that only checked `Motion.FAST == 150` would not catch
 * that coming back, so these tests check the **behaviour** of the spec builders: what they return,
 * what duration that spec carries, and what happens when reduced motion is on.
 *
 * The composable wrappers (`skyContentSizeSpec()` and friends) cannot be called from a plain JVM
 * test, so every one of them delegates to a pure function that is asserted here. If the pure
 * function is right and the wrapper only forwards `!animationsEnabled()`, the wrapper is right too.
 */
class MotionTokensTest {

    // ---- 1. Token values -------------------------------------------------------------------

    @Test
    fun `the three approved durations are exact`() {
        assertEquals(150L, Motion.FAST.toLong())
        assertEquals(220L, Motion.NORMAL.toLong())
        assertEquals(300L, Motion.EMPHASIZED.toLong())
    }

    @Test
    fun `standard is the same token as normal, not a second number`() {
        // The brief calls it STANDARD, the existing code calls it NORMAL. One token, two names.
        assertEquals(Motion.NORMAL.toLong(), Motion.STANDARD.toLong())
    }

    @Test
    fun `emphasized is the longest duration the app allows`() {
        assertTrue(Motion.EMPHASIZED > Motion.NORMAL)
        assertTrue(Motion.NORMAL > Motion.FAST)
    }

    // ---- 2. Spring specification -----------------------------------------------------------

    @Test
    fun `spring constants match the approved specification`() {
        assertEquals(380f, SkyMotion.SPRING_STIFFNESS, 0f)
        assertEquals(28f, SkyMotion.SPRING_DAMPING_COEFFICIENT, 0f)
    }

    @Test
    fun `the damping ratio is the coefficient converted, not the coefficient itself`() {
        // zeta = c / (2 * sqrt(k * m)), with c = 28, k = 380, m = 1 -> 0.7182
        val derived = SkyMotion.SPRING_DAMPING_COEFFICIENT / (2f * sqrt(SkyMotion.SPRING_STIFFNESS))
        assertEquals(0.7182f, derived, 0.001f)
        assertEquals(derived, SkyMotion.SPRING_DAMPING_RATIO, 0.01f)
        // A ratio must sit in a range that actually animates: 1.0 is critically damped, above it
        // nothing moves, and 28 would be twenty-eight times critical damping.
        assertTrue(SkyMotion.SPRING_DAMPING_RATIO > 0.1f)
        assertTrue(SkyMotion.SPRING_DAMPING_RATIO < 1.0f)
    }

    // ---- 3. Reduced motion -----------------------------------------------------------------

    @Test
    fun `the reduced-motion decision collapses any duration to zero`() {
        assertEquals(220L, motionDurationOrZero(220, animationsEnabled = true).toLong())
        assertEquals(0L, motionDurationOrZero(220, animationsEnabled = false).toLong())
        assertEquals(0L, motionDurationOrZero(Motion.EMPHASIZED, animationsEnabled = false).toLong())
        assertEquals(0L, motionDurationOrZero(Motion.FAST, animationsEnabled = false).toLong())
    }

    @Test
    fun `with motion enabled a tween keeps its duration and the app easing`() {
        val spec = skyTween<Float>(Motion.NORMAL, reducedMotion = false)
        assertEquals(Motion.NORMAL.toLong(), spec.durationMillis.toLong())
        // FastOutSlowInEasing is a value, not an object, so it cannot be used as a type in an `is`
        // check - the compiler reports "unresolved reference". Identity is the right assertion.
        assertSame(
            "a tween must use the app easing, not a per-screen one",
            FastOutSlowInEasing,
            spec.easing,
        )
    }

    @Test
    fun `reduced motion collapses every tween to zero duration`() {
        assertEquals(0L, skyTween<Float>(Motion.FAST, reducedMotion = true).durationMillis.toLong())
        assertEquals(0L, skyTween<Float>(Motion.EMPHASIZED, reducedMotion = true).durationMillis.toLong())
        // The size spec used by animateContentSize must collapse too.
        assertEquals(0L, skyTween<androidx.compose.ui.unit.IntSize>(Motion.NORMAL, true).durationMillis.toLong())
    }

    @Test
    fun `reduced motion turns the spring into a zero-duration tween`() {
        val spec = skySpring<Float>(reducedMotion = true)
        assertTrue("a reduced-motion spring must not be a spring at all", spec is TweenSpec<*>)
        assertEquals(0L, (spec as TweenSpec<*>).durationMillis.toLong())
    }

    @Test
    fun `with motion enabled the spring is the approved spring`() {
        val spec = skySpring<Float>(reducedMotion = false)
        assertTrue(spec is SpringSpec<*>)
        val spring = spec as SpringSpec<*>
        assertEquals(SkyMotion.SPRING_STIFFNESS, spring.stiffness, 0f)
        assertEquals(SkyMotion.SPRING_DAMPING_RATIO, spring.dampingRatio, 0f)
    }

    // ---- 4. Backward compatibility ---------------------------------------------------------

    @Test
    fun `the existing duration contract still holds for the pre-P0 callers`() {
        // Five call sites already used motionDuration() before this phase. Their numbers must not
        // have moved, or the tab cross-fade, budget bar and item alpha would all change speed.
        assertEquals(150L, motionDurationOrZero(Motion.FAST, animationsEnabled = true).toLong())
        assertEquals(220L, motionDurationOrZero(Motion.NORMAL, animationsEnabled = true).toLong())
        assertEquals(0L, motionDurationOrZero(Motion.NORMAL, animationsEnabled = false).toLong())
    }

    @Test
    fun `the scale and slide tokens stay inside the allowed range`() {
        assertTrue(SkyMotion.SCALE in Motion.FAST..Motion.EMPHASIZED)
        assertEquals(Motion.NORMAL, Motion.STANDARD)
        assertTrue(SkyMotion.SLIDE_OFFSET_DP > 0)
        assertTrue(SkyMotion.SLIDE_OFFSET_DP <= 16)
    }
}
