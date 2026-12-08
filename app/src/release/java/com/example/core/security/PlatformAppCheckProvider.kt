package com.example.core.security

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * Release variant App Check provider resolver.
 * Strictly binds non-debug builds to PlayIntegrityAppCheckProviderFactory without any debug provider dependency.
 */
object PlatformAppCheckProvider {
    fun createFactory(isDebug: Boolean): AppCheckProviderFactory {
        require(!isDebug) { "Debug App Check provider is strictly disallowed in Release builds." }
        return PlayIntegrityAppCheckProviderFactory.getInstance()
    }
}
