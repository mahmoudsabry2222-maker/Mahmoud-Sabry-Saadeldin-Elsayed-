package com.example.models

enum class PostType(val label: String) {
    TEXT("Text Update"),
    EDUCATIONAL("Educational Post"),
    CLINICAL_DISCUSSION("Clinical Discussion"),
    QUESTION("Clinical Question"),
    POLL("Clinical Poll"),
    ANNOUNCEMENT("Announcement"),
    RESEARCH_DISCUSSION("Research Paper")
}

enum class PostCategory(val displayName: String) {
    GENERAL("General"),
    CLINICAL("Clinical"),
    EDUCATIONAL("Educational"),
    QUESTION("Question"),
    RESEARCH("Research"),
    ANNOUNCEMENT("Announcement")
}

enum class ReportReason(val displayName: String, val description: String) {
    SPAM("Spam", "Commercial advertising, repetitive messages, or automated content"),
    MISLEADING_INFO("Misleading Information", "Inaccurate veterinary claims or distorted clinical facts"),
    HARASSMENT("Harassment or Abuse", "Hostile, derogatory, or threatening remarks to colleagues"),
    INAPPROPRIATE_CONTENT("Inappropriate Content", "Graphic non-clinical media or unprofessional material"),
    MEDICAL_MISINFORMATION("Medical Misinformation", "Unsafe dosage advice or non-peer-reviewed contraindications"),
    OTHER("Other", "Any other syndicate violation or community concern")
}

data class PostReport(
    val id: String,
    val postId: String,
    val reportedByUserId: String,
    val reason: ReportReason,
    val details: String? = null,
    val timestamp: String = "Just now"
)

data class DraftPost(
    val id: String = "draft_current",
    val title: String,
    val content: String,
    val category: String = "General",
    val postType: PostType = PostType.TEXT,
    val hashtags: List<String> = emptyList(),
    val pollOptions: List<String> = emptyList(),
    val savedAt: String = "Just now"
)

data class PollOption(
    val id: String,
    val text: String,
    val votesCount: Int = 0,
    val isVotedByMe: Boolean = false
)

data class Comment(
    val id: String,
    val postId: String = "",
    val author: User,
    val content: String,
    val timestamp: String,
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
    val parentCommentId: String? = null,
    val replies: List<Comment> = emptyList(),
    val references: List<Reference> = emptyList()
)

data class Post(
    val id: String,
    val author: User,
    val timestamp: String,
    val title: String,
    val content: String,
    val postType: PostType = PostType.TEXT,
    val hashtags: List<String> = emptyList(),
    val category: String = "General",
    val imageUrl: String? = null,
    val images: List<String> = emptyList(),
    val videoUrl: String? = null,
    val pollOptions: List<PollOption> = emptyList(),
    val references: List<Reference> = emptyList(),
    val repostedFrom: Post? = null,
    val likesCount: Int = 0,
    val commentsCount: Int = 0,
    val sharesCount: Int = 0,
    val savesCount: Int = 0,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val isReported: Boolean = false,
    val isFollowingAuthor: Boolean = false,
    val species: Species? = null,
    val patientAge: String? = null,
    val patientBreed: String? = null,
    val urgencyLevel: String = "NORMAL",
    val createdAtMillis: Long = 0L,
    val comments: List<Comment> = emptyList()
) {
    fun isSharedClinicalCasePost(): Boolean {
        return postType == PostType.CLINICAL_DISCUSSION ||
            postType == PostType.QUESTION ||
            postType == PostType.RESEARCH_DISCUSSION ||
            category.equals(PostCategory.CLINICAL.displayName, ignoreCase = true) ||
            species != null ||
            !patientBreed.isNullOrBlank() ||
            !patientAge.isNullOrBlank() ||
            hashtags.any { tag ->
                tag.contains("case", ignoreCase = true) ||
                    tag.contains("clinical", ignoreCase = true) ||
                    tag.contains("surgery", ignoreCase = true) ||
                    tag.contains("diagnosis", ignoreCase = true)
            }
    }
}
