package com.example.core.backend

/**
 * Defines the deployment target for the VETO Veterinary Network backend infrastructure.
 */
enum class BackendEnvironment(
    val displayName: String,
    val defaultBaseUrl: String,
    val requiresSecureTls: Boolean,
    val allowMockFallback: Boolean
) {
    DEVELOPMENT(
        displayName = "Development (Local/Mock)",
        defaultBaseUrl = "https://dev-api.vetonetwork.local/v1",
        requiresSecureTls = false,
        allowMockFallback = true
    ),
    STAGING(
        displayName = "Staging (Clinical QA)",
        defaultBaseUrl = "https://staging-api.vetonetwork.app/v1",
        requiresSecureTls = true,
        allowMockFallback = true
    ),
    PRODUCTION(
        displayName = "Production (Verified Veterinary Network)",
        defaultBaseUrl = "https://api.vetonetwork.app/v1",
        requiresSecureTls = true,
        allowMockFallback = false
    );

    val isProduction: Boolean get() = this == PRODUCTION
    val isStaging: Boolean get() = this == STAGING
    val isDevelopment: Boolean get() = this == DEVELOPMENT
}
