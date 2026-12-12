package com.skyplus.shopping.ui

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Motion tokens. Short on purpose: the app is used one-handed in a supermarket
 * aisle, so an animation must never delay a tap.
 */
object Motion {
    const val FAST = 150
    const val NORMAL = 220

    /**
     * For the one thing on screen that should be watched rather than noticed: the navigation
     * capsule moving between tabs, and a hero number counting up when it changes.
     *
     * Nothing on a tap path may use this. If a duration of 320 ms ever sits between a finger and a
     * response, it is the wrong token.
     */
    const val SLOW = 320
}

/**
 * The two easings the app uses.
 *
 * Written down rather than passed as a literal at each call site, so that every entrance in the app
 * decelerates the same way. [Standard] for anything that moves into place, [Exit] for anything
 * leaving the screen.
 */
object MotionEasing {
    val Standard: Easing = FastOutSlowInEasing
    val Exit: Easing = FastOutLinearInEasing
}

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
fun motionDuration(baseMillis: Int): Int = if (animationsEnabled()) baseMillis else 0
