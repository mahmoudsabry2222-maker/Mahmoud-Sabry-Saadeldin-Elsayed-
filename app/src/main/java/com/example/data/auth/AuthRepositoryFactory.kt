package com.example.data.auth

import com.example.core.audit.AuditLogger
import com.example.core.audit.DefaultAuditLogger
import com.example.core.backend.BackendConfig
import com.example.core.backend.BackendEnvironment
import com.example.core.backend.FeatureFlags
import com.example.core.security.AuthTokenManager
import com.example.data.user.MockUserRepository
import com.example.data.user.UserRepository

/**
 * Factory for creating appropriate [AuthRepository] instance based on runtime environment and feature flags.
 *
 * In DEVELOPMENT or DEMO mode: provides [MockAuthRepository].
 * In PRODUCTION or when remote backend flag is active: provides [FirebaseAuthRepository].
 */
object AuthRepositoryFactory {

    fun create(
        backendConfig: BackendConfig = BackendConfig(),
        featureFlags: FeatureFlags = FeatureFlags(),
        userRepository: UserRepository = MockUserRepository(),
        auditLogger: AuditLogger = DefaultAuditLogger(),
        tokenManager: AuthTokenManager = AuthTokenManager(),
        firebaseClient: FirebaseAuthClient? = null
    ): AuthRepository {
        val useFirebase = backendConfig.environment == BackendEnvironment.PRODUCTION ||
                featureFlags.useRemoteBackend

        return if (useFirebase) {
            FirebaseAuthRepository(
                firebaseClient = firebaseClient ?: DefaultFirebaseAuthClient(),
                userRepository = userRepository,
                auditLogger = auditLogger,
                tokenManager = tokenManager
            )
        } else {
            MockAuthRepository()
        }
    }
}
