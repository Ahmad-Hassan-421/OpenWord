package com.openword.app.core.logging

import android.util.Log
import com.openword.app.BuildConfig
import com.openword.app.core.util.PiiMasker

/**
 * Centralized structured logger (SDPRG 03.10).
 * Debug/info output is emitted only in debug builds; PII and tokens are redacted.
 */
object AppLogger {
    private const val TAG = "OpenWord"

    fun d(area: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.d("$TAG/$area", PiiMasker.redactText(message))
        }
    }

    fun i(area: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.i("$TAG/$area", PiiMasker.redactText(message))
        }
    }

    fun w(area: String, message: String, throwable: Throwable? = null) {
        val safeMessage = PiiMasker.redactText(message)
        if (BuildConfig.DEBUG) {
            Log.w("$TAG/$area", safeMessage, throwable)
        }
    }

    fun e(area: String, message: String, throwable: Throwable? = null) {
        val safeMessage = PiiMasker.redactText(message)
        if (BuildConfig.DEBUG) {
            Log.e("$TAG/$area", safeMessage, throwable)
        }
    }
}
