package com.example.data.post

import com.example.core.logging.VetoLogger
import com.example.data.MockData
import com.example.data.remote.dto.CommentDto
import com.example.data.remote.dto.PostDto
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.data.remote.firebase.RepositoryLoadStatus
import com.example.data.remote.firebase.RepositorySyncState
import com.example.data.remote.mappers.EntityMappers
import com.example.data.sync.PendingOperation
import com.example.data.sync.SyncManager
import com.example.models.*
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
 * Production Firebase Firestore-backed implementation of PostRepository.
 * Supports realtime post updates, cursor-based sorting, comments, and offline resilience.
 */
class FirestorePostRepository(
    initialPosts: List<Post> = MockData.initialPosts,
    initialFollowingUserIds: Set<String> = setOf("usr_sara", "usr_ahmed", "usr_elena"),
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val syncManager: SyncManager? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val postsListenerBinder: ((FirebaseFirestore?, (List<Post>?, Throwable?) -> Unit) -> ListenerRegistration)? = null,
    private val hasSessionCheck: (String) -> Boolean = FirestoreAuthGuard::hasActiveSessionFor
) : PostRepository {

    private val tag = "FirestorePostRepo"
    private val scope = CoroutineScope(ioDispatcher)

    private val _posts = MutableStateFlow<List<Post>>(initialPosts)
    override val posts: StateFlow<List<Post>> = _posts.asStateFlow()

    private val _blockedUserIds = MutableStateFlow<Set<String>>(emptySet())
    override val blockedUserIds: StateFlow<Set<String>> = _blockedUserIds.asStateFlow()

    private val _mutedUserIds = MutableStateFlow<Set<String>>(emptySet())
    override val mutedUserIds: StateFlow<Set<String>> = _mutedUserIds.asStateFlow()

    private val _followingUserIds = MutableStateFlow<Set<String>>(initialFollowingUserIds)
    override val followingUserIds: StateFlow<Set<String>> = _followingUserIds.asStateFlow()

    private val _reportedPostIds = MutableStateFlow<Set<String>>(emptySet())
    override val reportedPostIds: StateFlow<Set<String>> = _reportedPostIds.asStateFlow()

    private val _reports = MutableStateFlow<List<PostReport>>(emptyList())
    override val reports: StateFlow<List<PostReport>> = _reports.asStateFlow()

    private val _draftPost = MutableStateFlow<DraftPost?>(null)
    override val draftPost: StateFlow<DraftPost?> = _draftPost.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private val _syncState = MutableStateFlow(RepositorySyncState())
    val syncState: StateFlow<RepositorySyncState> = _syncState.asStateFlow()

    private var activeUserId: String = ""
    private var postsListener: ListenerRegistration? = null
    private val commentListeners = mutableMapOf<String, ListenerRegistration>()
    private val cachedCommentsByPostId = mutableMapOf<String, List<Comment>>()

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && postsListener != null) return
        val userChanged = activeUserId != userId
        activeUserId = userId
        _repositoryError.value = null
        cleanup()
        if (userId.isNotBlank() && hasSessionCheck(userId)) {
            if (userChanged) {
                _posts.value = emptyList()
            }
            attachPostsListener()
        } else {
            _posts.value = emptyList()
            _syncState.value = RepositorySyncState(status = RepositoryLoadStatus.IDLE)
        }
    }

    fun retry() {
        val targetUserId = activeUserId
        if (targetUserId.isBlank() || !hasSessionCheck(targetUserId)) return
        if (postsListener != null) return
        _repositoryError.value = null
        attachPostsListener()
    }

    fun refresh() {
        val targetUserId = activeUserId
        if (targetUserId.isBlank() || !hasSessionCheck(targetUserId)) return
        postsListener?.remove()
        postsListener = null
        _repositoryError.value = null
        attachPostsListener()
    }

    private fun attachPostsListener() {
        if (postsListener != null) return
        val customBinder = postsListenerBinder
        val firestore = firestoreProvider()
        if (customBinder == null && firestore == null) return
        _syncState.value = RepositorySyncState.loading()
        val onEvent: (List<Post>?, Throwable?) -> Unit = { remotePosts, error ->
            if (error != null) {
                val msg = FirestoreAuthGuard.handleListenerError(tag, "Posts", error) {
                    postsListener?.remove()
                    postsListener = null
                }
                _repositoryError.value = msg
                _syncState.value = RepositorySyncState.fromError(error, msg)
            } else if (remotePosts != null) {
                val enriched = remotePosts.map { domain ->
                    val withFollow = domain.copy(
                        isFollowingAuthor = _followingUserIds.value.contains(domain.author.id)
                    )
                    val cachedComments = cachedCommentsByPostId[domain.id]
                    if (cachedComments != null) {
                        withFollow.copy(comments = cachedComments)
                    } else {
                        withFollow
                    }
                }
                _posts.value = enriched
                _repositoryError.value = null
                _syncState.value = RepositorySyncState.loaded()
                VetoLogger.i(tag, "Updated ${enriched.size} posts from Firestore realtime stream.")
            }
        }
        try {
            postsListener = customBinder?.invoke(firestore, onEvent)
                ?: firestore!!.collection(FirestoreCollections.POSTS)
                    .orderBy("createdAtMillis", Query.Direction.DESCENDING)
                    .limit(50)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            onEvent(null, error)
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            val remotePosts = snapshot.documents.mapNotNull { doc ->
                                try {
                                    val dto = doc.toObject(PostDto::class.java)
                                    dto?.let {
                                        val normalized = if (it.id.isBlank()) it.copy(id = doc.id) else it
                                        EntityMappers.toDomain(normalized, currentUserId = activeUserId)
                                    }
                                } catch (e: Exception) {
                                    VetoLogger.w(tag, "Failed to deserialize post doc ${doc.id}: ${e.message}")
                                    null
                                }
                            }
                            onEvent(remotePosts, null)
                        }
                    }
        } catch (e: Throwable) {
            val msg = FirestoreErrorMapper.mapException(e, "Posts").userFriendlyMessage()
            VetoLogger.w(tag, "Unable to register Firestore posts listener.")
            _repositoryError.value = msg
            _syncState.value = RepositorySyncState.fromError(e, msg)
        }
    }

    fun observePostComments(postId: String) {
        if (postId.isBlank() || commentListeners.containsKey(postId)) return
        if (!FirestoreAuthGuard.hasActiveSessionFor(activeUserId)) return
        val firestore = firestoreProvider() ?: return
        try {
            val reg = firestore.collection(FirestoreCollections.POSTS)
                .document(postId)
                .collection(FirestoreCollections.COMMENTS)
                .orderBy("createdAtMillis", Query.Direction.ASCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError(tag, "Comments", error, postId) {
                            commentListeners.remove(postId)?.remove()
                        }
                        _repositoryError.value = msg
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val flatComments = snapshot.documents.mapNotNull { doc ->
                            doc.toObject(CommentDto::class.java)?.let {
                                EntityMappers.toDomain(it, currentUserId = activeUserId)
                            }
                        }
                        val repliesByParent = flatComments.filter { !it.parentCommentId.isNullOrBlank() }
                            .groupBy { it.parentCommentId!! }
                        val threaded = flatComments.filter { it.parentCommentId.isNullOrBlank() }
                            .map { parent -> parent.copy(replies = repliesByParent[parent.id].orEmpty()) }
                        cachedCommentsByPostId[postId] = threaded
                        _posts.value = _posts.value.map { post ->
                            if (post.id == postId) {
                                post.copy(
                                    comments = threaded,
                                    commentsCount = maxOf(post.commentsCount, flatComments.size)
                                )
                            } else post
                        }
                    }
                }
            commentListeners[postId] = reg
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Failed to attach comments listener for $postId: ${e.message}")
        }
    }

    override fun createPost(post: Post) {
        val previous = _posts.value
        _posts.value = listOf(post) + previous

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(post).copy(createdAtMillis = System.currentTimeMillis())
                    firestore.collection(FirestoreCollections.POSTS)
                        .document(post.id)
                        .set(dto)
                        .await()
                    VetoLogger.i(tag, "Created post in Firestore: ${post.id}")
                } catch (e: Throwable) {
                    _posts.value = previous
                    val msg = FirestoreErrorMapper.mapException(e, "Post", post.id).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to create post in Firestore: $msg", e)
                    _repositoryError.value = msg
                    syncManager?.enqueuePendingOperation(
                        PendingOperation(
                            entityType = "post",
                            entityId = post.id,
                            action = "CREATE",
                            payloadJson = "{\"title\":\"${post.title}\",\"authorId\":\"${post.author.id}\"}"
                        )
                    )
                }
            }
        }
    }

    override fun updatePost(post: Post) {
        _posts.value = _posts.value.map { if (it.id == post.id) post else it }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(post)
                    firestore.collection(FirestoreCollections.POSTS)
                        .document(post.id)
                        .update(
                            mapOf<String, Any?>(
                                "title" to dto.title,
                                "content" to dto.content,
                                "type" to dto.type,
                                "tags" to dto.tags,
                                "imageUrls" to dto.imageUrls,
                                "pollOptions" to dto.pollOptions,
                                "references" to dto.references
                            )
                        )
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "Post", post.id).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to update post in Firestore: $msg", e)
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun deletePost(postId: String) {
        val previous = _posts.value
        _posts.value = previous.filterNot { it.id == postId }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    firestore.collection(FirestoreCollections.POSTS)
                        .document(postId)
                        .delete()
                        .await()
                } catch (e: Throwable) {
                    _posts.value = previous
                    val msg = FirestoreErrorMapper.mapException(e, "Post", postId).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to delete post from Firestore: $msg", e)
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun likePost(postId: String) {
        val existing = _posts.value.find { it.id == postId } ?: return
        if (existing.isLiked) return
        _posts.value = _posts.value.map { post ->
            if (post.id == postId && !post.isLiked) {
                post.copy(isLiked = true, likesCount = post.likesCount + 1)
            } else post
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val updates = mutableMapOf<String, Any>("likesCount" to FieldValue.increment(1))
                    if (activeUserId.isNotBlank()) {
                        updates["likedByUserIds"] = FieldValue.arrayUnion(activeUserId)
                    }
                    firestore.collection(FirestoreCollections.POSTS)
                        .document(postId)
                        .update(updates)
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "Post", postId).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to increment like on Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun unlikePost(postId: String) {
        val existing = _posts.value.find { it.id == postId } ?: return
        if (!existing.isLiked) return
        _posts.value = _posts.value.map { post ->
            if (post.id == postId && post.isLiked) {
                post.copy(isLiked = false, likesCount = (post.likesCount - 1).coerceAtLeast(0))
            } else post
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val updates = mutableMapOf<String, Any>("likesCount" to FieldValue.increment(-1))
                    if (activeUserId.isNotBlank()) {
                        updates["likedByUserIds"] = FieldValue.arrayRemove(activeUserId)
                    }
                    firestore.collection(FirestoreCollections.POSTS)
                        .document(postId)
                        .update(updates)
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "Post", postId).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to decrement like on Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun toggleLikePost(postId: String) {
        val post = _posts.value.find { it.id == postId } ?: return
        if (post.isLiked) unlikePost(postId) else likePost(postId)
    }

    override fun savePost(postId: String) {
        val existing = _posts.value.find { it.id == postId } ?: return
        if (existing.isSaved) return
        _posts.value = _posts.value.map { post ->
            if (post.id == postId && !post.isSaved) {
                post.copy(isSaved = true, savesCount = post.savesCount + 1)
            } else post
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val updates = mutableMapOf<String, Any>("savedCount" to FieldValue.increment(1))
                    if (activeUserId.isNotBlank()) {
                        updates["savedByUserIds"] = FieldValue.arrayUnion(activeUserId)
                    }
                    firestore.collection(FirestoreCollections.POSTS)
                        .document(postId)
                        .update(updates)
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "Post", postId).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to update save status in Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun unsavePost(postId: String) {
        val existing = _posts.value.find { it.id == postId } ?: return
        if (!existing.isSaved) return
        _posts.value = _posts.value.map { post ->
            if (post.id == postId && post.isSaved) {
                post.copy(isSaved = false, savesCount = (post.savesCount - 1).coerceAtLeast(0))
            } else post
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val updates = mutableMapOf<String, Any>("savedCount" to FieldValue.increment(-1))
                    if (activeUserId.isNotBlank()) {
                        updates["savedByUserIds"] = FieldValue.arrayRemove(activeUserId)
                    }
                    firestore.collection(FirestoreCollections.POSTS)
                        .document(postId)
                        .update(updates)
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "Post", postId).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to update unsave status in Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun toggleSavePost(postId: String) {
        val post = _posts.value.find { it.id == postId } ?: return
        if (post.isSaved) unsavePost(postId) else savePost(postId)
    }

    override fun followUser(userId: String) {
        _followingUserIds.value = _followingUserIds.value + userId
        _posts.value = _posts.value.map { post ->
            if (post.author.id == userId) post.copy(isFollowingAuthor = true) else post
        }
    }

    override fun unfollowUser(userId: String) {
        _followingUserIds.value = _followingUserIds.value - userId
        _posts.value = _posts.value.map { post ->
            if (post.author.id == userId) post.copy(isFollowingAuthor = false) else post
        }
    }

    override fun toggleFollowUser(userId: String) {
        if (_followingUserIds.value.contains(userId)) unfollowUser(userId) else followUser(userId)
    }

    override fun reportPost(postId: String, reason: ReportReason, details: String?, reportedByUserId: String) {
        val report = PostReport(
            id = "rep_${UUID.randomUUID()}",
            postId = postId,
            reportedByUserId = reportedByUserId,
            reason = reason,
            details = details
        )
        _reports.value = _reports.value + report
        _reportedPostIds.value = _reportedPostIds.value + postId
        _posts.value = _posts.value.map { if (it.id == postId) it.copy(isReported = true) else it }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    firestore.collection(FirestoreCollections.POSTS)
                        .document(postId)
                        .collection(FirestoreCollections.REPORTS)
                        .document(report.id)
                        .set(
                            mapOf(
                                "id" to report.id,
                                "postId" to postId,
                                "reportedByUserId" to reportedByUserId,
                                "reason" to reason.name,
                                "details" to (details ?: ""),
                                "timestamp" to report.timestamp
                            )
                        )
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "PostReport", report.id).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to submit post report to Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun blockUser(userId: String) {
        _blockedUserIds.value = _blockedUserIds.value + userId
    }

    override fun unblockUser(userId: String) {
        _blockedUserIds.value = _blockedUserIds.value - userId
    }

    override fun muteUser(userId: String) {
        _mutedUserIds.value = _mutedUserIds.value + userId
    }

    override fun unmuteUser(userId: String) {
        _mutedUserIds.value = _mutedUserIds.value - userId
    }

    override fun addComment(postId: String, author: User, content: String, parentCommentId: String?, references: List<Reference>) {
        val newComment = Comment(
            id = "cmt_${UUID.randomUUID()}",
            postId = postId,
            author = author,
            content = content,
            timestamp = "Just now",
            parentCommentId = parentCommentId,
            references = references
        )

        _posts.value = _posts.value.map { post ->
            if (post.id == postId) {
                val updatedComments = if (parentCommentId != null) {
                    post.comments.map { c ->
                        if (c.id == parentCommentId) c.copy(replies = c.replies + newComment) else c
                    }
                } else {
                    post.comments + newComment
                }
                cachedCommentsByPostId[postId] = updatedComments
                post.copy(comments = updatedComments, commentsCount = post.commentsCount + 1)
            } else post
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    val dto = EntityMappers.toDto(newComment).copy(createdAtMillis = System.currentTimeMillis())
                    firestore.collection(FirestoreCollections.POSTS)
                        .document(postId)
                        .collection(FirestoreCollections.COMMENTS)
                        .document(newComment.id)
                        .set(dto)
                        .await()

                    firestore.collection(FirestoreCollections.POSTS)
                        .document(postId)
                        .update("commentsCount", FieldValue.increment(1))
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "Comment", newComment.id).userFriendlyMessage()
                    VetoLogger.e(tag, "Failed to add comment in Firestore: $msg", e)
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun deleteComment(postId: String, commentId: String) {
        _posts.value = _posts.value.map { post ->
            if (post.id == postId) {
                val filtered = post.comments.filterNot { it.id == commentId }.map { c ->
                    c.copy(replies = c.replies.filterNot { it.id == commentId })
                }
                cachedCommentsByPostId[postId] = filtered
                post.copy(comments = filtered, commentsCount = (post.commentsCount - 1).coerceAtLeast(0))
            } else post
        }

        scope.launch {
            val firestore = firestoreProvider()
            if (firestore != null) {
                try {
                    firestore.collection(FirestoreCollections.POSTS)
                        .document(postId)
                        .collection(FirestoreCollections.COMMENTS)
                        .document(commentId)
                        .delete()
                        .await()

                    firestore.collection(FirestoreCollections.POSTS)
                        .document(postId)
                        .update("commentsCount", FieldValue.increment(-1))
                        .await()
                } catch (e: Throwable) {
                    val msg = FirestoreErrorMapper.mapException(e, "Comment", commentId).userFriendlyMessage()
                    VetoLogger.w(tag, "Failed to delete comment from Firestore: $msg")
                    _repositoryError.value = msg
                }
            }
        }
    }

    override fun likeComment(postId: String, commentId: String) {
        _posts.value = _posts.value.map { post ->
            if (post.id == postId) {
                val updatedComments = post.comments.map { c ->
                    if (c.id == commentId && !c.isLiked) {
                        c.copy(isLiked = true, likesCount = c.likesCount + 1)
                    } else {
                        val updatedReplies = c.replies.map { r ->
                            if (r.id == commentId && !r.isLiked) r.copy(isLiked = true, likesCount = r.likesCount + 1) else r
                        }
                        c.copy(replies = updatedReplies)
                    }
                }
                cachedCommentsByPostId[postId] = updatedComments
                post.copy(comments = updatedComments)
            } else post
        }

        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                val updates = mutableMapOf<String, Any>("likesCount" to FieldValue.increment(1))
                if (activeUserId.isNotBlank()) {
                    updates["likedByUserIds"] = FieldValue.arrayUnion(activeUserId)
                }
                firestore.collection(FirestoreCollections.POSTS)
                    .document(postId)
                    .collection(FirestoreCollections.COMMENTS)
                    .document(commentId)
                    .update(updates)
                    .await()
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "Comment", commentId).userFriendlyMessage()
                _repositoryError.value = msg
            }
        }
    }

    override fun unlikeComment(postId: String, commentId: String) {
        _posts.value = _posts.value.map { post ->
            if (post.id == postId) {
                val updatedComments = post.comments.map { c ->
                    if (c.id == commentId && c.isLiked) {
                        c.copy(isLiked = false, likesCount = (c.likesCount - 1).coerceAtLeast(0))
                    } else {
                        val updatedReplies = c.replies.map { r ->
                            if (r.id == commentId && r.isLiked) r.copy(isLiked = false, likesCount = (r.likesCount - 1).coerceAtLeast(0)) else r
                        }
                        c.copy(replies = updatedReplies)
                    }
                }
                cachedCommentsByPostId[postId] = updatedComments
                post.copy(comments = updatedComments)
            } else post
        }

        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                val updates = mutableMapOf<String, Any>("likesCount" to FieldValue.increment(-1))
                if (activeUserId.isNotBlank()) {
                    updates["likedByUserIds"] = FieldValue.arrayRemove(activeUserId)
                }
                firestore.collection(FirestoreCollections.POSTS)
                    .document(postId)
                    .collection(FirestoreCollections.COMMENTS)
                    .document(commentId)
                    .update(updates)
                    .await()
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "Comment", commentId).userFriendlyMessage()
                _repositoryError.value = msg
            }
        }
    }

    override fun toggleLikeComment(postId: String, commentId: String) {
        val post = _posts.value.find { it.id == postId } ?: return
        val comment = post.comments.find { it.id == commentId } ?: post.comments.flatMap { it.replies }.find { it.id == commentId } ?: return
        if (comment.isLiked) unlikeComment(postId, commentId) else likeComment(postId, commentId)
    }

    override fun votePoll(postId: String, optionId: String) {
        val optionIndex = optionId.removePrefix("opt_").toIntOrNull()
        _posts.value = _posts.value.map { post ->
            if (post.id == postId) {
                val updatedOptions = post.pollOptions.mapIndexed { idx, opt ->
                    val isTarget = opt.id == optionId || idx == optionIndex
                    when {
                        isTarget && !opt.isVotedByMe -> opt.copy(votesCount = opt.votesCount + 1, isVotedByMe = true)
                        !isTarget && opt.isVotedByMe -> opt.copy(votesCount = (opt.votesCount - 1).coerceAtLeast(0), isVotedByMe = false)
                        else -> opt
                    }
                }
                post.copy(pollOptions = updatedOptions)
            } else post
        }

        val targetIndex = optionIndex ?: return
        val voterId = activeUserId
        if (voterId.isBlank()) return
        scope.launch {
            val firestore = firestoreProvider() ?: return@launch
            try {
                val postRef = firestore.collection(FirestoreCollections.POSTS).document(postId)
                firestore.runTransaction { tx ->
                    val snap = tx.get(postRef)
                    val dto = snap.toObject(PostDto::class.java) ?: return@runTransaction null
                    val mutableVotes = dto.pollVotes.toMutableList()
                    while (mutableVotes.size < dto.pollOptions.size) mutableVotes.add(0)
                    val mutableVoters = dto.pollVoterIds.toMutableMap()
                    val previousIdx = mutableVoters[voterId]
                    if (previousIdx != null && previousIdx in mutableVotes.indices) {
                        mutableVotes[previousIdx] = (mutableVotes[previousIdx] - 1).coerceAtLeast(0)
                    }
                    if (targetIndex in mutableVotes.indices) {
                        mutableVotes[targetIndex] = mutableVotes[targetIndex] + 1
                        mutableVoters[voterId] = targetIndex
                    }
                    tx.update(postRef, mapOf("pollVotes" to mutableVotes, "pollVoterIds" to mutableVoters))
                    null
                }.await()
            } catch (e: Throwable) {
                val msg = FirestoreErrorMapper.mapException(e, "PollVote", postId).userFriendlyMessage()
                VetoLogger.w(tag, "Failed to persist poll vote: $msg")
                _repositoryError.value = msg
            }
        }
    }

    override fun saveDraft(draft: DraftPost) {
        _draftPost.value = draft
    }

    override fun clearDraft() {
        _draftPost.value = null
    }

    fun cleanup() {
        postsListener?.remove()
        postsListener = null
        commentListeners.values.forEach { it.remove() }
        commentListeners.clear()
        cachedCommentsByPostId.clear()
    }
}
