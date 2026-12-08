package com.example.data.cases

import com.example.models.ClinicalCase
import com.example.models.DiscussionAccessMode
import com.example.models.Reference
import com.example.models.User
import kotlinx.coroutines.flow.StateFlow

interface ClinicalCaseRepository {
    val clinicalCases: StateFlow<List<ClinicalCase>>

    fun toggleLikeCase(caseId: String, currentUserId: String = "")
    fun toggleSaveCase(caseId: String, currentUserId: String = "")
    fun createClinicalCase(clinicalCase: ClinicalCase)
    fun addComment(caseId: String, author: User, content: String, references: List<Reference> = emptyList())
    fun observeCaseComments(caseId: String) {}
    fun linkChatConversation(caseId: String, conversationId: String) {}
    fun updateDiscussionAccess(
        caseId: String,
        mode: DiscussionAccessMode,
        allowedUserIds: List<String>
    ) {}
}
