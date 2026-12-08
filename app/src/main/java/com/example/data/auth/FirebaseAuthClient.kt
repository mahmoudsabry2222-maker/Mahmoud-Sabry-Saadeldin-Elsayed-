package com.example.data.auth

import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AuthProviderDetail(
    val providerId: String,
    val providerUid: String? = null,
    val isPrimaryFirebaseProvider: Boolean = providerId == "firebase"
)

/**
 * Lightweight wrapper around FirebaseUser to allow unit test isolation and mock verification.
 */
interface FirebaseUserWrapper {
    val uid: String
    val email: String?
    val displayName: String?
    val isEmailVerified: Boolean
    val primaryProviderId: String get() = "firebase"
    val isAnonymous: Boolean get() = false
    val tenantId: String? get() = null
    val providerDetails: List<AuthProviderDetail> get() = emptyList()
    val creationTimestampMillis: Long? get() = null
    val lastSignInTimestampMillis: Long? get() = null

    suspend fun getIdToken(forceRefresh: Boolean = false): String?
    suspend fun getIdTokenClaims(forceRefresh: Boolean = false): Map<String, Any?> = emptyMap()
    suspend fun sendEmailVerification()
    suspend fun reload()
    suspend fun delete()
}

/**
 * Production wrapper around a real FirebaseUser.
 */
class RealFirebaseUserWrapper(private val firebaseUser: FirebaseUser) : FirebaseUserWrapper {
    override val uid: String get() = firebaseUser.uid
    override val email: String? get() = firebaseUser.email
    override val displayName: String? get() = firebaseUser.displayName
    override val isEmailVerified: Boolean get() = firebaseUser.isEmailVerified
    override val primaryProviderId: String get() = firebaseUser.providerId
    override val isAnonymous: Boolean get() = firebaseUser.isAnonymous
    override val tenantId: String? get() = firebaseUser.tenantId
    override val providerDetails: List<AuthProviderDetail>
        get() = firebaseUser.providerData.map { info ->
            AuthProviderDetail(
                providerId = info.providerId,
                providerUid = info.uid,
                isPrimaryFirebaseProvider = info.providerId == "firebase"
            )
        }
    override val creationTimestampMillis: Long? get() = firebaseUser.metadata?.creationTimestamp
    override val lastSignInTimestampMillis: Long? get() = firebaseUser.metadata?.lastSignInTimestamp

    override suspend fun getIdToken(forceRefresh: Boolean): String? {
        return firebaseUser.getIdToken(forceRefresh).awaitResult()?.token
    }

    override suspend fun getIdTokenClaims(forceRefresh: Boolean): Map<String, Any?> {
        return firebaseUser.getIdToken(forceRefresh).awaitResult()?.claims ?: emptyMap()
    }

    override suspend fun sendEmailVerification() {
        firebaseUser.sendEmailVerification().awaitResult()
    }

    override suspend fun reload() {
        firebaseUser.reload().awaitResult()
    }

    override suspend fun delete() {
        firebaseUser.delete().awaitResult()
    }
}

/**
 * Abstraction gateway for Firebase Authentication SDK.
 */
interface FirebaseAuthClient {
    val isAvailable: Boolean
    fun getCurrentUser(): FirebaseUserWrapper?
    suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper
    suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper
    suspend fun sendPasswordResetEmail(email: String)
    suspend fun signOut()
    fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit
}

/**
 * Production implementation of FirebaseAuthClient using the official Firebase Android SDK.
 */
class DefaultFirebaseAuthClient(
    private val authProvider: () -> FirebaseAuth? = {
        try {
            FirebaseApp.getInstance()
            FirebaseAuth.getInstance()
        } catch (e: Throwable) {
            null
        }
    }
) : FirebaseAuthClient {

    private val firebaseAuth: FirebaseAuth?
        get() = authProvider()

    override val isAvailable: Boolean
        get() = firebaseAuth != null

    override fun getCurrentUser(): FirebaseUserWrapper? {
        val user = firebaseAuth?.currentUser ?: return null
        return RealFirebaseUserWrapper(user)
    }

    override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper {
        val auth = firebaseAuth ?: throw IllegalStateException("Firebase Authentication is not initialized or configured.")
        val result = auth.signInWithEmailAndPassword(email.trim(), password).awaitResult()
        val user = result.user ?: throw IllegalStateException("Firebase user was null after successful sign in.")
        return RealFirebaseUserWrapper(user)
    }

    override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper {
        val auth = firebaseAuth ?: throw IllegalStateException("Firebase Authentication is not initialized or configured.")
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).awaitResult()
        val user = result.user ?: throw IllegalStateException("Firebase user was null after successful account creation.")
        return RealFirebaseUserWrapper(user)
    }

    override suspend fun sendPasswordResetEmail(email: String) {
        val auth = firebaseAuth ?: throw IllegalStateException("Firebase Authentication is not initialized or configured.")
        auth.sendPasswordResetEmail(email.trim()).awaitResult()
    }

    override suspend fun signOut() {
        firebaseAuth?.signOut()
    }

    override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit {
        val auth = firebaseAuth ?: return {}
        val authListener = FirebaseAuth.AuthStateListener { fbAuth ->
            val user = fbAuth.currentUser
            listener(user?.let { RealFirebaseUserWrapper(it) })
        }
        auth.addAuthStateListener(authListener)
        return { auth.removeAuthStateListener(authListener) }
    }
}

/**
 * Awaits completion of a Google Play Services / Firebase Task without blocking.
 */
suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        if (continuation.isActive) continuation.resume(result)
    }
    addOnFailureListener { exception ->
        if (continuation.isActive) continuation.resumeWithException(exception)
    }
    addOnCanceledListener {
        if (continuation.isActive) continuation.cancel()
    }
}
