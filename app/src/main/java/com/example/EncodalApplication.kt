package com.example

import android.app.Application

/**
 * Custom Application class for Encodal SwiftKey.
 * Note: Firebase App Check is configured in MainActivity.onCreate(savedInstanceState)
 * with the launch Intent so FIREBASE_APPCHECK_DEBUG_TOKEN extras are captured first.
 */
class EncodalApplication : Application()
