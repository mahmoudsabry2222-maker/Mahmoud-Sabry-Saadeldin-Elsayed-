package com.example

import com.example.data.auth.FirebaseAuthClient
import com.example.data.auth.FirebaseAuthRepository
import com.example.data.auth.FirebaseUserWrapper
import com.example.data.user.UserRepository
import com.example.models.AuthState
import com.example.models.User
import com.example.models.VerificationStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class AuthAndUserProfileSyncTest {

    private class ReorderingFirstTwoDispatcher(
        private val delegate: CoroutineDispatcher
    ) : CoroutineDispatcher() {
        private var firstDeferredBlock: Pair<CoroutineContext, Runnable>? = null
        private var reordered = false

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            synchronized(this) {
                if (!reordered) {
                    val held = firstDeferredBlock
                    if (held == null) {
                        firstDeferredBlock = context to block
                        return
                    } else {
                        firstDeferredBlock = null
                        reordered = true
                        // Dispatch the second task (listenToAuthChanges) BEFORE the first task (restoreSession)
                        delegate.dispatch(context, block)
                        delegate.dispatch(held.first, held.second)
                        return
                    }
                }
            }
            delegate.dispatch(context, block)
        }
    }

    private class FakeFirebaseUser(
        override val uid: String = "uid_test_123",
        override val email: String? = "dr.vet@veto.eg",
        override val displayName: String? = "Dr. Amina",
        override val isEmailVerified: Boolean = true
    ) : FirebaseUserWrapper {
        override suspend fun getIdToken(forceRefresh: Boolean): String = "valid_token_abc"
        override suspend fun getIdTokenClaims(forceRefresh: Boolean): Map<String, Any?> = emptyMap()
        override suspend fun sendEmailVerification() {}
        override suspend fun reload() {}
        override suspend fun delete() {}
    }

    private class FakeAuthClient(
        private val user: FirebaseUserWrapper?
    ) : FirebaseAuthClient {
        override val isAvailable: Boolean = true
        override fun getCurrentUser(): FirebaseUserWrapper? = user
        override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            user ?: error("No user")
        override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            user ?: error("No user")
        override suspend fun sendPasswordResetEmail(email: String) {}
        override suspend fun signOut() {}
        override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit {
            listener(user)
            return {}
        }
    }

    private class RecordingUserRepository(
        private val artificialDelayMs: Long = 25L,
        private val fetchHandler: suspend (String) -> Result<User?>
    ) : UserRepository {
        private val _currentUser = MutableStateFlow(User())
        override val currentUser: StateFlow<User> = _currentUser.asStateFlow()

        val fetchCount = AtomicInteger(0)
        val updateCount = AtomicInteger(0)

        override suspend fun updateProfile(updatedUser: User): Result<User> {
            updateCount.incrementAndGet()
            _currentUser.value = updatedUser
            return Result.success(updatedUser)
        }

        override suspend fun getUserById(userId: String): User? {
            return fetchUserByIdResult(userId).getOrNull()
        }

        override suspend fun fetchUserByIdResult(userId: String): Result<User?> {
            fetchCount.incrementAndGet()
            if (artificialDelayMs > 0) {
                delay(artificialDelayMs)
            }
            return fetchHandler(userId)
        }

        override fun setCurrentUser(user: User) {
            _currentUser.value = user
        }
    }

    @Test
    fun startupRace_fetchesUserProfileOnceWithoutDuplicateOverwriteWhenPermissionDenied() = runBlocking {
        val fakeUser = FakeFirebaseUser()
        val authClient = FakeAuthClient(fakeUser)
        val userRepo = RecordingUserRepository {
            Result.failure(IllegalStateException("PERMISSION_DENIED"))
        }

        val repo = FirebaseAuthRepository(
            firebaseClient = authClient,
            userRepository = userRepo
        )

        // Allow init coroutine + listener to settle
        delay(200)

        // Mutex prevents duplicate startup resolution race, and 1 retry with forceRefresh yields 2 fetches (not 4)
        assertEquals(2, userRepo.fetchCount.get())
        // Critical: updateProfile must NEVER be called when reading failed with PERMISSION_DENIED
        assertEquals(0, userRepo.updateCount.get())
        val state = repo.authState.value
        assertTrue(state is AuthState.ProfileLoadError)
        val profileError = state as AuthState.ProfileLoadError
        assertTrue(profileError.isPermissionDenied)
        assertEquals(fakeUser.uid, profileError.uid)
        assertEquals(null, repo.currentUser.value)
        assertEquals(fakeUser.uid, authClient.getCurrentUser()?.uid)
    }

    @Test
    fun retryProfileLoad_recoversFromProfileLoadErrorWhenFirestoreAccessSucceeds() = runBlocking {
        val fakeUser = FakeFirebaseUser(uid = "uid_retry_recover")
        val authClient = FakeAuthClient(fakeUser)
        var shouldFail = true
        val userRepo = RecordingUserRepository { uid ->
            if (shouldFail) {
                Result.failure(IllegalStateException("PERMISSION_DENIED"))
            } else {
                Result.success(User(id = uid, name = "Dr. Recovered", email = "dr.vet@veto.eg"))
            }
        }

        val repo = FirebaseAuthRepository(
            firebaseClient = authClient,
            userRepository = userRepo
        )
        delay(200)
        assertTrue(repo.authState.value is AuthState.ProfileLoadError)
        assertEquals(null, repo.currentUser.value)

        shouldFail = false
        val retryResult = repo.retryProfileLoad()
        assertTrue(retryResult.isSuccess)
        assertTrue(repo.authState.value is AuthState.Authenticated)
        assertEquals("uid_retry_recover", repo.currentUser.value?.id)
        assertEquals(0, userRepo.updateCount.get())
    }

    @Test
    fun startup_createsProfileOnceWhenDocumentTrulyAbsent() = runBlocking {
        val fakeUser = FakeFirebaseUser(uid = "uid_new_user")
        val authClient = FakeAuthClient(fakeUser)
        val userRepo = RecordingUserRepository {
            Result.success(null)
        }

        val repo = FirebaseAuthRepository(
            firebaseClient = authClient,
            userRepository = userRepo
        )

        delay(200)

        assertEquals(1, userRepo.fetchCount.get())
        assertEquals(1, userRepo.updateCount.get())
        assertTrue(repo.authState.value is AuthState.Authenticated)
        assertEquals(VerificationStatus.UNVERIFIED, repo.currentUser.value?.verificationStatus)
    }

    @Test
    fun deterministicStartupRace_listenerAcquiresMutexFirst_createsMissingProfileOnce() {
        val scheduler = TestCoroutineScheduler()
        val baseDispatcher = StandardTestDispatcher(scheduler)
        val reorderedScope = CoroutineScope(SupervisorJob() + ReorderingFirstTwoDispatcher(baseDispatcher))
        val fetchGate = CompletableDeferred<Unit>()
        val fakeUser = FakeFirebaseUser(uid = "uid_listener_first")
        val authClient = FakeAuthClient(fakeUser)
        val userRepo = RecordingUserRepository(artificialDelayMs = 0L) {
            fetchGate.await()
            Result.success(null)
        }

        val repo = FirebaseAuthRepository(
            firebaseClient = authClient,
            userRepository = userRepo,
            coroutineScope = reorderedScope
        )

        // Both listener and restoreSession tasks are queued; listener enters mutex first and suspends on fetchGate
        scheduler.runCurrent()
        assertEquals(1, userRepo.fetchCount.get())
        assertEquals(0, userRepo.updateCount.get())

        fetchGate.complete(Unit)
        scheduler.advanceUntilIdle()

        assertEquals(1, userRepo.fetchCount.get())
        assertEquals(1, userRepo.updateCount.get())
        assertTrue(repo.authState.value is AuthState.Authenticated)
        assertEquals("uid_listener_first", repo.currentUser.value?.id)
        assertEquals(VerificationStatus.UNVERIFIED, repo.currentUser.value?.verificationStatus)
    }

    @Test
    fun deterministicStartupRace_restoreAcquiresMutexFirst_createsMissingProfileOnce() {
        val scheduler = TestCoroutineScheduler()
        val testScope = TestScope(StandardTestDispatcher(scheduler))
        val fetchGate = CompletableDeferred<Unit>()
        val fakeUser = FakeFirebaseUser(uid = "uid_restore_first")
        val authClient = FakeAuthClient(fakeUser)
        val userRepo = RecordingUserRepository(artificialDelayMs = 0L) {
            fetchGate.await()
            Result.success(null)
        }

        val repo = FirebaseAuthRepository(
            firebaseClient = authClient,
            userRepository = userRepo,
            coroutineScope = testScope
        )

        testScope.runCurrent()
        assertEquals(1, userRepo.fetchCount.get())

        fetchGate.complete(Unit)
        testScope.advanceUntilIdle()

        assertEquals(1, userRepo.fetchCount.get())
        assertEquals(1, userRepo.updateCount.get())
        assertTrue(repo.authState.value is AuthState.Authenticated)
        assertEquals("uid_restore_first", repo.currentUser.value?.id)
        assertEquals(VerificationStatus.UNVERIFIED, repo.currentUser.value?.verificationStatus)
    }

    @Test
    fun deterministicStartupRace_listenerFirstWithPermissionDenied_doesNotDuplicateFetchOrCreateProfile() {
        val scheduler = TestCoroutineScheduler()
        val reorderedScope = CoroutineScope(
            SupervisorJob() + ReorderingFirstTwoDispatcher(StandardTestDispatcher(scheduler))
        )
        val fakeUser = FakeFirebaseUser(uid = "uid_listener_denied")
        val authClient = FakeAuthClient(fakeUser)
        val userRepo = RecordingUserRepository(artificialDelayMs = 0L) {
            Result.failure(IllegalStateException("PERMISSION_DENIED"))
        }

        val repo = FirebaseAuthRepository(
            firebaseClient = authClient,
            userRepository = userRepo,
            coroutineScope = reorderedScope
        )

        scheduler.advanceUntilIdle()

        // 1 initial fetch + 1 token-refresh retry inside resolveUserProfile (not 4 from duplicate startup calls)
        assertEquals(2, userRepo.fetchCount.get())
        assertEquals(0, userRepo.updateCount.get())
        assertNull(repo.currentUser.value)
        assertTrue(repo.authState.value is AuthState.ProfileLoadError)
        assertTrue((repo.authState.value as AuthState.ProfileLoadError).isPermissionDenied)
    }

    @Test
    fun accountSwitch_refreshesNewUserProfileAndPreventsStaleOverwrite() {
        val scheduler = TestCoroutineScheduler()
        val testScope = TestScope(StandardTestDispatcher(scheduler))
        val userA = FakeFirebaseUser(uid = "uid_account_a", email = "a@veto.eg", displayName = "Dr. Alpha")
        val userB = FakeFirebaseUser(uid = "uid_account_b", email = "b@veto.eg", displayName = "Dr. Beta")

        var current: FirebaseUserWrapper? = userA
        var authListener: ((FirebaseUserWrapper?) -> Unit)? = null

        val switchingClient = object : FirebaseAuthClient {
            override val isAvailable: Boolean = true
            override fun getCurrentUser(): FirebaseUserWrapper? = current
            override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
                current ?: error("No user")
            override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
                current ?: error("No user")
            override suspend fun sendPasswordResetEmail(email: String) {}
            override suspend fun signOut() {
                current = null
            }
            override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit {
                authListener = listener
                listener(current)
                return {}
            }
        }

        val userAGate = CompletableDeferred<Unit>()
        val userRepo = RecordingUserRepository(artificialDelayMs = 0L) { uid ->
            when (uid) {
                "uid_account_a" -> {
                    userAGate.await()
                    Result.success(User(id = "uid_account_a", name = "Dr. Alpha", email = "a@veto.eg"))
                }
                "uid_account_b" -> {
                    Result.success(User(id = "uid_account_b", name = "Dr. Beta", email = "b@veto.eg"))
                }
                else -> Result.success(null)
            }
        }

        val repo = FirebaseAuthRepository(
            firebaseClient = switchingClient,
            userRepository = userRepo,
            coroutineScope = testScope
        )

        // Start resolving user A, suspend inside fetchUserByIdResult("uid_account_a")
        testScope.runCurrent()
        assertEquals(1, userRepo.fetchCount.get())

        // Genuine account switch to user B while user A's fetch is still in flight
        current = userB
        authListener?.invoke(userB)

        // Release slow user A result; stale result must not overwrite user B
        userAGate.complete(Unit)
        testScope.advanceUntilIdle()

        assertEquals(2, userRepo.fetchCount.get())
        assertEquals("uid_account_b", repo.currentUser.value?.id)
        assertEquals("Dr. Beta", repo.currentUser.value?.name)
        assertTrue(repo.authState.value is AuthState.Authenticated)
        assertEquals("uid_account_b", (repo.authState.value as AuthState.Authenticated).user.id)
        assertEquals("uid_account_b", userRepo.currentUser.value.id)
    }

    @Test
    fun signOut_clearsSessionBeforeInvalidatingFirebaseAuth() = runBlocking {
        val fakeUser = FakeFirebaseUser(uid = "uid_signout_1")
        var observedUserAtFirebaseSignOut: User? = fakeUser.let { User(id = "sentinel") }
        lateinit var repoRef: FirebaseAuthRepository

        val orderedClient = object : FirebaseAuthClient {
            override val isAvailable: Boolean = true
            var active: FirebaseUserWrapper? = fakeUser
            override fun getCurrentUser(): FirebaseUserWrapper? = active
            override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper = fakeUser
            override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper = fakeUser
            override suspend fun sendPasswordResetEmail(email: String) {}
            override suspend fun signOut() {
                observedUserAtFirebaseSignOut = repoRef.currentUser.value
                active = null
            }
            override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit = {}
        }

        val userRepo = RecordingUserRepository {
            Result.success(User(id = it, name = "Dr. SignOut", email = "so@veto.eg"))
        }

        repoRef = FirebaseAuthRepository(
            firebaseClient = orderedClient,
            userRepository = userRepo
        )
        delay(150)
        assertEquals("uid_signout_1", repoRef.currentUser.value?.id)

        repoRef.signOut()
        assertEquals(null, observedUserAtFirebaseSignOut)
        assertTrue(repoRef.authState.value is AuthState.Unauthenticated)
    }

    @Test
    fun signIn_deduplicatesConcurrentAuthStateListenerProfileFetch() = runBlocking {
        val fakeUser = FakeFirebaseUser(uid = "uid_login_dedup")
        var authListener: ((FirebaseUserWrapper?) -> Unit)? = null
        var signedInUser: FirebaseUserWrapper? = null

        val racingClient = object : FirebaseAuthClient {
            override val isAvailable: Boolean = true
            override fun getCurrentUser(): FirebaseUserWrapper? = signedInUser
            override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper {
                signedInUser = fakeUser
                authListener?.invoke(fakeUser)
                return fakeUser
            }
            override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper = fakeUser
            override suspend fun sendPasswordResetEmail(email: String) {}
            override suspend fun signOut() {
                signedInUser = null
            }
            override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit {
                authListener = listener
                return {}
            }
        }

        val userRepo = RecordingUserRepository { uid ->
            Result.success(User(id = uid, name = "Dr. Dedup", email = "dedup@veto.eg"))
        }

        val repo = FirebaseAuthRepository(
            firebaseClient = racingClient,
            userRepository = userRepo
        )
        delay(50)

        val result = repo.signIn("dedup@veto.eg", "Secret123!")
        delay(150)

        assertTrue(result.isSuccess)
        assertEquals(1, userRepo.fetchCount.get())
    }

    @Test
    fun firestoreAuthGuard_detachesListenerOnPermissionDenied() {
        var detached = false
        val permDenied = com.google.firebase.firestore.FirebaseFirestoreException(
            "Missing or insufficient permissions.",
            com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
        val msg = com.example.data.remote.firebase.FirestoreAuthGuard.handleListenerError(
            tag = "TestRepo",
            entityName = "Posts",
            error = permDenied,
            onPermissionDeniedDetach = { detached = true }
        )
        assertTrue(detached)
        assertTrue(msg.contains("Access restricted", ignoreCase = true))
    }
}
