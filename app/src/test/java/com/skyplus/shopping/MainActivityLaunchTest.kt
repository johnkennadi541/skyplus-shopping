package com.skyplus.shopping

import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Launches the activity on the JVM.
 *
 * This is a smoke test, not a UI test: it answers one question — does the app get through onCreate,
 * onStart and onResume without throwing? That is the question a device cannot answer in words when
 * the app closes before it draws anything.
 *
 * It cannot prove the app looks right, and it cannot catch anything that needs real hardware. It can
 * catch a launch crash, which is what this is for.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityLaunchTest {

    @Test
    fun `the activity launches without throwing`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull("the activity did not reach onResume", controller.get())
        controller.pause().stop().destroy()
    }
}
