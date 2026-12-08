package com.example

import android.app.Application
import com.example.core.logging.VetoLogger
import com.example.core.security.configureAppCheck
import com.google.firebase.FirebaseApp

/**
 * Application entry point ensuring FirebaseApp is initialized for VETO.
 * In Release builds, Play Integrity App Check is installed immediately during Application startup.
 * In Debug builds, App Check is configured in MainActivity.onCreate(intent) before UI or repository
 * calls so debug launch-intent tokens (FIREBASE_APPCHECK_DEBUG_TOKEN) are persisted before setup.
 */
class VetoApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        initializeFirebase()
        if (!BuildConfig.DEBUG) {
            configureAppCheck(this, null)
        }
    }

    private fun initializeFirebase() {
        val app = try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            } else {
                FirebaseApp.getInstance()
            }
        } catch (e: Throwable) {
            VetoLogger.e("VetoApplication", "Firebase initialization failed (${e::class.java.simpleName}).", e)
            if (!BuildConfig.DEBUG) {
                throw IllegalStateException("Firebase initialization failed in Release build.", e)
            }
            null
        }

        val projectId = app?.options?.projectId
        if (projectId.isNullOrBlank()) {
            VetoLogger.e("VetoApplication", "Firebase initialization completed without a valid projectId.")
        } else {
            VetoLogger.i("VetoApplication", "Firebase initialized for projectId=$projectId")
        }
    }
}
