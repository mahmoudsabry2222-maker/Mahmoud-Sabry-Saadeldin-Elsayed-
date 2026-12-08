package com.example.core.security

import android.content.Context
import android.content.Intent
import com.example.BuildConfig
import com.example.core.logging.VetoLogger
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck

private const val TAG = "VETO_AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

enum class AppCheckProviderKind {
    PLAY_INTEGRITY_RELEASE,
    DEBUG_ONLY
}

enum class AppCheckInitOutcome {
    INSTALLED_PLAY_INTEGRITY,
    INSTALLED_DEBUG,
    ALREADY_INSTALLED,
    SKIPPED_UNINITIALIZED_DEBUG
}

/**
 * Configures Firebase App Check synchronously before any UI or Firebase SDK calls.
 * Invoked in VetoApplication.onCreate() and again in MainActivity.onCreate() (to apply
 * optional debug launch-intent tokens in Debug builds only).
 */
fun configureAppCheck(context: Context, intent: Intent? = null): AppCheckInitOutcome {
    return AppCheckInitializer.configure(context = context, intent = intent)
}

object AppCheckInitializer {
    private val installLock = Any()

    @Volatile
    private var installedKind: AppCheckProviderKind? = null

    fun resetForTesting() {
        synchronized(installLock) {
            installedKind = null
        }
    }

    fun configure(
        context: Context,
        intent: Intent? = null,
        isDebug: Boolean = BuildConfig.DEBUG,
        firebaseAppProvider: (Context) -> FirebaseApp? = { ctx ->
            if (FirebaseApp.getApps(ctx).isEmpty()) {
                FirebaseApp.initializeApp(ctx)
            } else {
                FirebaseApp.getInstance()
            }
        },
        providerFactoryResolver: (Boolean) -> AppCheckProviderFactory = { debug ->
            PlatformAppCheckProvider.createFactory(debug)
        },
        providerInstaller: (AppCheckProviderFactory) -> Unit = { factory ->
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)
        }
    ): AppCheckInitOutcome {
        synchronized(installLock) {
            val targetKind = if (isDebug) {
                AppCheckProviderKind.DEBUG_ONLY
            } else {
                AppCheckProviderKind.PLAY_INTEGRITY_RELEASE
            }

            val existingKind = installedKind
            if (existingKind != null) {
                if (existingKind != targetKind) {
                    throw IllegalStateException(
                        "App Check provider ($existingKind) is already initialized for this process and cannot switch to $targetKind."
                    )
                }
                return AppCheckInitOutcome.ALREADY_INSTALLED
            }

            if (isDebug) {
                return configureDebug(
                    context = context,
                    intent = intent,
                    targetKind = targetKind,
                    firebaseAppProvider = firebaseAppProvider,
                    providerFactoryResolver = providerFactoryResolver,
                    providerInstaller = providerInstaller
                )
            }

            return configureRelease(
                context = context,
                targetKind = targetKind,
                firebaseAppProvider = firebaseAppProvider,
                providerFactoryResolver = providerFactoryResolver,
                providerInstaller = providerInstaller
            )
        }
    }

    private fun configureDebug(
        context: Context,
        intent: Intent?,
        targetKind: AppCheckProviderKind,
        firebaseAppProvider: (Context) -> FirebaseApp?,
        providerFactoryResolver: (Boolean) -> AppCheckProviderFactory,
        providerInstaller: (AppCheckProviderFactory) -> Unit
    ): AppCheckInitOutcome {
        val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
        val hasIntentDebugToken = !debugToken.isNullOrBlank()

        return try {
            val firebaseApp = firebaseAppProvider(context)
            if (firebaseApp == null) {
                VetoLogger.w(TAG, "FirebaseApp unavailable during Debug App Check initialization; skipping provider install.")
                return AppCheckInitOutcome.SKIPPED_UNINITIALIZED_DEBUG
            }

            if (hasIntentDebugToken) {
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX${firebaseApp.persistenceKey}",
                    Context.MODE_PRIVATE
                )
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                VetoLogger.i(TAG, "Debug App Check secret applied from launch intent.")
            } else {
                VetoLogger.w(TAG, "No debug token extra provided; using default DebugAppCheckProviderFactory.")
            }

            val factory = providerFactoryResolver(true)
            providerInstaller(factory)
            installedKind = targetKind
            VetoLogger.i(TAG, "Firebase App Check initialized with DebugAppCheckProviderFactory.")
            AppCheckInitOutcome.INSTALLED_DEBUG
        } catch (e: Throwable) {
            VetoLogger.w(TAG, "Debug App Check initialization encountered an error (${e::class.java.simpleName}).")
            AppCheckInitOutcome.SKIPPED_UNINITIALIZED_DEBUG
        }
    }

    private fun configureRelease(
        context: Context,
        targetKind: AppCheckProviderKind,
        firebaseAppProvider: (Context) -> FirebaseApp?,
        providerFactoryResolver: (Boolean) -> AppCheckProviderFactory,
        providerInstaller: (AppCheckProviderFactory) -> Unit
    ): AppCheckInitOutcome {
        if (installedKind == targetKind) {
            return AppCheckInitOutcome.ALREADY_INSTALLED
        }

        val firebaseApp = try {
            firebaseAppProvider(context)
        } catch (e: Throwable) {
            VetoLogger.e(
                TAG,
                "Release App Check failed because FirebaseApp could not be initialized (${e::class.java.simpleName})."
            )
            throw IllegalStateException("Release Firebase App Check failed: FirebaseApp unavailable.", e)
        }

        if (firebaseApp == null) {
            VetoLogger.e(TAG, "Release App Check failed: FirebaseApp returned null.")
            throw IllegalStateException("Release Firebase App Check failed: FirebaseApp must be initialized.")
        }

        return try {
            val factory = providerFactoryResolver(false)
            providerInstaller(factory)
            installedKind = targetKind
            VetoLogger.i(TAG, "Firebase App Check initialized with PlayIntegrityAppCheckProviderFactory.")
            AppCheckInitOutcome.INSTALLED_PLAY_INTEGRITY
        } catch (e: Throwable) {
            VetoLogger.e(
                TAG,
                "Release Firebase App Check (Play Integrity) initialization failed (${e::class.java.simpleName})."
            )
            throw IllegalStateException("Release Firebase App Check (Play Integrity) initialization failed.", e)
        }
    }
}
