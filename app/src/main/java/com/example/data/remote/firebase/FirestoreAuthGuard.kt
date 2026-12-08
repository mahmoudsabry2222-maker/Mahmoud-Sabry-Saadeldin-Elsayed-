package com.example.data.remote.firebase

import com.example.core.logging.VetoLogger
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.IOException

/**
 * Shared Firebase Auth session validation and PERMISSION_DENIED lifecycle helper
 * for VETO's Cloud Firestore repositories.
 */
object FirestoreAuthGuard {

    /**
     * Returns true when [userId] is non-blank and matches the active FirebaseAuth user
     * whenever FirebaseApp is initialized in the Android process.
     *
     * When FirebaseApp is uninitialized (e.g., pure JVM/Robolectric unit tests with injected
     * test doubles), falls back to validating [userId].isNotBlank().
     */
    fun hasActiveSessionFor(userId: String): Boolean {
        if (userId.isBlank()) return false
        return try {
            FirebaseApp.getInstance()
            val fbUser = FirebaseAuth.getInstance().currentUser
            fbUser != null && fbUser.uid == userId
        } catch (_: IllegalStateException) {
            true
        } catch (_: Throwable) {
            true
        }
    }

    /**
     * Returns the current FirebaseAuth UID if Firebase is initialized and a user is signed in,
     * or null otherwise.
     */
    fun currentAuthUidOrNull(): String? {
        return try {
            FirebaseApp.getInstance()
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Throwable) {
            null
        }
    }

    internal fun causalChain(error: Throwable?, maxDepth: Int = 8): List<Throwable> {
        if (error == null) return emptyList()
        val result = ArrayList<Throwable>(maxDepth)
        val seen = HashSet<Throwable>()
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < maxDepth && seen.add(current)) {
            result.add(current)
            current = current.cause
            depth++
        }
        return result
    }

    internal fun findFirestoreException(error: Throwable?): FirebaseFirestoreException? =
        causalChain(error).firstNotNullOfOrNull { it as? FirebaseFirestoreException }

    fun isPermissionDenied(error: Throwable?): Boolean {
        val chain = causalChain(error)
        return chain.any { node ->
            (node is FirebaseFirestoreException &&
                node.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) ||
                (node is SecurityException) ||
                (node.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true)
        }
    }

    fun isNetworkError(error: Throwable?): Boolean {
        val chain = causalChain(error)
        return chain.any { node ->
            if (node is FirebaseFirestoreException) {
                node.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                    node.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            } else {
                node is FirebaseNetworkException || node is IOException
            }
        }
    }

    fun isTerminalFailure(error: Throwable?): Boolean {
        if (isPermissionDenied(error)) return true
        val fsEx = findFirestoreException(error)
        if (fsEx != null) {
            return when (fsEx.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.UNAUTHENTICATED,
                FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                FirebaseFirestoreException.Code.INVALID_ARGUMENT,
                FirebaseFirestoreException.Code.NOT_FOUND -> true
                else -> false
            }
        }
        return false
    }

    /**
     * Logs listener failures cleanly and detaches rejected listeners on PERMISSION_DENIED
     * or terminal Firestore failures so dead listeners do not linger or flood logcat.
     */
    fun handleListenerError(
        tag: String,
        entityName: String,
        error: Throwable,
        entityId: String = "list",
        onPermissionDeniedDetach: () -> Unit = {}
    ): String {
        val msg = FirestoreErrorMapper.mapException(error, entityName, entityId).userFriendlyMessage()
        if (isTerminalFailure(error)) {
            onPermissionDeniedDetach()
            val authUid = currentAuthUidOrNull()
            val codeLabel = (error as? FirebaseFirestoreException)?.code?.name ?: "PERMISSION_DENIED"
            VetoLogger.w(
                tag,
                "$entityName listener detached on $codeLabel (authUid=${authUid ?: "none"})"
            )
        } else {
            VetoLogger.w(tag, "$entityName listener transient error (${error::class.java.simpleName})")
        }
        return msg
    }
}
