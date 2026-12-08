package com.example

import com.example.core.security.RolePermissionMatrix
import com.example.data.MockData
import com.example.data.VetoRepository
import com.example.data.auth.FirebaseAuthClient
import com.example.data.auth.FirebaseAuthRepository
import com.example.data.auth.FirebaseUserWrapper
import com.example.data.chat.FirestoreChatRepository
import com.example.data.clinic.FirestoreClinicRepository
import com.example.data.knowledge.FirestoreKnowledgeRepository
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.training.FirestoreTrainingRepository
import com.example.data.user.FirestoreUserRepository
import com.example.data.user.UserRepository
import com.example.models.AppRole
import com.example.models.AuthState
import com.example.models.Clinic
import com.example.models.Conversation
import com.example.models.KnowledgeArticle
import com.example.models.Permission
import com.example.models.User
import com.example.models.UserType
import com.example.models.VerificationStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class Phase1EFirestoreErrorHandlingTest {

    private class FakeFbUser(
        override val uid: String = "uid_phase1e_1",
        override val email: String? = "dr.amina@veto.eg",
        override val displayName: String? = "Dr. Amina",
        override val isEmailVerified: Boolean = true,
        private val claims: Map<String, Any?> = emptyMap()
    ) : FirebaseUserWrapper {
        override suspend fun getIdToken(forceRefresh: Boolean): String = "token_phase1e"
        override suspend fun getIdTokenClaims(forceRefresh: Boolean): Map<String, Any?> = claims
        override suspend fun sendEmailVerification() {}
        override suspend fun reload() {}
        override suspend fun delete() {}
    }

    private class FakeAuthClient(
        private var current: FirebaseUserWrapper?
    ) : FirebaseAuthClient {
        override val isAvailable: Boolean = true
        override fun getCurrentUser(): FirebaseUserWrapper? = current
        override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            current ?: error("No user")
        override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            current ?: error("No user")
        override suspend fun sendPasswordResetEmail(email: String) {}
        override suspend fun signOut() { current = null }
        override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit = {}
    }

    private class ScriptedUserRepo(
        private val onFetch: suspend (String) -> Result<User?>
    ) : UserRepository {
        private val _currentUser = MutableStateFlow(User())
        override val currentUser: StateFlow<User> = _currentUser.asStateFlow()
        val fetchCalls = AtomicInteger(0)
        val createOrUpdateCalls = AtomicInteger(0)

        override suspend fun updateProfile(updatedUser: User): Result<User> {
            createOrUpdateCalls.incrementAndGet()
            _currentUser.value = updatedUser
            return Result.success(updatedUser)
        }

        override suspend fun getUserById(userId: String): User? = fetchUserByIdResult(userId).getOrNull()

        override suspend fun fetchUserByIdResult(userId: String): Result<User?> {
            fetchCalls.incrementAndGet()
            return onFetch(userId)
        }

        override fun setCurrentUser(user: User) {
            _currentUser.value = user
        }
    }

    @Test
    fun existingProfileReadSucceeds_returnsPersistedProfile() = runBlocking {
        val persisted = User(
            id = "uid_existing",
            name = "Dr. Khaled Mostafa",
            email = "khaled@veto.eg",
            specialty = "Equine Surgery",
            verificationStatus = VerificationStatus.VERIFIED,
            appRole = AppRole.VETERINARIAN
        )
        val repo = FirebaseAuthRepository(
            firebaseClient = FakeAuthClient(FakeFbUser(uid = "uid_existing")),
            userRepository = ScriptedUserRepo { Result.success(persisted) }
        )
        delay(150)

        val state = repo.authState.value
        assertTrue(state is AuthState.Authenticated)
        assertEquals("Dr. Khaled Mostafa", (state as AuthState.Authenticated).user.name)
        assertEquals(VerificationStatus.VERIFIED, repo.currentUser.value?.verificationStatus)
    }

    @Test
    fun missingProfileDocument_isCreatedSafelyAsUnverifiedVeterinarian() = runBlocking {
        val userRepo = ScriptedUserRepo { Result.success(null) }
        val repo = FirebaseAuthRepository(
            firebaseClient = FakeAuthClient(FakeFbUser(uid = "uid_absent", displayName = "Dr. New Vet")),
            userRepository = userRepo
        )
        delay(150)

        assertEquals(1, userRepo.createOrUpdateCalls.get())
        val state = repo.authState.value
        assertTrue(state is AuthState.Authenticated)
        val created = (state as AuthState.Authenticated).user
        assertEquals(VerificationStatus.UNVERIFIED, created.verificationStatus)
        assertEquals(AppRole.VETERINARIAN, created.appRole)
        assertFalse(created.isOwnerClaim)
        assertFalse(created.isAdminClaim)
    }

    @Test
    fun permissionDeniedOnProfileRead_doesNotCreateEphemeralProfileAndPreservesAuthIdentity() = runBlocking {
        val fbUser = FakeFbUser(uid = "uid_denied", email = "denied@veto.eg")
        val authClient = FakeAuthClient(fbUser)
        val userRepo = ScriptedUserRepo {
            Result.failure(
                FirebaseFirestoreException(
                    "Missing or insufficient permissions.",
                    FirebaseFirestoreException.Code.PERMISSION_DENIED
                )
            )
        }
        val repo = FirebaseAuthRepository(
            firebaseClient = authClient,
            userRepository = userRepo
        )
        delay(150)

        assertEquals(0, userRepo.createOrUpdateCalls.get())
        assertNull(repo.currentUser.value)
        assertEquals("uid_denied", authClient.getCurrentUser()?.uid)
        val state = repo.authState.value
        assertTrue(state is AuthState.ProfileLoadError)
        val err = state as AuthState.ProfileLoadError
        assertTrue(err.isPermissionDenied)
        assertFalse(err.isNetworkError)
        assertEquals("uid_denied", err.uid)
        assertEquals("denied@veto.eg", err.email)
    }

    @Test
    fun networkFailureOnProfileRead_isDistinguishableFromPermissionDeniedAndRetriesWithoutCreatingDuplicateProfile() = runBlocking {
        var failWithNetwork = true
        val existingProfile = User(
            id = "uid_network",
            name = "Dr. Nadia",
            email = "nadia@veto.eg",
            verificationStatus = VerificationStatus.VERIFIED
        )
        val userRepo = ScriptedUserRepo {
            if (failWithNetwork) {
                Result.failure(IOException("Network unreachable"))
            } else {
                Result.success(existingProfile)
            }
        }
        val repo = FirebaseAuthRepository(
            firebaseClient = FakeAuthClient(FakeFbUser(uid = "uid_network", email = "nadia@veto.eg")),
            userRepository = userRepo
        )
        delay(150)

        assertEquals(0, userRepo.createOrUpdateCalls.get())
        val err = repo.authState.value as AuthState.ProfileLoadError
        assertTrue(err.isNetworkError)
        assertFalse(err.isPermissionDenied)
        assertTrue(err.canRetry)

        failWithNetwork = false
        val retry = repo.retryProfileLoad()
        assertTrue(retry.isSuccess)
        assertTrue(repo.authState.value is AuthState.Authenticated)
        assertEquals("Dr. Nadia", repo.currentUser.value?.name)
        assertEquals(0, userRepo.createOrUpdateCalls.get())
    }

    @Test
    fun firestoreUserRepository_fetchUserByIdResultReturnsFailureWhenFirestoreUnavailable() = runBlocking {
        val userRepo = FirestoreUserRepository(
            initialUser = User(),
            firestoreProvider = { null }
        )
        val res = userRepo.fetchUserByIdResult("uid_offline")
        assertTrue(res.isFailure)
    }

    @Test
    fun chatPermissionFailure_exposesErrorStateAndDetachesListener() {
        val detachCount = AtomicInteger(0)
        var callback: ((List<Conversation>?, Throwable?) -> Unit)? = null
        val chatRepo = FirestoreChatRepository(
            initialChats = emptyList(),
            firestoreProvider = { null },
            conversationsListenerBinder = { _, _, onEvent ->
                callback = onEvent
                ListenerRegistration { detachCount.incrementAndGet() }
            },
            hasSessionCheck = { it == "uid_chat" }
        )

        chatRepo.setActiveUserId("uid_chat")
        assertEquals(RepositoryLoadStatus.LOADING, chatRepo.syncState.value.status)

        callback?.invoke(
            null,
            FirebaseFirestoreException("Denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)
        )

        assertEquals(RepositoryLoadStatus.ERROR, chatRepo.syncState.value.status)
        assertTrue(chatRepo.syncState.value.isPermissionDenied)
        assertNotNull(chatRepo.repositoryError.value)
        assertEquals(1, detachCount.get())
        assertTrue(chatRepo.conversations.value.isEmpty())
    }

    @Test
    fun knowledgePermissionFailure_exposesErrorStatePreservesCachedArticlesAndRecoversOnRetry() {
        val detachCount = AtomicInteger(0)
        val attachCount = AtomicInteger(0)
        var callback: ((List<KnowledgeArticle>?, Throwable?) -> Unit)? = null
        val cachedArticle = MockData.initialPosts.firstOrNull()?.let {
            com.example.data.knowledge.MockKnowledgeRepository().articles.value.first()
        }!!

        val repo = FirestoreKnowledgeRepository(
            initialArticles = emptyList(),
            initialBookmarkedIds = emptySet(),
            firestoreProvider = { null },
            articlesListenerBinder = { _, onEvent ->
                attachCount.incrementAndGet()
                callback = onEvent
                ListenerRegistration { detachCount.incrementAndGet() }
            },
            hasSessionCheck = { it == "uid_know" }
        )

        repo.setActiveUserId("uid_know")
        callback?.invoke(listOf(cachedArticle), null)
        assertEquals(RepositoryLoadStatus.LOADED, repo.syncState.value.status)
        assertEquals(1, repo.articles.value.size)

        callback?.invoke(
            null,
            FirebaseFirestoreException("Denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)
        )
        assertEquals(RepositoryLoadStatus.ERROR, repo.syncState.value.status)
        assertTrue(repo.syncState.value.isPermissionDenied)
        assertNotNull(repo.repositoryError.value)
        assertEquals(1, detachCount.get())
        // Preserves previously loaded articles rather than blanking them
        assertEquals(1, repo.articles.value.size)

        repo.retry()
        assertEquals(2, attachCount.get())
        callback?.invoke(listOf(cachedArticle), null)
        assertEquals(RepositoryLoadStatus.LOADED, repo.syncState.value.status)
        assertNull(repo.repositoryError.value)
    }

    @Test
    fun clinicListener_detachesOnPermissionDeniedAndRetryAttachesExactlyOneListener() {
        val attachCount = AtomicInteger(0)
        val detachCount = AtomicInteger(0)
        var callback: ((List<Clinic>?, Throwable?) -> Unit)? = null

        val repo = FirestoreClinicRepository(
            firestoreProvider = { null },
            allowMockFallback = false,
            clinicsListenerBinder = { _, onEvent ->
                attachCount.incrementAndGet()
                callback = onEvent
                ListenerRegistration { detachCount.incrementAndGet() }
            },
            hasSessionCheck = { it == "uid_clinic" }
        )

        repo.setActiveUserId("uid_clinic")
        assertEquals(1, attachCount.get())
        assertEquals(RepositoryLoadStatus.LOADING, repo.syncState.value.status)

        // Calling retry while listener is already active must not attach a second listener
        repo.retry()
        assertEquals(1, attachCount.get())

        callback?.invoke(
            null,
            FirebaseFirestoreException("Permission denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)
        )
        assertEquals(1, detachCount.get())
        assertEquals(RepositoryLoadStatus.ERROR, repo.syncState.value.status)
        assertTrue(repo.syncState.value.isPermissionDenied)
        assertNotNull(repo.repositoryError.value)

        // Retry after detachment attaches exactly one listener
        repo.retry()
        assertEquals(2, attachCount.get())
        repo.retry()
        assertEquals(2, attachCount.get())

        callback?.invoke(emptyList(), null)
        assertEquals(RepositoryLoadStatus.LOADED, repo.syncState.value.status)
        assertNull(repo.repositoryError.value)
    }

    @Test
    fun repeatedErrorsAcrossRepositories_doNotGenerateDuplicateNotifications() = runBlocking {
        var chatCb: ((List<Conversation>?, Throwable?) -> Unit)? = null
        var knowCb: ((List<KnowledgeArticle>?, Throwable?) -> Unit)? = null
        var clinicCb: ((List<Clinic>?, Throwable?) -> Unit)? = null

        val chatRepo = FirestoreChatRepository(
            initialChats = emptyList(),
            firestoreProvider = { null },
            conversationsListenerBinder = { _, _, cb ->
                chatCb = cb
                ListenerRegistration {}
            },
            hasSessionCheck = { true }
        )
        val knowRepo = FirestoreKnowledgeRepository(
            initialArticles = emptyList(),
            initialBookmarkedIds = emptySet(),
            firestoreProvider = { null },
            articlesListenerBinder = { _, cb ->
                knowCb = cb
                ListenerRegistration {}
            },
            hasSessionCheck = { true }
        )
        val clinicRepo = FirestoreClinicRepository(
            firestoreProvider = { null },
            allowMockFallback = false,
            clinicsListenerBinder = { _, cb ->
                clinicCb = cb
                ListenerRegistration {}
            },
            hasSessionCheck = { true }
        )

        val user = User(id = "uid_dedup", name = "Dr. Dedup")
        val authRepo = FirebaseAuthRepository(
            firebaseClient = FakeAuthClient(FakeFbUser(uid = "uid_dedup")),
            userRepository = ScriptedUserRepo { Result.success(user) }
        )
        val vetoRepo = VetoRepository(
            authRepository = authRepo,
            userRepository = ScriptedUserRepo { Result.success(user) },
            chatRepository = chatRepo,
            knowledgeRepository = knowRepo,
            clinicRepository = clinicRepo,
            isProductionMode = true
        )

        val emittedErrors = mutableListOf<String>()
        val collectJob = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            vetoRepo.repositoryErrors.collect { emittedErrors.add(it) }
        }

        delay(200)
        val permError = FirebaseFirestoreException("Denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)
        chatCb?.invoke(null, permError)
        knowCb?.invoke(null, permError)
        clinicCb?.invoke(null, permError)
        delay(150)

        assertEquals(1, emittedErrors.size)

        // Distinct network error category still emits once
        val netError = FirebaseFirestoreException("Unavailable", FirebaseFirestoreException.Code.UNAVAILABLE)
        chatCb?.invoke(null, netError)
        knowCb?.invoke(null, netError)
        delay(150)

        assertEquals(2, emittedErrors.size)
        collectJob.cancel()
    }

    @Test
    fun ownerRbacAndVerificationBehavior_remainsUnchanged() = runBlocking {
        val ownerDbUser = User(
            id = "uid_owner",
            name = "Dr. Owner",
            email = "owner@veto.eg",
            verificationStatus = VerificationStatus.VERIFIED,
            appRole = AppRole.VETERINARIAN
        )
        val authRepo = FirebaseAuthRepository(
            firebaseClient = FakeAuthClient(
                FakeFbUser(
                    uid = "uid_owner",
                    claims = mapOf("owner" to true, "role" to "OWNER", "verified" to true)
                )
            ),
            userRepository = ScriptedUserRepo { Result.success(ownerDbUser) }
        )
        delay(150)

        val resolved = authRepo.currentUser.value!!
        assertEquals(AppRole.OWNER, resolved.appRole)
        assertTrue(resolved.isOwnerClaim)
        assertTrue(RolePermissionMatrix.canAccessAdminDashboard(resolved))
        assertTrue(RolePermissionMatrix.hasPermission(resolved, Permission.MANAGE_ADMINS_MODERATORS))

        // Spoofed Firestore role without Auth claim is downgraded back to Veterinarian
        val spoofedUser = ownerDbUser.copy(id = "uid_spoof", appRole = AppRole.OWNER)
        val spoofAuth = FirebaseAuthRepository(
            firebaseClient = FakeAuthClient(FakeFbUser(uid = "uid_spoof", claims = emptyMap())),
            userRepository = ScriptedUserRepo { Result.success(spoofedUser) }
        )
        delay(150)
        val resolvedSpoof = spoofAuth.currentUser.value!!
        assertEquals(AppRole.VETERINARIAN, resolvedSpoof.appRole)
        assertFalse(RolePermissionMatrix.canAccessAdminDashboard(resolvedSpoof))
    }
}
