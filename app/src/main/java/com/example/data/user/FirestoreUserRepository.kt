package com.example.data.user

import com.example.core.logging.VetoLogger
import com.example.data.MockData
import com.example.data.remote.dto.UserDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreDatabaseProvider
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.remote.firebase.RepositorySyncState
import com.example.data.remote.mappers.EntityMappers
import com.example.data.sync.PendingOperation
import com.example.data.sync.SyncManager
import com.example.models.User
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Production Firebase Firestore-backed implementation of UserRepository.
 * Uses Firebase UID == User.id as the canonical document ID in 'users' collection.
 */
class FirestoreUserRepository(
    initialUser: User = MockData.currentUser,
    private val firestoreProvider: () -> FirebaseFirestore? = {
        FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val syncManager: SyncManager? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val userListenerBinder: ((FirebaseFirestore?, String, (User?, Boolean, Throwable?) -> Unit) -> ListenerRegistration)? = null,
    private val hasSessionCheck: (String) -> Boolean = FirestoreAuthGuard::hasActiveSessionFor
) : UserRepository {

    private val tag = "FirestoreUserRepo"
    private val _currentUser = MutableStateFlow(initialUser)
    override val currentUser: StateFlow<User> = _currentUser.asStateFlow()

    private val localUserCache = ConcurrentHashMap<String, User>().apply {
        if (initialUser.id.isNotBlank()) {
            put(initialUser.id, initialUser)
        }
    }

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private val _syncState = MutableStateFlow(RepositorySyncState())
    val syncState: StateFlow<RepositorySyncState> = _syncState.asStateFlow()

    private var listeningUserId: String = ""
    private var userListener: ListenerRegistration? = null
    private val scope = CoroutineScope(ioDispatcher)

    init {
        attachUserListener(initialUser.id)
    }

    fun retry() {
        val targetId = listeningUserId.ifBlank { _currentUser.value.id }
        if (targetId.isBlank() || !hasSessionCheck(targetId)) return
        if (userListener != null) return
        _repositoryError.value = null
        attachUserListener(targetId)
    }

    private fun attachUserListener(userId: String) {
        if (userId.isBlank() || !hasSessionCheck(userId)) {
            cleanup()
            _syncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
            return
        }
        if (listeningUserId == userId && userListener != null) return
        userListener?.remove()
        userListener = null
        listeningUserId = userId
        val customBinder = userListenerBinder
        val firestore = firestoreProvider()
        if (customBinder == null && firestore == null) return
        _syncState.value = RepositorySyncState.loading()

        val onEvent: (User?, Boolean, Throwable?) -> Unit = { mapped, exists, error ->
            if (error != null) {
                val msg = FirestoreAuthGuard.handleListenerError(tag, "User", error, userId) {
                    userListener?.remove()
                    userListener = null
                }
                _repositoryError.value = msg
                _syncState.value = RepositorySyncState.fromError(error, msg)
            } else {
                _repositoryError.value = null
                _syncState.value = RepositorySyncState.loaded()
                if (exists && mapped != null) {
                    val prev = _currentUser.value
                    val user = if (prev.id == mapped.id) {
                        val claimRole = when {
                            prev.isOwnerClaim -> com.example.models.AppRole.OWNER
                            prev.isAdminClaim -> com.example.models.AppRole.ADMIN
                            prev.isModeratorClaim -> com.example.models.AppRole.MODERATOR
                            else -> mapped.appRole
                        }
                        mapped.copy(
                            appRole = claimRole,
                            isOwnerClaim = prev.isOwnerClaim,
                            isAdminClaim = prev.isAdminClaim,
                            isModeratorClaim = prev.isModeratorClaim,
                            isBadgeReviewerClaim = prev.isBadgeReviewerClaim,
                            isDistinguishedCommitteeClaim = prev.isDistinguishedCommitteeClaim
                        )
                    } else {
                        mapped
                    }
                    _currentUser.value = user
                    localUserCache[user.id] = user
                    VetoLogger.i(tag, "Realtime user profile updated for ${user.id}")
                }
            }
        }

        try {
            userListener = customBinder?.invoke(firestore, userId, onEvent)
                ?: firestore!!.collection(FirestoreCollections.USERS)
                    .document(userId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            onEvent(null, false, error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            if (snapshot.exists()) {
                                val parsed = parseUserSnapshotSafely(snapshot)
                                if (parsed.usedFallbackMapper) {
                                    VetoLogger.w(
                                        tag,
                                        "Recovered realtime /users/${snapshot.id} document via safe schema mapper (${parsed.fallbackReason})"
                                    )
                                }
                                onEvent(EntityMappers.toDomain(parsed.dto), true, null)
                            } else {
                                onEvent(null, false, null)
                            }
                        }
                    }
        } catch (e: Throwable) {
            val msg = FirestoreAuthGuard.handleListenerError(tag, "User", e, userId) {
                userListener?.remove()
                userListener = null
            }
            _repositoryError.value = msg
            _syncState.value = RepositorySyncState.fromError(e, msg)
        }
    }

    override suspend fun updateProfile(updatedUser: User): Result<User> = withContext(ioDispatcher) {
        if (updatedUser.id.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Cannot update profile without an authenticated user ID."))
        }
        val previous = _currentUser.value
        _currentUser.value = updatedUser
        localUserCache[updatedUser.id] = updatedUser

        val firestore = firestoreProvider()
        if (firestore == null) {
            VetoLogger.i(tag, "Firestore unavailable, updated profile locally: ${updatedUser.id}")
            return@withContext Result.success(updatedUser)
        }

        try {
            val docRef = firestore.collection(FirestoreCollections.USERS).document(updatedUser.id)
            val existingSnapshot = docRef.get().await()
            if (existingSnapshot.exists()) {
                val editableUpdates = hashMapOf<String, Any?>(
                    "name" to updatedUser.name,
                    "title" to updatedUser.title,
                    "email" to updatedUser.email,
                    "specialty" to updatedUser.specialty,
                    "avatarUrl" to updatedUser.avatarUrl,
                    "profilePhotoPath" to updatedUser.profilePhotoPath,
                    "clinicAffiliation" to updatedUser.clinicName,
                    "yearsExperience" to updatedUser.experienceYears,
                    "bio" to updatedUser.bio,
                    "location" to updatedUser.location,
                    "education" to listOf(updatedUser.education).filter { it.isNotBlank() },
                    "certifications" to updatedUser.certifications,
                    "languages" to updatedUser.languages
                )
                docRef.update(editableUpdates).await()
            } else {
                val dto = sanitizeDtoForInitialCreate(EntityMappers.toDto(updatedUser))
                docRef.set(dto).await()
            }

            VetoLogger.i(tag, "Successfully updated user document in Firestore: ${updatedUser.id}")
            Result.success(updatedUser)
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Failed to update user profile in Firestore: ${e.message}", e)
            val backendError = FirestoreErrorMapper.mapException(e, "User", updatedUser.id)
            val msg = backendError.userFriendlyMessage()
            _repositoryError.value = msg
            if (previous.id == updatedUser.id) {
                _currentUser.value = previous
                localUserCache[previous.id] = previous
            }

            syncManager?.enqueuePendingOperation(
                PendingOperation(
                    entityType = "user",
                    entityId = updatedUser.id,
                    action = "UPDATE_PROFILE",
                    payloadJson = "{\"name\":\"${updatedUser.name}\",\"email\":\"${updatedUser.email}\"}"
                )
            )

            Result.failure(Exception(msg, e))
        }
    }

    override suspend fun updateProfilePhoto(
        userId: String,
        avatarUrl: String?,
        profilePhotoPath: String?
    ): Result<User> = withContext(ioDispatcher) {
        if (userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Cannot update profile photo without an authenticated user ID."))
        }
        val current = _currentUser.value
        if (current.id != userId) {
            return@withContext Result.failure(IllegalStateException("Authenticated user session changed."))
        }

        val updated = current.copy(
            avatarUrl = avatarUrl,
            profilePhotoPath = profilePhotoPath
        )

        val firestore = firestoreProvider()
            ?: return@withContext Result.failure(IllegalStateException("Cloud database is unavailable right now. Please try again when online."))

        try {
            val docRef = firestore.collection(FirestoreCollections.USERS).document(userId)
            val existingSnapshot = docRef.get().await()
            if (existingSnapshot.exists()) {
                val photoUpdates = hashMapOf<String, Any?>(
                    "avatarUrl" to avatarUrl,
                    "profilePhotoPath" to profilePhotoPath
                )
                docRef.update(photoUpdates).await()
            } else {
                val dto = sanitizeDtoForInitialCreate(EntityMappers.toDto(updated))
                docRef.set(dto).await()
            }

            if (_currentUser.value.id == userId) {
                _currentUser.value = updated
                localUserCache[userId] = updated
            }
            VetoLogger.i(tag, "Successfully updated profile photo fields in Firestore: $userId")
            Result.success(updated)
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Failed to update profile photo in Firestore: ${e.message}", e)
            val backendError = FirestoreErrorMapper.mapException(e, "User", userId)
            val msg = backendError.userFriendlyMessage()
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        }
    }

    override suspend fun getUserById(userId: String): User? {
        return fetchUserByIdResult(userId, forceRefresh = false).getOrNull()
    }

    override suspend fun fetchUserByIdResult(userId: String): Result<User?> {
        return fetchUserByIdResult(userId, forceRefresh = false)
    }

    override suspend fun fetchUserByIdResult(userId: String, forceRefresh: Boolean): Result<User?> = withContext(ioDispatcher) {
        if (userId.isBlank()) return@withContext Result.success(null)
        if (!forceRefresh) {
            localUserCache[userId]?.let { return@withContext Result.success(it) }
        }

        val firestore = firestoreProvider()
            ?: return@withContext Result.failure(IllegalStateException("Cloud database is currently unavailable."))
        try {
            val snapshot = firestore.collection(FirestoreCollections.USERS)
                .document(userId)
                .get()
                .await()

            if (snapshot.exists()) {
                val parsed = parseUserSnapshotSafely(snapshot)
                if (parsed.usedFallbackMapper) {
                    VetoLogger.w(
                        tag,
                        "Recovered /users/$userId document via safe schema mapper (${parsed.fallbackReason})"
                    )
                }
                val user = EntityMappers.toDomain(parsed.dto)
                localUserCache[userId] = user
                return@withContext Result.success(user)
            }
            localUserCache.remove(userId)
            Result.success(null)
        } catch (e: Throwable) {
            if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                VetoLogger.w(tag, "Read restricted for user $userId: ${e.message}")
            } else {
                VetoLogger.e(tag, "Failed to fetch user $userId from Firestore: ${e.message}", e)
            }
            Result.failure(e)
        }
    }

    override fun setCurrentUser(user: User) {
        if (_currentUser.value != user) {
            _currentUser.value = user
        }
        if (user.id.isNotBlank()) {
            localUserCache[user.id] = user
            attachUserListener(user.id)
        } else {
            clearSessionCache()
            cleanup()
        }
    }

    override fun clearSessionCache() {
        localUserCache.clear()
        _repositoryError.value = null
    }

    fun cleanup() {
        listeningUserId = ""
        userListener?.remove()
        userListener = null
        _syncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
    }

    companion object {
        private val CREATE_RULE_DISALLOWED_ROLES = setOf(
            "OWNER", "ADMIN", "STAFF", "MODERATOR", "SPECIALIST", "TRAINER"
        )

        internal fun sanitizeDtoForInitialCreate(dto: UserDto): UserDto {
            val normalizedRole = dto.role.trim().uppercase()
            val normalizedAppRole = dto.appRole?.trim()?.uppercase().orEmpty()
            val safeAppRole = if (normalizedAppRole.isBlank() || normalizedAppRole in CREATE_RULE_DISALLOWED_ROLES) {
                if (normalizedRole == "TRAINER") "TRAINING_PROVIDER" else "VETERINARIAN"
            } else {
                normalizedAppRole
            }
            val safeRole = if (normalizedRole.isBlank() || normalizedRole in CREATE_RULE_DISALLOWED_ROLES) {
                safeAppRole
            } else {
                normalizedRole
            }
            return dto.copy(
                role = safeRole,
                appRole = safeAppRole,
                professionalType = dto.professionalType?.takeIf { it.isNotBlank() } ?: dto.role,
                isBadgeReviewerClaim = false,
                isDistinguishedCommitteeClaim = false,
                professionalBadges = emptyList(),
                verifiedSpecialties = emptyList()
            )
        }

        internal data class ParsedUserDto(
            val dto: UserDto,
            val usedFallbackMapper: Boolean = false,
            val fallbackReason: String? = null
        )

        internal fun parseUserSnapshotSafely(snapshot: DocumentSnapshot): ParsedUserDto {
            val directAttempt = runCatching { snapshot.toObject(UserDto::class.java) }
            val directDto = directAttempt.getOrNull()
            if (directDto != null) {
                val fixedId = directDto.id.ifBlank { snapshot.id }
                return ParsedUserDto(
                    dto = if (fixedId != directDto.id) directDto.copy(id = fixedId) else directDto,
                    usedFallbackMapper = fixedId != directDto.id,
                    fallbackReason = if (fixedId != directDto.id) "blank_or_missing_id" else null
                )
            }
            val rawData = snapshot.data.orEmpty()
            val err = directAttempt.exceptionOrNull()
            val reason = err?.let { "${it::class.java.simpleName}: ${it.message?.take(80) ?: ""}" }
                ?: "null_toObject"
            return ParsedUserDto(
                dto = parseUserDtoFromMap(snapshot.id, rawData),
                usedFallbackMapper = true,
                fallbackReason = reason
            )
        }

        fun parseUserDtoFromMap(docId: String, data: Map<String, Any?>): UserDto {
            fun asNonBlankString(vararg keys: String): String? {
                for (k in keys) {
                    val v = data[k] ?: continue
                    val str = v.toString().trim()
                    if (str.isNotEmpty() && !str.equals("null", ignoreCase = true)) return str
                }
                return null
            }

            fun asString(default: String, vararg keys: String): String =
                asNonBlankString(*keys) ?: default

            fun asBoolean(default: Boolean, vararg keys: String): Boolean {
                for (k in keys) {
                    val v = data[k] ?: continue
                    when (v) {
                        is Boolean -> return v
                        is Number -> return v.toInt() != 0
                        is String -> {
                            if (v.equals("true", ignoreCase = true)) return true
                            if (v.equals("false", ignoreCase = true)) return false
                        }
                    }
                }
                return default
            }

            fun asInt(default: Int, vararg keys: String): Int {
                for (k in keys) {
                    val v = data[k] ?: continue
                    when (v) {
                        is Number -> return v.toInt()
                        is String -> v.trim().toIntOrNull()?.let { return it }
                    }
                }
                return default
            }

            fun asLongOrNull(vararg keys: String): Long? {
                for (k in keys) {
                    val v = data[k] ?: continue
                    when (v) {
                        is Long -> return v
                        is Number -> return v.toLong()
                        is Timestamp -> return v.toDate().time
                        is String -> v.trim().toLongOrNull()?.let { return it }
                    }
                }
                return null
            }

            fun asStringList(vararg keys: String): List<String> {
                for (k in keys) {
                    val v = data[k] ?: continue
                    when (v) {
                        is Iterable<*> -> return v.mapNotNull { item ->
                            item?.toString()?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                        }
                        is String -> {
                            val trimmed = v.trim()
                            if (trimmed.isNotEmpty()) {
                                return trimmed.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            }
                            return emptyList()
                        }
                    }
                }
                return emptyList()
            }

            @Suppress("UNCHECKED_CAST")
            val rawBadgeMaps = (data["professionalBadges"] as? Iterable<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                ?: emptyList()
            val parsedBadges = rawBadgeMaps.map { m ->
                com.example.data.remote.dto.ProfessionalBadgeDto(
                    badgeId = (m["badgeId"] as? String).orEmpty(),
                    type = (m["type"] as? String) ?: "VERIFIED_VETERINARIAN",
                    publicTitleEn = (m["publicTitleEn"] as? String).orEmpty(),
                    publicTitleAr = (m["publicTitleAr"] as? String).orEmpty(),
                    status = (m["status"] as? String) ?: "PENDING",
                    issuingAuthorityOrInstitution = (m["issuingAuthorityOrInstitution"] as? String).orEmpty(),
                    verifiedSpecialty = m["verifiedSpecialty"] as? String,
                    faculty = m["faculty"] as? String,
                    department = m["department"] as? String,
                    academicPosition = m["academicPosition"] as? String,
                    criteria = m["criteria"] as? String,
                    decisionRationale = m["decisionRationale"] as? String,
                    issuedAtMillis = (m["issuedAtMillis"] as? Number)?.toLong() ?: 0L,
                    expiresAtMillis = (m["expiresAtMillis"] as? Number)?.toLong(),
                    lastReverifiedAtMillis = (m["lastReverifiedAtMillis"] as? Number)?.toLong(),
                    nextReverificationAtMillis = (m["nextReverificationAtMillis"] as? Number)?.toLong(),
                    reviewerUid = (m["reviewerUid"] as? String).orEmpty(),
                    auditHistoryCount = (m["auditHistoryCount"] as? Number)?.toInt() ?: 0
                )
            }

            return UserDto(
                id = asNonBlankString("id") ?: docId,
                name = asString("", "name", "displayName", "fullName"),
                title = asString("", "title"),
                email = asString("", "email"),
                role = asString("VETERINARIAN", "role"),
                verified = asBoolean(false, "verified", "isVerified"),
                specialty = asNonBlankString("specialty"),
                avatarUrl = asNonBlankString("avatarUrl", "photoUrl"),
                profilePhotoPath = asNonBlankString("profilePhotoPath"),
                clinicAffiliation = asNonBlankString("clinicAffiliation", "clinicName"),
                yearsExperience = asInt(0, "yearsExperience", "experienceYears"),
                bio = asString("", "bio"),
                licenseNumber = asString("", "licenseNumber"),
                phone = asString("", "phone"),
                location = asString("", "location"),
                education = asStringList("education"),
                certifications = asStringList("certifications"),
                languages = asStringList("languages"),
                badges = asStringList("badges"),
                totalCasesShared = asInt(0, "totalCasesShared", "postsCount"),
                totalConsultationsGiven = asInt(0, "totalConsultationsGiven", "casesCount"),
                endorsementCount = asInt(0, "endorsementCount", "helpfulAnswers"),
                cpdPoints = asInt(0, "cpdPoints", "reputationPoints"),
                memberSince = asString("", "memberSince"),
                isOnline = asBoolean(false, "isOnline", "online"),
                profileVisibility = asString("PUBLIC", "profileVisibility"),
                verificationStatus = asString("UNVERIFIED", "verificationStatus"),
                appRole = asNonBlankString("appRole"),
                documentVerificationStatus = asNonBlankString("documentVerificationStatus"),
                accountStatus = asString("ACTIVE", "accountStatus"),
                suspensionReason = asNonBlankString("suspensionReason"),
                appointedByUid = asNonBlankString("appointedByUid"),
                appointedByEmail = asNonBlankString("appointedByEmail"),
                appointedAtMillis = asLongOrNull("appointedAtMillis"),
                staffStatus = asNonBlankString("staffStatus"),
                professionalType = asNonBlankString("professionalType"),
                isBadgeReviewerClaim = asBoolean(false, "isBadgeReviewerClaim"),
                isDistinguishedCommitteeClaim = asBoolean(false, "isDistinguishedCommitteeClaim"),
                professionalBadges = parsedBadges,
                verifiedSpecialties = asStringList("verifiedSpecialties")
            )
        }
    }
}
