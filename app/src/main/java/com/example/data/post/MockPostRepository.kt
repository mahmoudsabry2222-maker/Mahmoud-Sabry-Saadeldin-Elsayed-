package com.example.data.post

import com.example.core.algorithm.TrendingPostCalculator
import com.example.data.MockData
import com.example.models.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class MockPostRepository : PostRepository {

    private val _posts = MutableStateFlow<List<Post>>(MockData.initialPosts)
    override val posts: StateFlow<List<Post>> = _posts.asStateFlow()

    private val _blockedUserIds = MutableStateFlow<Set<String>>(emptySet())
    override val blockedUserIds: StateFlow<Set<String>> = _blockedUserIds.asStateFlow()

    private val _mutedUserIds = MutableStateFlow<Set<String>>(emptySet())
    override val mutedUserIds: StateFlow<Set<String>> = _mutedUserIds.asStateFlow()

    private val _followingUserIds = MutableStateFlow<Set<String>>(setOf("usr_sara", "usr_ahmed", "usr_elena"))
    override val followingUserIds: StateFlow<Set<String>> = _followingUserIds.asStateFlow()

    private val _reportedPostIds = MutableStateFlow<Set<String>>(emptySet())
    override val reportedPostIds: StateFlow<Set<String>> = _reportedPostIds.asStateFlow()

    private val _reports = MutableStateFlow<List<PostReport>>(emptyList())
    override val reports: StateFlow<List<PostReport>> = _reports.asStateFlow()

    private val _draftPost = MutableStateFlow<DraftPost?>(null)
    override val draftPost: StateFlow<DraftPost?> = _draftPost.asStateFlow()

    override fun createPost(post: Post) {
        _posts.value = listOf(post) + _posts.value
    }

    override fun updatePost(post: Post) {
        _posts.value = _posts.value.map { if (it.id == post.id) post else it }
    }

    override fun deletePost(postId: String) {
        _posts.value = _posts.value.filterNot { it.id == postId }
    }

    override fun likePost(postId: String) {
        _posts.value = _posts.value.map { post ->
            if (post.id == postId && !post.isLiked) {
                post.copy(isLiked = true, likesCount = post.likesCount + 1)
            } else post
        }
    }

    override fun unlikePost(postId: String) {
        _posts.value = _posts.value.map { post ->
            if (post.id == postId && post.isLiked) {
                post.copy(isLiked = false, likesCount = (post.likesCount - 1).coerceAtLeast(0))
            } else post
        }
    }

    override fun toggleLikePost(postId: String) {
        val post = _posts.value.find { it.id == postId } ?: return
        if (post.isLiked) unlikePost(postId) else likePost(postId)
    }

    override fun savePost(postId: String) {
        _posts.value = _posts.value.map { post ->
            if (post.id == postId && !post.isSaved) {
                post.copy(isSaved = true, savesCount = post.savesCount + 1)
            } else post
        }
    }

    override fun unsavePost(postId: String) {
        _posts.value = _posts.value.map { post ->
            if (post.id == postId && post.isSaved) {
                post.copy(isSaved = false, savesCount = (post.savesCount - 1).coerceAtLeast(0))
            } else post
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
        if (_followingUserIds.value.contains(userId)) {
            unfollowUser(userId)
        } else {
            followUser(userId)
        }
    }

    override fun reportPost(postId: String, reason: ReportReason, details: String?, reportedByUserId: String) {
        val report = PostReport(
            id = "rep_${UUID.randomUUID().toString().take(8)}",
            postId = postId,
            reportedByUserId = reportedByUserId,
            reason = reason,
            details = details,
            timestamp = "Just now"
        )
        _reports.value = listOf(report) + _reports.value
        _reportedPostIds.value = _reportedPostIds.value + postId
        _posts.value = _posts.value.map { post ->
            if (post.id == postId) post.copy(isReported = true) else post
        }
    }

    override fun blockUser(userId: String) {
        _blockedUserIds.value = _blockedUserIds.value + userId
        _posts.value = _posts.value.filterNot { it.author.id == userId }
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

    override fun addComment(
        postId: String,
        author: User,
        content: String,
        parentCommentId: String?,
        references: List<Reference>
    ) {
        val newComment = Comment(
            id = "c_${UUID.randomUUID().toString().take(8)}",
            postId = postId,
            author = author,
            content = content,
            timestamp = "Just now",
            likesCount = 0,
            isLiked = false,
            parentCommentId = parentCommentId,
            references = references
        )

        _posts.value = _posts.value.map { post ->
            if (post.id == postId) {
                if (parentCommentId != null) {
                    // Add as a 1-level reply to the parent comment
                    val updatedComments = post.comments.map { parent ->
                        if (parent.id == parentCommentId) {
                            parent.copy(replies = parent.replies + newComment)
                        } else parent
                    }
                    post.copy(
                        comments = updatedComments,
                        commentsCount = post.commentsCount + 1
                    )
                } else {
                    // Add as top-level comment
                    post.copy(
                        comments = post.comments + newComment,
                        commentsCount = post.commentsCount + 1
                    )
                }
            } else post
        }
    }

    override fun deleteComment(postId: String, commentId: String) {
        _posts.value = _posts.value.map { post ->
            if (post.id == postId) {
                var wasDeleted = false
                val updatedTopLevel = post.comments.filterNot {
                    val match = it.id == commentId
                    if (match) wasDeleted = true
                    match
                }.map { parent ->
                    val filteredReplies = parent.replies.filterNot {
                        val match = it.id == commentId
                        if (match) wasDeleted = true
                        match
                    }
                    parent.copy(replies = filteredReplies)
                }
                val newCount = if (wasDeleted) (post.commentsCount - 1).coerceAtLeast(0) else post.commentsCount
                post.copy(comments = updatedTopLevel, commentsCount = newCount)
            } else post
        }
    }

    override fun likeComment(postId: String, commentId: String) {
        _posts.value = _posts.value.map { post ->
            if (post.id == postId) {
                val updatedComments = post.comments.map { comment ->
                    if (comment.id == commentId) {
                        if (!comment.isLiked) comment.copy(isLiked = true, likesCount = comment.likesCount + 1) else comment
                    } else {
                        val updatedReplies = comment.replies.map { reply ->
                            if (reply.id == commentId) {
                                if (!reply.isLiked) reply.copy(isLiked = true, likesCount = reply.likesCount + 1) else reply
                            } else reply
                        }
                        comment.copy(replies = updatedReplies)
                    }
                }
                post.copy(comments = updatedComments)
            } else post
        }
    }

    override fun unlikeComment(postId: String, commentId: String) {
        _posts.value = _posts.value.map { post ->
            if (post.id == postId) {
                val updatedComments = post.comments.map { comment ->
                    if (comment.id == commentId) {
                        if (comment.isLiked) comment.copy(isLiked = false, likesCount = (comment.likesCount - 1).coerceAtLeast(0)) else comment
                    } else {
                        val updatedReplies = comment.replies.map { reply ->
                            if (reply.id == commentId) {
                                if (reply.isLiked) reply.copy(isLiked = false, likesCount = (reply.likesCount - 1).coerceAtLeast(0)) else reply
                            } else reply
                        }
                        comment.copy(replies = updatedReplies)
                    }
                }
                post.copy(comments = updatedComments)
            } else post
        }
    }

    override fun toggleLikeComment(postId: String, commentId: String) {
        val post = _posts.value.find { it.id == postId } ?: return
        val target = post.comments.find { it.id == commentId }
            ?: post.comments.flatMap { it.replies }.find { it.id == commentId }
            ?: return

        if (target.isLiked) unlikeComment(postId, commentId) else likeComment(postId, commentId)
    }

    override fun votePoll(postId: String, optionId: String) {
        _posts.value = _posts.value.map { post ->
            if (post.id == postId) {
                val updatedOptions = post.pollOptions.map { opt ->
                    if (opt.id == optionId) {
                        opt.copy(
                            votesCount = if (opt.isVotedByMe) opt.votesCount else opt.votesCount + 1,
                            isVotedByMe = true
                        )
                    } else {
                        opt.copy(
                            votesCount = if (opt.isVotedByMe) (opt.votesCount - 1).coerceAtLeast(0) else opt.votesCount,
                            isVotedByMe = false
                        )
                    }
                }
                post.copy(pollOptions = updatedOptions)
            } else post
        }
    }

    override fun saveDraft(draft: DraftPost) {
        _draftPost.value = draft
    }

    override fun clearDraft() {
        _draftPost.value = null
    }
}
