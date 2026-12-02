package io.docvault.app.security

import android.util.Log
import io.docvault.app.BuildConfig

/**
 * Privacy-safe logger that suppresses all debug output in release builds
 * and never logs document content, OCR text, filenames, or file paths.
 */
object SafeLogger {
    private const val TAG = "DocVault"

    fun d(component: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.d("$TAG:$component", message)
        }
    }

    fun w(component: String, message: String) {
        if (BuildConfig.DEBUG) {
            Log.w("$TAG:$component", message)
        }
    }

    fun e(component: String, message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG) {
            Log.e("$TAG:$component", message, throwable)
        }
    }
}
