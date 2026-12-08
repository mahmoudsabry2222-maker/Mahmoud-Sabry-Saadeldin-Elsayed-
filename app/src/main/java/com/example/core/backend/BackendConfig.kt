package com.example.core.backend

/**
 * Encapsulates backend connection, timeout, and resilience policies.
 */
data class BackendConfig(
    val environment: BackendEnvironment = BackendEnvironment.DEVELOPMENT,
    val customBaseUrl: String? = null,
    val apiVersion: String = "v1",
    val connectTimeoutMs: Long = 15_000L,
    val readTimeoutMs: Long = 30_000L,
    val writeTimeoutMs: Long = 30_000L,
    val maxRetryAttempts: Int = 3,
    val retryBackoffMultiplierMs: Long = 1_000L,
    val enableOfflinePersistence: Boolean = true,
    val enableRealtimeListeners: Boolean = false,
    val enableStrictValidation: Boolean = true
) {
    val activeBaseUrl: String
        get() = customBaseUrl ?: environment.defaultBaseUrl

    /**
     * Validates that the configuration satisfies the safety and security policies of the active environment.
     */
    fun validate(): Result<Boolean> {
        val url = activeBaseUrl
        if (url.isBlank()) {
            return Result.failure(IllegalStateException("Base URL cannot be blank"))
        }

        if (environment.requiresSecureTls && !url.startsWith("https://")) {
            return Result.failure(SecurityException("Secure TLS (https://) is required in ${environment.displayName} environment"))
        }

        if (connectTimeoutMs <= 0 || readTimeoutMs <= 0 || writeTimeoutMs <= 0) {
            return Result.failure(IllegalArgumentException("Timeouts must be strictly positive"))
        }

        if (maxRetryAttempts < 0) {
            return Result.failure(IllegalArgumentException("Max retry attempts cannot be negative"))
        }

        return Result.success(true)
    }
}
