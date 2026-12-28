package com.openword.app.core.security

import android.os.Build
import java.io.File

/**
 * Advisory root/emulator check (SDPRG 05.33).
 * Never replaces server-side auth; used only for telemetry/advisory warnings.
 */
object DeviceSecurityCheck {
    private val SU_PATHS = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/system/app/Superuser.apk",
        "/system/bin/.ext/.su",
    )

    fun isLikelyRooted(existsCheck: (String) -> Boolean = { File(it).exists() }): Boolean {
        val buildTags = Build.TAGS
        if (buildTags != null && buildTags.contains("test-keys")) return true
        return SU_PATHS.any { existsCheck(it) }
    }

    fun isLikelyEmulator(): Boolean {
        return Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.lowercase().contains("vbox") ||
            Build.MODEL.contains("google_sdk") ||
            Build.MODEL.contains("Emulator") ||
            Build.MODEL.contains("Android SDK built for x86") ||
            Build.HARDWARE.contains("goldfish") ||
            Build.HARDWARE.contains("ranchu")
    }
}
