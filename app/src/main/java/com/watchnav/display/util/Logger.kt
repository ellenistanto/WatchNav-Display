package com.watchnav.display.util

import android.util.Log

object Logger {
    private const val TAG = "WatchNavDisplay"

    fun d(message: String) {
        try {
            Log.d(TAG, message)
        } catch (_: RuntimeException) {
            println("[$TAG/D] $message")
        }
    }

    fun i(message: String) {
        try {
            Log.i(TAG, message)
        } catch (_: RuntimeException) {
            println("[$TAG/I] $message")
        }
    }

    fun w(message: String, throwable: Throwable? = null) {
        try {
            Log.w(TAG, message, throwable)
        } catch (_: RuntimeException) {
            println("[$TAG/W] $message: ${throwable?.message}")
        }
    }

    fun e(message: String, throwable: Throwable? = null) {
        try {
            Log.e(TAG, message, throwable)
        } catch (_: RuntimeException) {
            println("[$TAG/E] $message: ${throwable?.message}")
        }
    }
}
