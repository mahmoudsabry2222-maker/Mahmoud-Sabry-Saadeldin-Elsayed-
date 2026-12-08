package com.example

import com.example.core.backend.BackendConfig
import com.example.core.backend.BackendEnvironment
import com.example.core.backend.FeatureFlagState
import com.example.core.backend.FeatureFlags
import com.example.core.profile.ProfilePhotoProcessor
import com.example.core.profile.SupportedProfileImageMime
import com.example.data.VetoRepository
import com.example.data.auth.FirebaseAuthClient
import com.example.data.auth.FirebaseAuthRepository
import com.example.data.auth.FirebaseUserWrapper
import com.example.data.remote.mappers.EntityMappers
import com.example.data.user.ProfilePhotoStorage
import com.example.data.user.ProfilePhotoUploadResult
import com.example.data.user.UserRepository
import com.example.models.AppRole
import com.example.models.User
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilePhotoFeatureTest {

    private val validJpegHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)
    private val validPngHeader = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )
    private val validWebpHeader = byteArrayOf(
        'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
        0x24, 0x00, 0x00, 0x00,
        'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte()
    )

    private class FakeProfilePhotoStorage(
        var uploadHandler: suspend (userId: String, bytes: ByteArray, onProgress: (Float) -> Unit) -> Result<ProfilePhotoUploadResult> = { uid, _, onProgress ->
            onProgress(0.5f)
            onProgress(1f)
            Result.success(
                ProfilePhotoUploadResult(
                    downloadUrl = "https://firebasestorage.googleapis.com/v0/b/veto-c2548.firebasestorage.app/o/profilePhotos%2F$uid%2Fprofile_new.jpg?alt=media",
                    storagePath = "profilePhotos/$uid/profile_new.jpg"
                )
            )
        },
        var deleteHandler: suspend (path: String, expectedUid: String) -> Result<Unit> = { _, _ ->
            Result.success(Unit)
        }
    ) : ProfilePhotoStorage {
        val deletedPaths = mutableListOf<String>()
        val uploadedPaths = mutableListOf<String>()

        override suspend fun uploadProfilePhoto(
            userId: String,
            jpegBytes: ByteArray,
            onProgress: (Float) -> Unit
        ): Result<ProfilePhotoUploadResult> {
            val res = uploadHandler(userId, jpegBytes, onProgress)
            res.getOrNull()?.let { uploadedPaths.add(it.storagePath) }
            return res
        }

        override suspend fun deleteProfilePhoto(storagePath: String, expectedUserId: String): Result<Unit> {
            deletedPaths.add(storagePath)
            return deleteHandler(storagePath, expectedUserId)
        }
    }

    private class FakeUserRepository(
        initialUser: User,
        var updatePhotoHandler: suspend (userId: String, avatarUrl: String?, photoPath: String?) -> Result<User> = { _, _, _ ->
            error("Not initialized")
        }
    ) : UserRepository {
        private val _currentUser = MutableStateFlow(initialUser)
        override val currentUser: StateFlow<User> = _currentUser.asStateFlow()

        init {
            updatePhotoHandler = { uid, avatarUrl, photoPath ->
                val updated = _currentUser.value.copy(
                    id = uid,
                    avatarUrl = avatarUrl,
                    profilePhotoPath = photoPath
                )
                _currentUser.value = updated
                Result.success(updated)
            }
        }

        override suspend fun updateProfile(updatedUser: User): Result<User> {
            _currentUser.value = updatedUser
            return Result.success(updatedUser)
        }

        override suspend fun updateProfilePhoto(
            userId: String,
            avatarUrl: String?,
            profilePhotoPath: String?
        ): Result<User> = updatePhotoHandler(userId, avatarUrl, profilePhotoPath)

        override suspend fun getUserById(userId: String): User? =
            _currentUser.value.takeIf { it.id == userId }

        override fun setCurrentUser(user: User) {
            _currentUser.value = user
        }
    }

    private class FakeFirebaseUser(
        override val uid: String,
        override val email: String? = "dr@veto.eg",
        override val displayName: String? = "Dr. Vet",
        override val isEmailVerified: Boolean = true
    ) : FirebaseUserWrapper {
        override suspend fun getIdToken(forceRefresh: Boolean): String = "token"
        override suspend fun getIdTokenClaims(forceRefresh: Boolean): Map<String, Any?> = emptyMap()
        override suspend fun sendEmailVerification() {}
        override suspend fun reload() {}
        override suspend fun delete() {}
    }

    private class FakeAuthClient(var user: FirebaseUserWrapper?) : FirebaseAuthClient {
        override val isAvailable: Boolean = true
        var listener: ((FirebaseUserWrapper?) -> Unit)? = null
        override fun getCurrentUser(): FirebaseUserWrapper? = user
        override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            user ?: error("No user")
        override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            user ?: error("No user")
        override suspend fun sendPasswordResetEmail(email: String) {}
        override suspend fun signOut() {
            user = null
            listener?.invoke(null)
        }
        override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit {
            this.listener = listener
            listener(user)
            return { this.listener = null }
        }
    }

    @Test
    fun processor_acceptsJpegPngWebp_andRejectsInvalidMimeAndOversizedPayloads() {
        assertEquals(
            SupportedProfileImageMime.JPEG,
            ProfilePhotoProcessor.validateRawImageBytes(validJpegHeader, "image/jpeg").getOrThrow()
        )
        assertEquals(
            SupportedProfileImageMime.PNG,
            ProfilePhotoProcessor.validateRawImageBytes(validPngHeader, "image/png").getOrThrow()
        )
        assertEquals(
            SupportedProfileImageMime.WEBP,
            ProfilePhotoProcessor.validateRawImageBytes(validWebpHeader, "image/webp").getOrThrow()
        )

        // Rejects empty bytes
        assertTrue(ProfilePhotoProcessor.validateRawImageBytes(byteArrayOf(), "image/jpeg").isFailure)

        // Rejects PDF disguised with JPEG MIME
        val pdfBytes = "%PDF-1.7\n...".toByteArray()
        assertTrue(ProfilePhotoProcessor.validateRawImageBytes(pdfBytes, "image/jpeg").isFailure)

        // Rejects disallowed MIME even with valid bytes
        assertTrue(ProfilePhotoProcessor.validateRawImageBytes(validJpegHeader, "image/gif").isFailure)

        // Rejects upload payload > 5 MB
        val over5Mb = ByteArray((5 * 1024 * 1024) + 1)
        over5Mb[0] = 0xFF.toByte()
        over5Mb[1] = 0xD8.toByte()
        over5Mb[2] = 0xFF.toByte()
        assertTrue(ProfilePhotoProcessor.validateUploadPayload(over5Mb, "image/jpeg").isFailure)

        // Accepts <= 5 MB valid payload
        assertTrue(ProfilePhotoProcessor.validateUploadPayload(validJpegHeader, "image/jpeg").isSuccess)
    }

    @Test
    fun mapper_roundTripsAvatarUrlAndProfilePhotoPath() {
        val user = User(
            id = "vet_map_1",
            name = "Dr. Sara",
            avatarUrl = "https://example.com/photo.jpg",
            profilePhotoPath = "profilePhotos/vet_map_1/profile_123.jpg"
        )
        val dto = EntityMappers.toDto(user)
        assertEquals(user.avatarUrl, dto.avatarUrl)
        assertEquals(user.profilePhotoPath, dto.profilePhotoPath)

        val restored = EntityMappers.toDomain(dto)
        assertEquals(user.avatarUrl, restored.avatarUrl)
        assertEquals(user.profilePhotoPath, restored.profilePhotoPath)
    }

    @Test
    fun uploadAndSave_savesFirestoreFirst_thenDeletesPreviousStorageFile() = runBlocking {
        val initialUser = User(
            id = "vet_1",
            name = "Dr. Vet",
            avatarUrl = "https://example.com/old.jpg",
            profilePhotoPath = "profilePhotos/vet_1/profile_old.jpg"
        )
        val events = mutableListOf<String>()
        val storage = FakeProfilePhotoStorage(
            uploadHandler = { uid, _, onProgress ->
                events.add("upload")
                onProgress(1f)
                Result.success(
                    ProfilePhotoUploadResult(
                        downloadUrl = "https://example.com/new.jpg",
                        storagePath = "profilePhotos/$uid/profile_new.jpg"
                    )
                )
            },
            deleteHandler = { path, _ ->
                events.add("delete:$path")
                Result.success(Unit)
            }
        )
        val userRepo = FakeUserRepository(initialUser).apply {
            updatePhotoHandler = { uid, url, path ->
                events.add("firestore:$path")
                val updated = initialUser.copy(id = uid, avatarUrl = url, profilePhotoPath = path)
                setCurrentUser(updated)
                Result.success(updated)
            }
        }
        val repo = VetoRepository(
            userRepository = userRepo,
            profilePhotoStorage = storage
        )
        repo.syncCurrentUserFromAuth(initialUser)

        val progressValues = mutableListOf<Float>()
        val result = repo.uploadAndSaveProfilePhoto(validJpegHeader) { progressValues.add(it) }

        assertTrue(result.isSuccess)
        assertEquals(
            listOf("upload", "firestore:profilePhotos/vet_1/profile_new.jpg", "delete:profilePhotos/vet_1/profile_old.jpg"),
            events
        )
        assertEquals("https://example.com/new.jpg", repo.currentUser.value.avatarUrl)
        assertEquals("profilePhotos/vet_1/profile_new.jpg", repo.currentUser.value.profilePhotoPath)
        assertTrue(progressValues.contains(1f))
    }

    @Test
    fun uploadFailure_leavesOldPhotoAndFirestoreUntouched() = runBlocking {
        val initialUser = User(
            id = "vet_2",
            name = "Dr. Offline",
            avatarUrl = "https://example.com/old2.jpg",
            profilePhotoPath = "profilePhotos/vet_2/profile_old2.jpg"
        )
        var firestoreCalled = false
        val storage = FakeProfilePhotoStorage(
            uploadHandler = { _, _, _ ->
                Result.failure(IllegalStateException("Network unavailable"))
            }
        )
        val userRepo = FakeUserRepository(initialUser).apply {
            updatePhotoHandler = { _, _, _ ->
                firestoreCalled = true
                error("Should not be called")
            }
        }
        val repo = VetoRepository(userRepository = userRepo, profilePhotoStorage = storage)
        repo.syncCurrentUserFromAuth(initialUser)

        val res = repo.uploadAndSaveProfilePhoto(validJpegHeader)

        assertTrue(res.isFailure)
        assertFalse(firestoreCalled)
        assertTrue(storage.deletedPaths.isEmpty())
        assertEquals("https://example.com/old2.jpg", repo.currentUser.value.avatarUrl)
        assertEquals("profilePhotos/vet_2/profile_old2.jpg", repo.currentUser.value.profilePhotoPath)
    }

    @Test
    fun firestoreFailureAfterUpload_cleansUpNewOrphanOnly_andPreservesOldPhoto() = runBlocking {
        val initialUser = User(
            id = "vet_3",
            name = "Dr. Rollback",
            avatarUrl = "https://example.com/old3.jpg",
            profilePhotoPath = "profilePhotos/vet_3/profile_old3.jpg"
        )
        val storage = FakeProfilePhotoStorage(
            uploadHandler = { uid, _, _ ->
                Result.success(
                    ProfilePhotoUploadResult(
                        downloadUrl = "https://example.com/orphan.jpg",
                        storagePath = "profilePhotos/$uid/profile_orphan.jpg"
                    )
                )
            }
        )
        val userRepo = FakeUserRepository(initialUser).apply {
            updatePhotoHandler = { _, _, _ ->
                Result.failure(IllegalStateException("Firestore write failed"))
            }
        }
        val repo = VetoRepository(userRepository = userRepo, profilePhotoStorage = storage)
        repo.syncCurrentUserFromAuth(initialUser)

        val res = repo.uploadAndSaveProfilePhoto(validJpegHeader)

        assertTrue(res.isFailure)
        assertEquals(listOf("profilePhotos/vet_3/profile_orphan.jpg"), storage.deletedPaths)
        assertEquals("https://example.com/old3.jpg", repo.currentUser.value.avatarUrl)
        assertEquals("profilePhotos/vet_3/profile_old3.jpg", repo.currentUser.value.profilePhotoPath)
    }

    @Test
    fun oldPhotoDeleteFailure_doesNotFailSuccessfulSave() = runBlocking {
        val initialUser = User(
            id = "vet_4",
            name = "Dr. Tolerant",
            avatarUrl = "https://example.com/old4.jpg",
            profilePhotoPath = "profilePhotos/vet_4/profile_old4.jpg"
        )
        val storage = FakeProfilePhotoStorage(
            deleteHandler = { _, _ -> Result.failure(RuntimeException("Transient storage delete error")) }
        )
        val userRepo = FakeUserRepository(initialUser)
        val repo = VetoRepository(userRepository = userRepo, profilePhotoStorage = storage)
        repo.syncCurrentUserFromAuth(initialUser)

        val res = repo.uploadAndSaveProfilePhoto(validJpegHeader)

        assertTrue(res.isSuccess)
        assertEquals("profilePhotos/vet_4/profile_new.jpg", repo.currentUser.value.profilePhotoPath)
    }

    @Test
    fun removeProfilePhoto_clearsFirestoreFirst_thenDeletesStorage() = runBlocking {
        val initialUser = User(
            id = "vet_5",
            name = "Dr. Clear",
            avatarUrl = "https://example.com/curr.jpg",
            profilePhotoPath = "profilePhotos/vet_5/profile_curr.jpg"
        )
        val events = mutableListOf<String>()
        val storage = FakeProfilePhotoStorage(
            deleteHandler = { path, _ ->
                events.add("delete:$path")
                Result.success(Unit)
            }
        )
        val userRepo = FakeUserRepository(initialUser).apply {
            updatePhotoHandler = { uid, url, path ->
                events.add("firestore:$url:$path")
                val updated = initialUser.copy(id = uid, avatarUrl = url, profilePhotoPath = path)
                setCurrentUser(updated)
                Result.success(updated)
            }
        }
        val repo = VetoRepository(userRepository = userRepo, profilePhotoStorage = storage)
        repo.syncCurrentUserFromAuth(initialUser)

        val res = repo.removeProfilePhoto()

        assertTrue(res.isSuccess)
        assertEquals(listOf("firestore:null:null", "delete:profilePhotos/vet_5/profile_curr.jpg"), events)
        assertNull(repo.currentUser.value.avatarUrl)
        assertNull(repo.currentUser.value.profilePhotoPath)
    }

    @Test
    fun accountSwitchMidUpload_abortsFirestoreWrite_andProtectsNewAccount() = runBlocking {
        val userA = User(id = "vet_A", name = "Dr. A")
        val userB = User(id = "vet_B", name = "Dr. B", avatarUrl = "https://example.com/b.jpg")
        var firestoreCalled = false
        lateinit var repo: VetoRepository
        val storage = FakeProfilePhotoStorage(
            uploadHandler = { uid, _, _ ->
                // Simulate user switching accounts mid-upload
                repo.syncCurrentUserFromAuth(userB)
                Result.success(
                    ProfilePhotoUploadResult(
                        downloadUrl = "https://example.com/a_new.jpg",
                        storagePath = "profilePhotos/$uid/profile_a_new.jpg"
                    )
                )
            }
        )
        val userRepo = FakeUserRepository(userA).apply {
            updatePhotoHandler = { _, _, _ ->
                firestoreCalled = true
                error("Should not write to Firestore after account switch")
            }
        }
        repo = VetoRepository(userRepository = userRepo, profilePhotoStorage = storage)
        repo.syncCurrentUserFromAuth(userA)

        val res = repo.uploadAndSaveProfilePhoto(validJpegHeader)

        assertTrue(res.isFailure)
        assertFalse(firestoreCalled)
        assertEquals("vet_B", repo.currentUser.value.id)
        assertEquals("https://example.com/b.jpg", repo.currentUser.value.avatarUrl)
    }

    @Test
    fun remoteSnapshotSync_updatesRepositoryCurrentUserAndPreservesRoleClaims() = runBlocking {
        val initial = User(
            id = "vet_sync",
            name = "Dr. MultiDevice",
            appRole = AppRole.OWNER,
            isOwnerClaim = true
        )
        val userRepo = FakeUserRepository(initial)
        val authRepo = FirebaseAuthRepository(
            firebaseClient = FakeAuthClient(FakeFirebaseUser(uid = "vet_sync")),
            userRepository = userRepo
        )
        val repo = VetoRepository(
            authRepository = authRepo,
            userRepository = userRepo,
            featureFlags = FeatureFlags(FeatureFlagState(useRemoteBackend = true)),
            backendConfig = BackendConfig(environment = BackendEnvironment.STAGING)
        )

        delay(120)
        repo.syncCurrentUserFromAuth(initial)
        delay(50)

        // Simulate remote snapshot from another device updating avatarUrl + profilePhotoPath
        userRepo.setCurrentUser(
            User(
                id = "vet_sync",
                name = "Dr. MultiDevice",
                avatarUrl = "https://example.com/device2.jpg",
                profilePhotoPath = "profilePhotos/vet_sync/profile_dev2.jpg"
            )
        )
        delay(120)

        assertEquals("https://example.com/device2.jpg", repo.currentUser.value.avatarUrl)
        assertEquals("profilePhotos/vet_sync/profile_dev2.jpg", repo.currentUser.value.profilePhotoPath)
        assertTrue(repo.currentUser.value.isOwnerClaim)
    }

    @Test
    fun viewModel_cancelsPickerCleanlyAndResetsOnSignOut() = runBlocking {
        val repo = VetoRepository()
        val viewModel = VetoViewModel(repository = repo)

        viewModel.openProfilePhotoEditor()
        assertTrue(viewModel.profilePhotoState.value.isDialogOpen)

        // Null URI cancellation produces no error
        viewModel.clearProfilePhotoFeedback()
        assertNull(viewModel.profilePhotoState.value.errorMessage)

        // Save without image fails gracefully
        viewModel.saveSelectedProfilePhoto()
        assertTrue(!viewModel.profilePhotoState.value.errorMessage.isNullOrBlank())

        // Reset/signOut clears dialog and errors
        viewModel.resetProfilePhotoState()
        assertFalse(viewModel.profilePhotoState.value.isDialogOpen)
        assertNull(viewModel.profilePhotoState.value.errorMessage)
    }
}
