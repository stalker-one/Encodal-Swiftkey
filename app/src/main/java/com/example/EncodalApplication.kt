package com.example

import android.app.Application
import com.example.ai.ensureAppCheckConfigured

/**
 * Custom Application class that initializes Firebase App Check early across both the
 * companion app process and the IME service process (installing DebugAppCheckProviderFactory
 * in debug builds to prevent "Firebase App Check token is invalid" errors).
 */
class EncodalApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ensureAppCheckConfigured(this)
    }
}
