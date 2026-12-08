package com.example.data.remote.dto

/**
 * Remote schema for post comments and threaded discussions.
 */
data class CommentDto(
    val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorTitle: String = "",
    val authorAvatarUrl: String? = null,
    val authorSpecialty: String? = null,
    val authorVerified: Boolean = true,
    val content: String = "",
    val timestamp: String = "Just now",
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
    val parentCommentId: String? = null,
    val references: List<ReferenceDto> = emptyList(),
    val replyCount: Int = 0,
    val isReported: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val likedByUserIds: List<String> = emptyList(),
    val authorBadges: List<ProfessionalBadgeDto> = emptyList()
)
