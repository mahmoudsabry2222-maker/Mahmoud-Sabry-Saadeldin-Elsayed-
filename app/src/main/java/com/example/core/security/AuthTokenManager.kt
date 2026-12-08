package com.example.core.security

/**
 * High-level session and authentication token manager.
 */
class AuthTokenManager(
    private val tokenStorage: TokenStorage = InMemoryTokenStorage()
) {

    fun setSession(token: String, refreshToken: String? = null, expiresInSeconds: Long = 3600L) {
        tokenStorage.saveAuthToken(token, expiresInSeconds)
        if (refreshToken != null) {
            tokenStorage.saveRefreshToken(refreshToken)
        }
    }

    fun getAuthorizationHeader(): String? {
        val token = tokenStorage.getAuthToken() ?: return null
        return if (tokenStorage.isSessionExpired()) null else "Bearer $token"
    }

    fun hasValidSession(): Boolean {
        val token = tokenStorage.getAuthToken()
        return !token.isNullOrBlank() && !tokenStorage.isSessionExpired()
    }

    fun clearSession() {
        tokenStorage.clearTokens()
    }

    fun getRefreshToken(): String? = tokenStorage.getRefreshToken()
}
