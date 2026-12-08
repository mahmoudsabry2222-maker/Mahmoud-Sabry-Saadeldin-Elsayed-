package com.example.data.cases

import com.example.core.logging.VetoLogger
import com.example.data.remote.dto.ClinicalCaseDto
import com.example.data.remote.dto.CommentDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.remote.firebase.RepositorySyncState
import com.example.data.remote.mappers.EntityMappers
import com.example.models.ClinicalCase
import com.example.models.Comment
import com.example.models.DiscussionAccessMode
import com.example.models.Reference
import com.example.models.User
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Production Cloud Firestore-backed ClinicalCaseRepository.
 * Syncs clinical cases and per-case comment threads in real time.
 */
class FirestoreClinicalCaseRepository(
    initialCases: List<ClinicalCase> = emptyList(),
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val casesListenerBinder: ((FirebaseFirestore?, (List<ClinicalCase>?, Throwable?) -> Unit) -> ListenerRegistration)? = null,
    private val hasSessionCheck: (String) -> Boolean = FirestoreAuthGuard::hasActiveSessionFor
) : ClinicalCaseRepository {

    private val tag = "FirestoreCaseRepo"
    private val scope = CoroutineScope(ioDispatcher)

    private val _clinicalCases = MutableStateFlow(initialCases)
    override val clinicalCases: StateFlow<List<ClinicalCase>> = _clinicalCases.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private val _syncState = MutableStateFlow(RepositorySyncState())
    val syncState: StateFlow<RepositorySyncState> = _syncState.asStateFlow()

    private var activeUserId: String = ""
    private var casesListener: ListenerRegistration? = null
    private val commentListeners = mutableMapOf<String, ListenerRegistration>()
    private val cachedCommentsByCaseId = mutableMapOf<String, List<Comment>>()

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && casesListener != null) return
        val userChanged = activeUserId != userId
        activeUserId = userId
        _repositoryError.value = null
        cleanup()
        if (userId.isNotBlank() && hasSessionCheck(userId)) {
            if (userChanged) {
                _clinicalCases.value = emptyList()
            }
            attachCasesListener()
        } else {
            _clinicalCases.value = emptyList()
            _syncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
        }
    }

    fun retry() {
        val targetUserId = activeUserId
        if (targetUserId.isBlank() || !hasSessionCheck(targetUserId)) return
        if (casesListener != null) return
        _repositoryError.value = null
        attachCasesListener()
    }

    fun refresh() {
        val targetUserId = activeUserId
        if (targetUserId.isBlank() || !hasSessionCheck(targetUserId)) return
        casesListener?.remove()
        casesListener = null
        _repositoryError.value = null
        attachCasesListener()
    }

    private fun attachCasesListener() {
        if (casesListener != null) return
        val customBinder = casesListenerBinder
        val firestore = firestoreProvider()
        if (customBinder == null && firestore == null) return
        _syncState.value = RepositorySyncState.loading()
        val onEvent: (List<ClinicalCase>?, Throwable?) -> Unit = { remoteCases, error ->
            if (error != null) {
                val msg = FirestoreAuthGuard.handleListenerError(tag, "ClinicalCases", error) {
                    casesListener?.remove()
                    casesListener = null
                }
                _repositoryError.value = msg
                _syncState.value = RepositorySyncState.fromError(error, msg)
            } else if (remoteCases != null) {
                val merged = remoteCases.map { domain ->
                    val cachedComments = cachedCommentsByCaseId[domain.id]
                    if (cachedComments != null) {
                        domain.copy(comments = cachedComments)
                    } else {
                        domain
                    }
                }
                _clinicalCases.value = merged
                _repositoryError.value = null
                _syncState.value = RepositorySyncState.loaded()
            }
        }
        try {
            casesListener = customBinder?.invoke(firestore, onEvent)
                ?: firestore!!.collection(FirestoreCollections.CLINICAL_CASES)
                    .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                    .limit(50)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            onEvent(null, error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            val remoteCases = snapshot.documents.mapNotNull { doc ->
                                try {
                                    val dto = doc.toObject(ClinicalCaseDto::class.java)
                                    dto?.let {
                                        val normalized = if (it.id.isBlank()) it.copy(id = doc.id) else it
                                        EntityMappers.toDomain(normalized, currentUserId = activeUserId)
                                    }
                                } catch (e: Exception) {
                                    VetoLogger.w(tag, "Failed to parse clinical case ${doc.id}: ${e.message}")
                                    null
                                }
                            }
                            onEvent(remoteCases, null)
                        }
                    }
        } catch (e: Throwable) {
            val msg = FirestoreErrorMapper.mapException(e, "ClinicalCases").userFriendlyMessage()
            VetoLogger.w(tag, "Failed to attach clinical cases listener.")
            _repositoryError.value = msg
            _syncState.value = RepositorySyncState.fromError(e, msg)
        }
    }

    override fun observeCaseComments(caseId: String) {
        if (caseId.isBlank() || commentListeners.containsKey(caseId)) return
        if (!FirestoreAuthGuard.hasActiveSessionFor(activeUserId)) return
        val firestore = firestoreProvider() ?: return
        try {
            val reg = firestore.collection(FirestoreCollections.CLINICAL_CASES)
                .document(caseId)
                .collection(FirestoreCollections.COMMENTS)
                .orderBy("createdAtMillis", Query.Direction.ASCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError(tag, "CaseComments", error, caseId) {
                            commentListeners.remove(caseId)?.remove()
                        }
                        _repositoryError.value = msg
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val loaded = snapshot.documents.mapNotNull { doc ->
                            doc.toObject(CommentDto::class.java)?.let {
                                EntityMappers.toDomain(it, currentUserId = activeUserId)
                            }
                        }
                        cachedCommentsByCaseId[caseId] = loaded
                        _clinicalCases.value = _clinicalCases.value.map { c ->
                            if (c.id == caseId) c.copy(comments = loaded, commentsCount = maxOf(c.commentsCount, loaded.size)) else c
                        }
                    }
                }
            commentListeners[caseId] = reg
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Failed to attach comments listener for case $caseId: ${e.message}")
        }
    }

    override fun createClinicalCase(clinicalCase: ClinicalCase) {
        val currentBefore = _clinicalCases.value
        _clinicalCases.value = listOf(clinicalCase) + currentBefore

        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                val dto = EntityMappers.toDto(clinicalCase).copy(createdAtMillis = System.currentTimeMillis())
                firestore.collection(FirestoreCollections.CLINICAL_CASES)
                    .document(clinicalCase.id)
                    .set(dto)
                    .await()
            } catch (e: Throwable) {
                _clinicalCases.value = currentBefore
                val msg = FirestoreErrorMapper.mapException(e, "ClinicalCase", clinicalCase.id).userFriendlyMessage()
                VetoLogger.e(tag, "Failed to create clinical case: $msg", e)
                _repositoryError.value = msg
            }
        }
    }

    override fun toggleLikeCase(caseId: String, currentUserId: String) {
        val target = _clinicalCases.value.find { it.id == caseId } ?: return
        val effectiveUserId = currentUserId.ifBlank { activeUserId }
        val newLiked = !target.isLiked
        val newCount = if (newLiked) target.likesCount + 1 else (target.likesCount - 1).coerceAtLeast(0)

        _clinicalCases.value = _clinicalCases.value.map {
            if (it.id == caseId) it.copy(isLiked = newLiked, likesCount = newCount) else it
        }

        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                val delta = if (newLiked) 1L else -1L
                val updates = mutableMapOf<String, Any>("likesCount" to FieldValue.increment(delta))
                if (effectiveUserId.isNotBlank()) {
                    updates["likedByUserIds"] = if (newLiked) {
                        FieldValue.arrayUnion(effectiveUserId)
                    } else {
                        FieldValue.arrayRemove(effectiveUserId)
                    }
                }
                firestore.collection(FirestoreCollections.CLINICAL_CASES)
                    .document(caseId)
                    .update(updates)
                    .await()
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "ClinicalCase", caseId).userFriendlyMessage()
                _repositoryError.value = msg
            }
        }
    }

    override fun toggleSaveCase(caseId: String, currentUserId: String) {
        val target = _clinicalCases.value.find { it.id == caseId } ?: return
        val effectiveUserId = currentUserId.ifBlank { activeUserId }
        val newSaved = !target.isSaved
        val newCount = if (newSaved) target.savesCount + 1 else (target.savesCount - 1).coerceAtLeast(0)

        _clinicalCases.value = _clinicalCases.value.map {
            if (it.id == caseId) it.copy(isSaved = newSaved, savesCount = newCount) else it
        }

        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                val delta = if (newSaved) 1L else -1L
                val updates = mutableMapOf<String, Any>("savesCount" to FieldValue.increment(delta))
                if (effectiveUserId.isNotBlank()) {
                    updates["savedByUserIds"] = if (newSaved) {
                        FieldValue.arrayUnion(effectiveUserId)
                    } else {
                        FieldValue.arrayRemove(effectiveUserId)
                    }
                }
                firestore.collection(FirestoreCollections.CLINICAL_CASES)
                    .document(caseId)
                    .update(updates)
                    .await()
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "ClinicalCase", caseId).userFriendlyMessage()
                _repositoryError.value = msg
            }
        }
    }

    override fun addComment(caseId: String, author: User, content: String, references: List<Reference>) {
        val newComment = Comment(
            id = "cc_${UUID.randomUUID().toString().take(8)}",
            postId = caseId,
            author = author,
            content = content,
            timestamp = "Just now",
            likesCount = 0,
            references = references
        )
        _clinicalCases.value = _clinicalCases.value.map { case ->
            if (case.id == caseId) {
                val nextComments = case.comments + newComment
                cachedCommentsByCaseId[caseId] = nextComments
                case.copy(comments = nextComments, commentsCount = case.commentsCount + 1)
            } else case
        }

        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                val dto = EntityMappers.toDto(newComment).copy(createdAtMillis = System.currentTimeMillis())
                firestore.collection(FirestoreCollections.CLINICAL_CASES)
                    .document(caseId)
                    .collection(FirestoreCollections.COMMENTS)
                    .document(newComment.id)
                    .set(dto)
                    .await()

                firestore.collection(FirestoreCollections.CLINICAL_CASES)
                    .document(caseId)
                    .update("commentsCount", FieldValue.increment(1))
                    .await()
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "CaseComment", newComment.id).userFriendlyMessage()
                VetoLogger.e(tag, "Failed to persist clinical case comment: $msg", e)
                _repositoryError.value = msg
            }
        }
    }

    override fun linkChatConversation(caseId: String, conversationId: String) {
        val targetCase = _clinicalCases.value.find { it.id == caseId }
        _clinicalCases.value = _clinicalCases.value.map {
            if (it.id == caseId) it.copy(dedicatedChatId = conversationId) else it
        }
        if (activeUserId.isBlank() || targetCase?.author?.id != activeUserId) return
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                firestore.collection(FirestoreCollections.CLINICAL_CASES)
                    .document(caseId)
                    .update("dedicatedChatId", conversationId)
                    .await()
            } catch (_: Throwable) {}
        }
    }

    override fun updateDiscussionAccess(
        caseId: String,
        mode: DiscussionAccessMode,
        allowedUserIds: List<String>
    ) {
        val targetCase = _clinicalCases.value.find { it.id == caseId } ?: return
        if (activeUserId.isNotBlank() && targetCase.author.id != activeUserId) return
        val cleanedAllowed = allowedUserIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val previous = targetCase
        _clinicalCases.value = _clinicalCases.value.map {
            if (it.id == caseId) {
                it.copy(
                    discussionAccessMode = mode,
                    discussionAllowedUserIds = cleanedAllowed
                )
            } else {
                it
            }
        }
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                firestore.collection(FirestoreCollections.CLINICAL_CASES)
                    .document(caseId)
                    .update(
                        mapOf(
                            "discussionAccessMode" to mode.name,
                            "discussionAllowedUserIds" to cleanedAllowed
                        )
                    )
                    .await()
            } catch (e: Throwable) {
                _clinicalCases.value = _clinicalCases.value.map {
                    if (it.id == caseId) previous else it
                }
                val msg = FirestoreErrorMapper.mapException(e, "ClinicalCase", caseId).userFriendlyMessage()
                _repositoryError.value = msg
            }
        }
    }

    fun cleanup() {
        casesListener?.remove()
        casesListener = null
        commentListeners.values.forEach { it.remove() }
        commentListeners.clear()
        cachedCommentsByCaseId.clear()
    }
}
