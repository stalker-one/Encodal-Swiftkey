package com.example.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.data.prefs.KeyboardPreferencesRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/**
 * Schedules or cancels periodic (~8h) network-aware GitHub Release update checks via WorkManager.
 */
object UpdateCheckScheduler {
    const val UNIQUE_WORK_NAME = "encodal_release_update_check"
    const val NOTIFICATION_CHANNEL_ID = "encodal_updates"
    const val NOTIFICATION_ID = 4102
    const val REPEAT_INTERVAL_HOURS = 8L

    fun scheduleOrCancel(context: Context, enabled: Boolean, repoSlug: String) {
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (!enabled || repoSlug.isBlank()) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<ReleaseUpdateWorker>(
            repeatInterval = REPEAT_INTERVAL_HOURS,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "App Updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifies when a newer Encodal SwiftKey release is available"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}

/**
 * Periodic background worker that checks GitHub Releases for newer Encodal SwiftKey APKs.
 * Reuses [GitHubReleaseUpdater] and opens the existing in-app update modal when tapped.
 */
class ReleaseUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = KeyboardPreferencesRepository(applicationContext)
        val prefs = prefsRepo.preferences.first()
        if (!prefs.autoCheckUpdatesEnabled || prefs.githubRepoSlug.isBlank()) {
            return Result.success()
        }

        val outcome = GitHubReleaseUpdater.fetchLatestRelease(prefs.githubRepoSlug, applicationContext)
        return outcome.fold(
            onSuccess = { release ->
                prefsRepo.setLastUpdateCheckTimestamp(System.currentTimeMillis())
                val isNewer = release.isNewerThanCurrent || GitHubReleaseUpdater.isRemoteVersionNewer(
                    remoteTag = release.tagName,
                    currentVersion = BuildConfig.VERSION_NAME
                )
                if (isNewer && prefs.updateNotificationsEnabled) {
                    postUpdateNotification(release)
                }
                Result.success()
            },
            onFailure = {
                if (runAttemptCount < 3) Result.retry() else Result.failure()
            }
        )
    }

    private fun postUpdateNotification(release: ReleaseUpdateInfo) {
        if (!UpdateCheckScheduler.canPostNotifications(applicationContext)) return
        UpdateCheckScheduler.ensureNotificationChannel(applicationContext)

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_UPDATE_MODAL, true)
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val contentIntent = PendingIntent.getActivity(
            applicationContext,
            UpdateCheckScheduler.NOTIFICATION_ID,
            openIntent,
            pendingFlags
        )

        val shortNotes = GitHubReleaseUpdater.cleanReleaseNotes(release.whatsNewBody).lineSequence()
            .firstOrNull { it.isNotBlank() }
            ?.take(96)
            ?: "Tap to view release notes and update inside Encodal SwiftKey."

        val notification = NotificationCompat.Builder(
            applicationContext,
            UpdateCheckScheduler.NOTIFICATION_CHANNEL_ID
        )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Encodal SwiftKey ${release.tagName} available")
            .setContentText(shortNotes)
            .setStyle(NotificationCompat.BigTextStyle().bigText(shortNotes))
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(UpdateCheckScheduler.NOTIFICATION_ID, notification)
        }
    }
}
