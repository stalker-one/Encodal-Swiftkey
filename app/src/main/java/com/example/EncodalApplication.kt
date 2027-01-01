package com.example

import android.app.Application
import com.example.data.prefs.KeyboardPreferencesRepository
import com.example.data.remote.CloudBackupScheduler
import com.example.update.UpdateCheckScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Custom Application class for Encodal SwiftKey.
 * Note: Firebase App Check is configured in MainActivity.onCreate(savedInstanceState)
 * with the launch Intent so FIREBASE_APPCHECK_DEBUG_TOKEN extras are captured first.
 */
class EncodalApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        UpdateCheckScheduler.ensureNotificationChannel(this)

        // Schedule background backup outside Application.onCreate. Robolectric tests may
        // not install WorkManager's manifest initializer, and scheduling synchronously here
        // crashes application startup before any test can run.
        appScope.launch {
            runCatching {
                CloudBackupScheduler.ensureScheduled(this@EncodalApplication)
            }
            runCatching {
                val prefs = KeyboardPreferencesRepository(this@EncodalApplication).preferences.first()
                UpdateCheckScheduler.scheduleOrCancel(
                    context = this@EncodalApplication,
                    enabled = prefs.autoCheckUpdatesEnabled,
                    repoSlug = prefs.githubRepoSlug
                )
            }
        }
    }
}