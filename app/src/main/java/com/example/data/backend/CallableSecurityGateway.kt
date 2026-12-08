package com.example.data.backend

import com.example.core.logging.VetoLogger
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

internal object CallableSecurityDefaults {
    fun defaultAuthProvider(): FirebaseAuth? = try {
        FirebaseAuth.getInstance()
    } catch (_: Throwable) {
        null
    }

    fun defaultAppCheckProvider(): FirebaseAppCheck? = try {
        FirebaseApp.getInstance()
        FirebaseAppCheck.getInstance()
    } catch (_: Throwable) {
        null
    }
}

/**
 * Shared fail-closed HTTP callable executor for custom OkHttp Cloud Functions v2 clients.
 *
 * Security invariants:
 * - Always attaches both `Authorization: Bearer <Firebase Auth ID token>` and
 *   `X-Firebase-AppCheck: <Firebase App Check token>`.
 * - Bounds token acquisition with [tokenTimeoutMs] and fails closed (0 HTTP calls) on timeout/error.
 * - Never sends an unauthenticated or unverified callable HTTP request.
 * - Never logs, prints, or exposes Auth ID tokens or App Check tokens.
 * - On HTTP 401, closes initial response, forces at most ONE refresh of both tokens, and retries once.
 * - Never retries on HTTP 403.
 */
internal class CallableSecurityExecutor(
    private val client: OkHttpClient,
    private val authProvider: () -> FirebaseAuth?,
    private val tokenProvider: (suspend (forceRefresh: Boolean) -> String?)?,
    private val appCheckProvider: () -> FirebaseAppCheck?,
    private val appCheckTokenProvider: (suspend (forceRefresh: Boolean) -> String?)?,
    private val tokenTimeoutMs: Long = DEFAULT_TOKEN_TIMEOUT_MS
) {
    companion object {
        private const val TAG = "CallableSecurity"
        const val HEADER_AUTHORIZATION = "Authorization"
        const val HEADER_APP_CHECK = "X-Firebase-AppCheck"
        const val DEFAULT_TOKEN_TIMEOUT_MS = 15_000L
    }

    suspend fun <T> execute(
        endpoint: String,
        actionName: String,
        authRequiredMessage: String,
        networkFailureMessage: String,
        payloadData: Map<String, Any?>,
        errorMapper: (statusCode: Int, responseBody: String) -> BackendError,
        parser: (Map<String, Any?>) -> T
    ): BackendResult<T> {
        val currentUser = if (tokenProvider == null) authProvider()?.currentUser else null
        if (currentUser == null && tokenProvider == null) {
            return BackendResult.Error(BackendError.AuthenticationError(authRequiredMessage))
        }

        val initialAuthResult = acquireAuthToken(currentUser, forceRefresh = false, actionName = actionName)
        if (initialAuthResult is TokenFetchOutcome.Failure) {
            return BackendResult.Error(initialAuthResult.error)
        }
        val initialAppCheckResult = acquireAppCheckToken(forceRefresh = false, actionName = actionName)
        if (initialAppCheckResult is TokenFetchOutcome.Failure) {
            return BackendResult.Error(initialAppCheckResult.error)
        }

        val initialAuthToken = (initialAuthResult as TokenFetchOutcome.Success).token
        val initialAppCheckToken = (initialAppCheckResult as TokenFetchOutcome.Success).token

        return try {
            val encodedPayload = BackendJson.encodeObject(mapOf("data" to payloadData))
            val body = encodedPayload.toRequestBody("application/json; charset=utf-8".toMediaType())

            val firstResponse = client.newCall(
                buildRequest(endpoint, body, initialAuthToken, initialAppCheckToken)
            ).execute()

            val finalResponse = if (firstResponse.code == 401) {
                firstResponse.close()

                val refreshedAuth = acquireAuthToken(currentUser, forceRefresh = true, actionName = actionName)
                if (refreshedAuth is TokenFetchOutcome.Failure) {
                    val failureError = if (refreshedAuth.error is BackendError.NetworkError) {
                        refreshedAuth.error
                    } else {
                        BackendError.SessionExpired("Authentication session expired or revoked. Please sign in again.")
                    }
                    return BackendResult.Error(failureError)
                }

                val refreshedAppCheck = acquireAppCheckToken(forceRefresh = true, actionName = actionName)
                if (refreshedAppCheck is TokenFetchOutcome.Failure) {
                    return BackendResult.Error(refreshedAppCheck.error)
                }

                client.newCall(
                    buildRequest(
                        endpoint,
                        body,
                        (refreshedAuth as TokenFetchOutcome.Success).token,
                        (refreshedAppCheck as TokenFetchOutcome.Success).token
                    )
                ).execute()
            } else {
                firstResponse
            }

            finalResponse.use { responseToRead ->
                val responseBody = responseToRead.body?.string() ?: ""
                if (!responseToRead.isSuccessful) {
                    return BackendResult.Error(errorMapper(responseToRead.code, responseBody))
                }
                val rootJson = BackendJson.parseObjectOrEmpty(responseBody)
                val resultJson = BackendJson.obj(rootJson, "result") ?: rootJson
                BackendResult.Success(parser(resultJson))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            VetoLogger.w(TAG, "Callable request failed for $actionName (${e::class.java.simpleName})")
            BackendResult.Error(BackendError.NetworkError(networkFailureMessage, e))
        }
    }

    private fun buildRequest(
        url: String,
        body: RequestBody,
        authToken: String,
        appCheckToken: String
    ): Request {
        return Request.Builder()
            .url(url)
            .addHeader(HEADER_AUTHORIZATION, "Bearer $authToken")
            .addHeader(HEADER_APP_CHECK, appCheckToken)
            .post(body)
            .build()
    }

    private suspend fun acquireAuthToken(
        currentUser: com.google.firebase.auth.FirebaseUser?,
        forceRefresh: Boolean,
        actionName: String
    ): TokenFetchOutcome {
        return try {
            val token = withTimeout(tokenTimeoutMs) {
                tokenProvider?.invoke(forceRefresh)
                    ?: currentUser?.getIdToken(forceRefresh)?.await()?.token
            }
            if (token.isNullOrBlank()) {
                TokenFetchOutcome.Failure(
                    BackendError.AuthenticationError("Unable to acquire Firebase Auth ID token for $actionName.")
                )
            } else {
                TokenFetchOutcome.Success(token)
            }
        } catch (_: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            VetoLogger.w(TAG, "Auth token acquisition timed out for $actionName")
            TokenFetchOutcome.Failure(
                BackendError.NetworkError("Timed out while acquiring Firebase authentication token.")
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Throwable) {
            VetoLogger.w(TAG, "Auth token acquisition failed for $actionName (${e::class.java.simpleName})")
            val error = if (e is IOException) {
                BackendError.NetworkError("Failed to refresh Firebase authentication token.", e)
            } else {
                BackendError.SessionExpired("Authentication session expired or invalid. Please sign in again.")
            }
            TokenFetchOutcome.Failure(error)
        }
    }

    private suspend fun acquireAppCheckToken(
        forceRefresh: Boolean,
        actionName: String
    ): TokenFetchOutcome {
        val resolvedAppCheck = if (appCheckTokenProvider == null) {
            appCheckProvider() ?: return TokenFetchOutcome.Failure(
                BackendError.PermissionDenied(
                    action = actionName,
                    message = "Firebase App Check is unavailable on this runtime. Request blocked."
                )
            )
        } else {
            null
        }
        return try {
            val token = withTimeout(tokenTimeoutMs) {
                appCheckTokenProvider?.invoke(forceRefresh)
                    ?: resolvedAppCheck!!.getAppCheckToken(forceRefresh).await().token
            }

            if (token.isNullOrBlank()) {
                VetoLogger.w(TAG, "Empty Firebase App Check token returned for $actionName; blocking request.")
                TokenFetchOutcome.Failure(
                    BackendError.PermissionDenied(
                        action = actionName,
                        message = "Firebase App Check token missing. Request blocked."
                    )
                )
            } else {
                TokenFetchOutcome.Success(token)
            }
        } catch (_: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            VetoLogger.w(TAG, "App Check token acquisition timed out for $actionName; blocking request.")
            TokenFetchOutcome.Failure(
                BackendError.NetworkError("Timed out while acquiring Firebase App Check token.")
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Throwable) {
            VetoLogger.w(TAG, "App Check token acquisition failed for $actionName (${e::class.java.simpleName})")
            val error = if (e is IOException) {
                BackendError.NetworkError("Failed to acquire Firebase App Check token.", e)
            } else {
                BackendError.PermissionDenied(
                    action = actionName,
                    message = "Firebase App Check attestation failed (${e::class.java.simpleName}). Request blocked."
                )
            }
            TokenFetchOutcome.Failure(error)
        }
    }

    private sealed interface TokenFetchOutcome {
        data class Success(val token: String) : TokenFetchOutcome
        data class Failure(val error: BackendError) : TokenFetchOutcome
    }
}
