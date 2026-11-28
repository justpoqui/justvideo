package com.justvideo.app.core

import android.app.Notification
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build

// =====================================================================
// Foreground.kt
// Starts a background job (export / Auto Highlights) as a "foreground
// service" with its notification. Android 14+ requires a TYPE for this,
// and Android 15+ has a type made for exactly our work: "media processing".
//
// Fix for build 5's crash: the androidx helper we used dropped that type
// on new Android versions (it sent "none", which Android 17 forbids). Here
// we call Android directly, try data-sync if media-processing is refused,
// and report failure instead of crashing.
// =====================================================================

object Foreground {

    /** Returns true if the service is now in the foreground. */
    fun start(service: Service, id: Int, notification: Notification): Boolean {
        // STEP 1: The types to try, best first, for this Android version.
        val types = when {
            Build.VERSION.SDK_INT >= 35 -> listOf(ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            Build.VERSION.SDK_INT >= 29 -> listOf(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else -> emptyList()
        }
        // STEP 2: Android 8–9: no types exist yet.
        if (types.isEmpty()) {
            return runCatching { service.startForeground(id, notification) }.isSuccess
        }
        // STEP 3: Try each type until Android accepts one.
        for (t in types) {
            try {
                service.startForeground(id, notification, t)
                return true
            } catch (e: Exception) {
                AppLog.w("Foreground", "startForeground type=$t refused: ${e.message}")
            }
        }
        return false
    }
}
