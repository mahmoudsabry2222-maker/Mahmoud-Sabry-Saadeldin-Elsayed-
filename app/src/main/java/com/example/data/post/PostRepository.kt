package com.example.data.post

import com.example.models.*
import kotlinx.coroutines.flow.StateFlow

interface PostRepository {
    val posts: StateFlow<List<Post>>
    val blockedUserIds: StateFlow<Set<String>>
    val mutedUserIds: StateFlow<Set<String>>
    val followingUserIds: StateFlow<Set<String>>
    val reportedPostIds: StateFlow<Set<String>>
    val reports: StateFlow<List<PostReport>>
    val draftPost: StateFlow<DraftPost?>

    fun createPost(post: Post)
    fun updatePost(post: Post)
    fun deletePost(postId: String)
    fun likePost(postId: String)
    fun unlikePost(postId: String)
    fun toggleLikePost(postId: String)
    fun savePost(postId: String)
    fun unsavePost(postId: String)
    fun toggleSavePost(postId: String)
    fun followUser(userId: String)
    fun unfollowUser(userId: String)
    fun toggleFollowUser(userId: String)
    fun reportPost(postId: String, reason: ReportReason, details: String? = null, reportedByUserId: String)
    fun blockUser(userId: String)
    fun unblockUser(userId: String)
    fun muteUser(userId: String)
    fun unmuteUser(userId: String)

    fun addComment(postId: String, author: User, content: String, parentCommentId: String? = null, references: List<Reference> = emptyList())
    fun deleteComment(postId: String, commentId: String)
    fun likeComment(postId: String, commentId: String)
    fun unlikeComment(postId: String, commentId: String)
    fun toggleLikeComment(postId: String, commentId: String)

    fun votePoll(postId: String, optionId: String)

    fun saveDraft(draft: DraftPost)
    fun clearDraft()
}
