package com.example.security

import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.example.data.local.SwiftKeyLocalRepository
import kotlinx.coroutines.launch

/**
 * Authentication gate for destructive data actions. Callers show their own confirmation
 * first, except [clearUnpinnedIntent], which the keyboard uses and which confirms here.
 */
class ClipboardSecurityActivity : FragmentActivity() {
    private val clearsUnpinned: Boolean
        get() = intent?.action == ACTION_CLEAR_UNPINNED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!clearsUnpinned) {
            authenticate()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Clear unpinned clips?")
            .setMessage("This removes all unpinned clipboard items on this device. Pinned clips are kept.")
            .setPositiveButton("Clear") { _, _ -> authenticate() }
            .setNegativeButton("Cancel") { _, _ -> cancel() }
            .setOnCancelListener { cancel() }
            .show()
    }

    private fun authenticate() {
        // No screen lock: there is nothing to verify against, so confirmation is the guard.
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguard?.isDeviceSecure != true) {
            approve()
            return
        }
        // STRONG | DEVICE_CREDENTIAL is unsupported below Android 11; WEAK is supported.
        val strength = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
        val authenticators = strength or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            cancel()
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    approve()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    cancel()
                }
            })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Confirm data deletion")
                .setSubtitle("Authenticate before deleting personal typing data")
                .setAllowedAuthenticators(authenticators)
                .build()
        )
    }

    private fun approve() {
        setResult(RESULT_OK)
        if (!clearsUnpinned) {
            finish()
            return
        }
        lifecycleScope.launch {
            SwiftKeyLocalRepository(applicationContext).clearUnpinnedClipboard()
            finish()
        }
    }

    private fun cancel() {
        setResult(RESULT_CANCELED)
        finish()
    }

    companion object {
        private const val ACTION_CLEAR_UNPINNED = "com.example.security.CLEAR_UNPINNED"

        fun clearUnpinnedIntent(context: Context): Intent =
            Intent(context, ClipboardSecurityActivity::class.java)
                .setAction(ACTION_CLEAR_UNPINNED)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
