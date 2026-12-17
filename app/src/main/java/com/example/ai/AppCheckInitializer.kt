package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime test harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val DEBUG_SOURCE_PREF = "encodal_appcheck_meta"
private const val DEBUG_SOURCE_KEY = "debug_token_source"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var installedProviderKind: String? = null

data class AppCheckDiagnostics(
    val modeLabel: String,
    val isConfigured: Boolean,
    val isDebugBuild: Boolean,
    val hasTrustedDebugToken: Boolean,
    val tokenSource: String,
    val debugSecretPreview: String?,
    val fullDebugSecret: String?,
    val recaptchaConfigured: Boolean,
    val guidance: String
)

/**
 * Ensures Firebase App Check is initialized if no provider has been installed yet
 * (or upgrades if a new Intent delivers a debug token).
 */
fun ensureAppCheckConfigured(context: Context, intent: Intent? = null) {
    val hasIntentToken = !intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim().isNullOrEmpty()
    if (installedProviderKind != null && !hasIntentToken) {
        return
    }
    configureAppCheck(context, intent)
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val app = if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        } else {
            FirebaseApp.getInstance()
        }
        if (app == null) {
            Log.w(TAG, "FirebaseApp unavailable (missing google-services.json); skipping App Check setup.")
            return
        }

        val appContext = context.applicationContext ?: context
        val appCheck = FirebaseAppCheck.getInstance()
        appCheck.setTokenAutoRefreshEnabled(true)

        if (BuildConfig.DEBUG) {
            val persistenceKey = app.persistenceKey
            val debugPrefs = appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val metaPrefs = appContext.getSharedPreferences(DEBUG_SOURCE_PREF, Context.MODE_PRIVATE)
            val intentDebugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
            if (!intentDebugToken.isNullOrEmpty()) {
                // Synchronous commit() guarantees the secret is persisted before DebugAppCheckProviderFactory reads it.
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, intentDebugToken)
                    .commit()
                metaPrefs.edit()
                    .putString(DEBUG_SOURCE_KEY, "intent")
                    .commit()
                Log.d(TAG, "App Check debug secret configured from launch intent.")
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                installedProviderKind = "debug:intent"
                return
            }

            val existingSecret = debugPrefs.getString(DEBUG_SECRET_KEY, null)?.trim()
            if (installedProviderKind == null) {
                if (!existingSecret.isNullOrEmpty()) {
                    Log.d(TAG, "Installing DebugAppCheckProviderFactory using persisted debug secret.")
                } else {
                    Log.w(TAG, "No debug token in Intent or prefs; DebugAppCheckProviderFactory will generate one.")
                }
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                installedProviderKind = if (!existingSecret.isNullOrEmpty()) "debug:persisted" else "debug:auto"
            }
        } else {
            if (installedProviderKind == "recaptcha") return
            val siteKey = resolveRecaptchaSiteKey(appContext)
            if (!siteKey.isNullOrBlank()) {
                appCheck.installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                installedProviderKind = "recaptcha"
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                Log.e(TAG, "recaptcha_site_key string resource missing or blank in release build.")
            }
        }
    } catch (t: Throwable) {
        Log.e(TAG, "Failed to initialize Firebase App Check", t)
    }
}

fun applyCustomDebugToken(context: Context, token: String): Boolean {
    if (!BuildConfig.DEBUG) return false
    val clean = token.trim()
    if (clean.isEmpty()) return false
    return runCatching {
        val app = if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        } else {
            FirebaseApp.getInstance()
        } ?: return false
        val appContext = context.applicationContext ?: context
        val debugPrefs = appContext.getSharedPreferences(
            "$DEBUG_STORE_PREFIX${app.persistenceKey}",
            Context.MODE_PRIVATE
        )
        val metaPrefs = appContext.getSharedPreferences(DEBUG_SOURCE_PREF, Context.MODE_PRIVATE)
        debugPrefs.edit().putString(DEBUG_SECRET_KEY, clean).commit()
        metaPrefs.edit().putString(DEBUG_SOURCE_KEY, "custom").commit()

        val appCheck = FirebaseAppCheck.getInstance()
        appCheck.setTokenAutoRefreshEnabled(true)
        appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        installedProviderKind = "debug:custom"
        true
    }.getOrDefault(false)
}

fun getAppCheckDiagnostics(context: Context): AppCheckDiagnostics {
    val appContext = context.applicationContext ?: context
    val recaptchaConfigured = !resolveRecaptchaSiteKey(appContext).isNullOrBlank()
    val app = runCatching {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        } else {
            FirebaseApp.getInstance()
        }
    }.getOrNull()

    if (app == null) {
        return AppCheckDiagnostics(
            modeLabel = "Not Configured",
            isConfigured = false,
            isDebugBuild = BuildConfig.DEBUG,
            hasTrustedDebugToken = false,
            tokenSource = "none",
            debugSecretPreview = null,
            fullDebugSecret = null,
            recaptchaConfigured = recaptchaConfigured,
            guidance = "Firebase config is unavailable in this build. Free Google Translate and offline tools remain active."
        )
    }

    if (BuildConfig.DEBUG) {
        val debugPrefs = appContext.getSharedPreferences(
            "$DEBUG_STORE_PREFIX${app.persistenceKey}",
            Context.MODE_PRIVATE
        )
        val metaPrefs = appContext.getSharedPreferences(DEBUG_SOURCE_PREF, Context.MODE_PRIVATE)
        val secret = debugPrefs.getString(DEBUG_SECRET_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }
        val source = metaPrefs.getString(DEBUG_SOURCE_KEY, null)
            ?: if (installedProviderKind == "debug:intent") "intent" else "auto"
        val preview = secret?.let {
            if (it.length > 12) "${it.take(6)}…${it.takeLast(6)}" else it
        }
        val trusted = secret != null && (source == "intent" || source == "custom")
        val guidance = when {
            trusted -> "Debug App Check secret ($source) is active. Copilot & Firestore attestation requests will use this token."
            secret != null -> "Auto-generated debug secret detected. Register this secret in Firebase Console -> App Check -> Apps -> Manage debug tokens, or paste a Console debug token below for sideloaded phone testing."
            else -> "Debug provider installed. Open Copilot once or paste your Firebase Console App Check debug token below."
        }
        return AppCheckDiagnostics(
            modeLabel = if (trusted) "Debug Token Active" else "Debug Auto-Secret",
            isConfigured = installedProviderKind != null || secret != null,
            isDebugBuild = true,
            hasTrustedDebugToken = trusted,
            tokenSource = source,
            debugSecretPreview = preview,
            fullDebugSecret = secret,
            recaptchaConfigured = recaptchaConfigured,
            guidance = guidance
        )
    }

    return AppCheckDiagnostics(
        modeLabel = if (recaptchaConfigured) "reCAPTCHA Enterprise" else "Missing Site Key",
        isConfigured = recaptchaConfigured && installedProviderKind == "recaptcha",
        isDebugBuild = false,
        hasTrustedDebugToken = recaptchaConfigured,
        tokenSource = "recaptcha",
        debugSecretPreview = null,
        fullDebugSecret = null,
        recaptchaConfigured = recaptchaConfigured,
        guidance = if (recaptchaConfigured) {
            "Release App Check via reCAPTCHA Enterprise is configured for verified builds."
        } else {
            "Release reCAPTCHA site key is missing. Free Google Translate and offline spelling remain available."
        }
    )
}

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
    if (resId == 0) return null
    return context.getString(resId).trim().takeIf { it.isNotEmpty() }
}
