package com.example.core.security

/**
 * Secure token storage abstraction.
 * Prepared for Android Keystore and EncryptedSharedPreferences in production.
 */
interface TokenStorage {
    fun saveAuthToken(token: String, expiresInSeconds: Long = 3600L)
    fun getAuthToken(): String?
    fun saveRefreshToken(token: String)
    fun getRefreshToken(): String?
    fun getExpirationTimestamp(): Long?
    fun isSessionExpired(): Boolean
    fun clearTokens()
}

/**
 * In-memory safe token storage for testing, development, and mock workflows.
 */
class InMemoryTokenStorage : TokenStorage {
    private var authToken: String? = null
    private var refreshToken: String? = null
    private var expirationTimestamp: Long? = null

    override fun saveAuthToken(token: String, expiresInSeconds: Long) {
        authToken = token
        expirationTimestamp = System.currentTimeMillis() + (expiresInSeconds * 1000L)
    }

    override fun getAuthToken(): String? = authToken

    override fun saveRefreshToken(token: String) {
        refreshToken = token
    }

    override fun getRefreshToken(): String? = refreshToken

    override fun getExpirationTimestamp(): Long? = expirationTimestamp

    override fun isSessionExpired(): Boolean {
        val expiry = expirationTimestamp ?: return true
        return System.currentTimeMillis() >= expiry
    }

    override fun clearTokens() {
        authToken = null
        refreshToken = null
        expirationTimestamp = null
    }
}
