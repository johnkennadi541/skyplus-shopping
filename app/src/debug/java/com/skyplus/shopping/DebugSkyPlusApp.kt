package com.skyplus.shopping

import android.app.Application

/**
 * The application class for debug builds only.
 *
 * It replaces [SkyPlusApp] through the debug manifest, installs the crash recorder, and does nothing
 * else. Release builds keep SkyPlusApp and never see this file: it lives in the debug source set, so
 * it is not even compiled into a release APK.
 */
class DebugSkyPlusApp : Application() {

    override fun onCreate() {
        super.onCreate()
        CrashCatcher.install(this)
    }
}
