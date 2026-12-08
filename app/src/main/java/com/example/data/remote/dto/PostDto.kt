package com.example.data.remote.dto

/**
 * Remote schema for community posts, clinical cases, and discussions.
 */
data class PostDto(
    val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorTitle: String = "",
    val authorAvatarUrl: String? = null,
    val authorSpecialty: String? = null,
    val authorVerified: Boolean = false,
    val authorBadge: String? = null,
    val timestamp: String = "",
    val content: String = "",
    val type: String = "GENERAL",
    val title: String? = null,
    val species: String? = null,
    val patientAge: String? = null,
    val patientBreed: String? = null,
    val tags: List<String> = emptyList(),
    val imageUrls: List<String> = emptyList(),
    val likesCount: Int = 0,
    val commentsCount: Int = 0,
    val sharesCount: Int = 0,
    val savedCount: Int = 0,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val urgencyLevel: String = "NORMAL",
    val pollOptions: List<String> = emptyList(),
    val pollVotes: List<Int> = emptyList(),
    val userPollVote: Int? = null,
    val references: List<ReferenceDto> = emptyList(),
    val isReported: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val likedByUserIds: List<String> = emptyList(),
    val savedByUserIds: List<String> = emptyList(),
    val pollVoterIds: Map<String, Int> = emptyMap(),
    val authorBadges: List<ProfessionalBadgeDto> = emptyList()
)

data class ReferenceDto(
    val id: String = "",
    val title: String = "",
    val authors: String = "",
    val journalOrSource: String = "",
    val year: Int = 0,
    val doiOrUrl: String? = null,
    val citationText: String = "",
    val pmid: String? = null
)
