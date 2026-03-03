package com.demon.streamvault.ui.util

import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.app.UiModeManager

object PerfFlags {
    fun isLowSpecDevice(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTv = uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        return am.isLowRamDevice || isTv
    }
}
