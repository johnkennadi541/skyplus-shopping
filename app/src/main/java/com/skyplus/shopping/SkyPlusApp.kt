package com.skyplus.shopping

import android.app.Application

/**
 * Application entry point. Kept minimal on purpose: the database and the
 * settings store are created lazily on first use, not here.
 */
class SkyPlusApp : Application()
