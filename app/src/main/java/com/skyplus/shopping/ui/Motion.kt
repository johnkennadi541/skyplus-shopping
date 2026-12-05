package com.skyplus.shopping.ui

import android.animation.ValueAnimator
import android.os.Build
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
