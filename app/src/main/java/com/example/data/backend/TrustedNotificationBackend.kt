package com.example.data.backend

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

data class CaseNotificationDispatchOutcome(
    val deliveredCount: Int,
    val recipientIds: List<String> = emptyList()
)

/**
 * Authoritative backend contract for triggering server-validated notifications.
 *
 * Ordinary clients are prohibited by Firestore security rules from writing directly
 * to `/notifications`. All production notification writes are verified and dispatched
 * server-side via Cloud Functions (Admin SDK) after checking Auth UID, relationship,
 * and conversation/case privacy.
 */
interface TrustedNotificationBackend {
    suspend fun notifyCaseDiscussionMessage(
        caseId: String,
        chatId: String,
        messagePreview: String,
        messageId: String? = null
    ): BackendResult<CaseNotificationDispatchOutcome>
}

class HttpCallableNotificationBackend(
    private val customEndpointUrl: String? = null,
    private val region: String = "us-central1",
    private val client: OkHttpClient = OkHttpClient(),
    private val authProvider: () -> FirebaseAuth? = CallableSecurityDefaults::defaultAuthProvider,
    private val tokenProvider: (suspend (forceRefresh: Boolean) -> String?)? = null,
    private val appCheckProvider: () -> FirebaseAppCheck? = CallableSecurityDefaults::defaultAppCheckProvider,
    private val appCheckTokenProvider: (suspend (forceRefresh: Boolean) -> String?)? = null,
    private val isDebugProvider: () -> Boolean = { com.example.BuildConfig.DEBUG },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : TrustedNotificationBackend {

    private val executor: CallableSecurityExecutor by lazy {
        CallableSecurityExecutor(
            client = client,
            authProvider = authProvider,
            tokenProvider = tokenProvider,
            appCheckProvider = appCheckProvider,
            appCheckTokenProvider = appCheckTokenProvider
        )
    }

    fun resolveEndpointUrl(): String? {
        if (!customEndpointUrl.isNullOrBlank()) {
            return customEndpointUrl
        }
        val sysProp = System.getProperty("veto.notification.case.endpoint")
        if (!sysProp.isNullOrBlank()) {
            return sysProp
        }
        if (isDebugProvider()) {
            return "http://10.0.2.2:5001/demo-veto/$region/notifyCaseDiscussionMessage"
        }
        return null
    }

    override suspend fun notifyCaseDiscussionMessage(
        caseId: String,
        chatId: String,
        messagePreview: String,
        messageId: String?
    ): BackendResult<CaseNotificationDispatchOutcome> = withContext(ioDispatcher) {
        val endpoint = resolveEndpointUrl()
            ?: return@withContext BackendResult.Error(
                BackendError.ServerError(
                    statusCode = 503,
                    message = "Authoritative notification service is unconfigured for this environment."
                )
            )

        val payloadData = linkedMapOf<String, Any?>(
            "caseId" to caseId,
            "chatId" to chatId,
            "messagePreview" to messagePreview.take(80)
        )
        if (!messageId.isNullOrBlank()) {
            payloadData["messageId"] = messageId
        }

        executor.execute(
            endpoint = endpoint,
            actionName = "notifyCaseDiscussionMessage",
            authRequiredMessage = "Authentication required to send case discussion notifications.",
            networkFailureMessage = "Failed to dispatch case discussion notification.",
            payloadData = payloadData,
            errorMapper = { statusCode, responseBody ->
                mapHttpError(statusCode, responseBody, caseId)
            },
            parser = { resultObj ->
                val deliveredCount = BackendJson.int(resultObj, "deliveredCount", 0)
                val recipients = BackendJson.listOfStrings(resultObj, "recipientIds")
                CaseNotificationDispatchOutcome(deliveredCount, recipients)
            }
        )
    }

    private fun mapHttpError(
        statusCode: Int,
        responseBody: String,
        caseId: String
    ): BackendError {
        val lowerBody = responseBody.lowercase()
        val mentionsAppCheck = lowerBody.contains("app check") || lowerBody.contains("appcheck")
        return when (statusCode) {
            401 -> if (mentionsAppCheck) {
                BackendError.PermissionDenied(
                    action = "notifyCaseDiscussionMessage",
                    message = "App Check verification failed for case discussion notification."
                )
            } else {
                BackendError.SessionExpired("Session expired or invalid credentials.")
            }
            403 -> if (mentionsAppCheck) {
                BackendError.PermissionDenied(
                    action = "notifyCaseDiscussionMessage",
                    message = "App Check verification rejected case discussion notification."
                )
            } else {
                BackendError.PermissionDenied(
                    action = "notifyCaseDiscussionMessage",
                    message = "Not authorized for this case discussion."
                )
            }
            404 -> BackendError.NotFound("ClinicalCase", caseId)
            else -> BackendError.ServerError(statusCode, "Notification dispatch failed: HTTP ${statusCode}")
        }
    }
}

class MockTrustedNotificationBackend(
    var simulateNetworkError: Boolean = false
) : TrustedNotificationBackend {
    val dispatchedEvents = mutableListOf<Triple<String, String, String>>()

    override suspend fun notifyCaseDiscussionMessage(
        caseId: String,
        chatId: String,
        messagePreview: String,
        messageId: String?
    ): BackendResult<CaseNotificationDispatchOutcome> {
        if (simulateNetworkError) {
            return BackendResult.Error(BackendError.NetworkError("Simulated network error"))
        }
        dispatchedEvents.add(Triple(caseId, chatId, messagePreview))
        return BackendResult.Success(CaseNotificationDispatchOutcome(deliveredCount = 1))
    }
}
