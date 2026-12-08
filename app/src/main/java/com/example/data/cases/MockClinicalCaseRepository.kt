package com.example.data.cases

import com.example.data.MockData
import com.example.models.ClinicalCase
import com.example.models.Comment
import com.example.models.DiscussionAccessMode
import com.example.models.Reference
import com.example.models.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class MockClinicalCaseRepository(
    initialCases: List<ClinicalCase> = MockData.initialClinicalCases
) : ClinicalCaseRepository {

    private val _clinicalCases = MutableStateFlow(initialCases)
    override val clinicalCases: StateFlow<List<ClinicalCase>> = _clinicalCases.asStateFlow()

    override fun toggleLikeCase(caseId: String, currentUserId: String) {
        _clinicalCases.value = _clinicalCases.value.map { case ->
            if (case.id == caseId) {
                val newLiked = !case.isLiked
                val newCount = if (newLiked) case.likesCount + 1 else (case.likesCount - 1).coerceAtLeast(0)
                case.copy(isLiked = newLiked, likesCount = newCount)
            } else case
        }
    }

    override fun toggleSaveCase(caseId: String, currentUserId: String) {
        _clinicalCases.value = _clinicalCases.value.map { case ->
            if (case.id == caseId) {
                val newSaved = !case.isSaved
                val newCount = if (newSaved) case.savesCount + 1 else (case.savesCount - 1).coerceAtLeast(0)
                case.copy(isSaved = newSaved, savesCount = newCount)
            } else case
        }
    }

    override fun createClinicalCase(clinicalCase: ClinicalCase) {
        _clinicalCases.value = listOf(clinicalCase) + _clinicalCases.value
    }

    override fun addComment(caseId: String, author: User, content: String, references: List<Reference>) {
        val newComment = Comment(
            id = "cc_${UUID.randomUUID().toString().take(8)}",
            author = author,
            content = content,
            timestamp = "Just now",
            likesCount = 0,
            references = references
        )
        _clinicalCases.value = _clinicalCases.value.map { case ->
            if (case.id == caseId) {
                case.copy(
                    comments = case.comments + newComment,
                    commentsCount = case.commentsCount + 1
                )
            } else case
        }
    }

    override fun linkChatConversation(caseId: String, conversationId: String) {
        _clinicalCases.value = _clinicalCases.value.map {
            if (it.id == caseId) it.copy(dedicatedChatId = conversationId) else it
        }
    }

    override fun updateDiscussionAccess(
        caseId: String,
        mode: DiscussionAccessMode,
        allowedUserIds: List<String>
    ) {
        val cleanedAllowed = allowedUserIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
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
    }
}
