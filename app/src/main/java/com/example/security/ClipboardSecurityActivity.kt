package com.example.security

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** Authentication gate for destructive clipboard-history actions. */
class ClipboardSecurityActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authenticate()
    }

    private fun authenticate() {
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        }
        if (BiometricManager.from(this).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS) {
            val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        setResult(RESULT_OK)
                        finish()
                    }
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        setResult(RESULT_CANCELED)
                        finish()
                    }
                    override fun onAuthenticationFailed() {
                        // Leave the system prompt open; failed attempts never authorize deletion.
                    }
                })
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Confirm data deletion")
                .setSubtitle("Authenticate before deleting personal typing data")
                .setAllowedAuthenticators(authenticators)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) builder.setNegativeButtonText("Cancel")
            prompt.authenticate(builder.build())
            return
        }

        // Android 7–10: when no biometric is enrolled, fall back to the OS lock-screen
        // credential. The app never reads or stores the device PIN/password.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val credentialIntent: Intent? = keyguard?.createConfirmDeviceCredentialIntent(
                "Confirm data deletion", "Authenticate before deleting personal typing data"
            )
            if (keyguard?.isDeviceSecure == true && credentialIntent != null) {
                @Suppress("DEPRECATION")
                startActivityForResult(credentialIntent, REQUEST_DEVICE_CREDENTIAL)
                return
            }
        }
        setResult(RESULT_CANCELED)
        finish()
    }

    @Deprecated("Used for Android versions before 11 to confirm the system device credential")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_DEVICE_CREDENTIAL) {
            setResult(if (resultCode == RESULT_OK) RESULT_OK else RESULT_CANCELED)
            finish()
        }
    }

    companion object {
        private const val REQUEST_DEVICE_CREDENTIAL = 4817
    }
}
