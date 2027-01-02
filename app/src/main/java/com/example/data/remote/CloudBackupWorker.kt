package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.SwiftKeyLocalRepository
import com.example.data.prefs.KeyboardPreferencesRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.first

/**
 * Periodic cloud backup. Runs only for an authenticated account, respects the user's
 * Wi-Fi-only preference, and uses the same batch format as the manual backup screen.
 */
class CloudBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = KeyboardPreferencesRepository(applicationContext)
        val localRepo = SwiftKeyLocalRepository(applicationContext)

        return try {
            val prefs = prefsRepo.preferences.first()

            // Expire old unpinned clips even if the user has not opened the keyboard recently.
            localRepo.pruneExpiredUnpinnedClipboard(prefs.clipboardRetentionHours)

            // A later periodic run will back up automatically after the user signs in.
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()

            val connectivity = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE)
                as? ConnectivityManager
            val activeNetwork = connectivity?.activeNetwork
            val capabilities = activeNetwork?.let { connectivity.getNetworkCapabilities(it) }
            val connected = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            if (!connected) return Result.retry()
            if (prefs.backupWifiOnly && connectivity?.isActiveNetworkMetered != false) {
                return Result.retry()
            }

            val cloudRepo = SwiftKeyCloudRepository(applicationContext)
            if (CloudRestorer(cloudRepo, localRepo, prefsRepo).ensureLinked(uid).isFailure) {
                return Result.retry()
            }
            val restoredPrefs = prefsRepo.preferences.first()

            val words = if (prefs.syncPredictionsBackup) localRepo.getAllLearnedWordsOnce() else emptyList()
            val allClips = localRepo.getAllClipboardItemsOnce()
            val clips = when {
                prefs.syncClipboardHistory && prefs.syncPinnedAndShortcutsBackup -> allClips
                prefs.syncPinnedAndShortcutsBackup -> allClips.filter { it.isPinned }
                prefs.syncClipboardHistory -> allClips.filterNot { it.isPinned }
                else -> emptyList()
            }

            val result = cloudRepo.syncAllBatch(
                prefs = restoredPrefs,
                words = words,
                clips = clips,
                preferencesSnapshot = prefsRepo.exportPreferencesSnapshot()
            )
            result.fold(
                onSuccess = {
                    val additional = cloudRepo.syncAdditionalPersonalData(
                        bigrams = if (prefs.syncPredictionsBackup) localRepo.getAllBigramsOnce() else emptyList(),
                        emojiAffinities = if (prefs.syncPredictionsBackup) localRepo.getAllEmojiAffinities() else emptyList(),
                        shortcuts = if (prefs.syncPinnedAndShortcutsBackup) localRepo.getAllTextShortcuts() else emptyList()
                    )
                    if (additional.isFailure) {
                        Result.retry()
                    } else {
                        prefsRepo.setLastBackupTimestamp(System.currentTimeMillis())
                        Result.success()
                    }
                },
                onFailure = { Result.retry() }
            )
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
