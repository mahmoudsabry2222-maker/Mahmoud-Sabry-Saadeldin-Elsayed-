package com.example.core.security

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * Debug variant App Check provider resolver.
 * Uses DebugAppCheckProviderFactory in debug builds and supports testing Release Play Integrity resolution.
 */
object PlatformAppCheckProvider {
    fun createFactory(isDebug: Boolean): AppCheckProviderFactory =
        if (isDebug) DebugAppCheckProviderFactory.getInstance()
        else PlayIntegrityAppCheckProviderFactory.getInstance()
}
