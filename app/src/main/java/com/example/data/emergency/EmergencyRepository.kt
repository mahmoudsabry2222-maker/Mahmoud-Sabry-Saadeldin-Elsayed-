package com.example.data.emergency

import com.example.models.*
import kotlinx.coroutines.flow.StateFlow

data class EmergencyNotificationEvent(
    val id: String,
    val type: String, // "NEW_CASE_FROM_FOLLOWED", "NEW_RESPONSE", "CRITICAL_CASE_CREATED", "STATUS_UPDATED"
    val title: String,
    val message: String,
    val caseId: String,
    val timestamp: String = "Just now"
)

interface EmergencyRepository {
    val emergencyCases: StateFlow<List<EmergencyCase>>
    val draftEmergencyCase: StateFlow<DraftEmergencyCase?>
    val reports: StateFlow<List<EmergencyCaseReport>>
    val savedCaseIds: StateFlow<Set<String>>
    val blockedAuthorIds: StateFlow<Set<String>>
    val notificationEvents: StateFlow<List<EmergencyNotificationEvent>>

    fun getEmergencyCase(id: String): EmergencyCase?
    fun createEmergencyCase(case: EmergencyCase)
    fun updateEmergencyCase(case: EmergencyCase)
    fun updateEmergencyStatus(caseId: String, status: EmergencyStatus, updatedByUserId: String): Boolean
    fun deleteEmergencyCase(caseId: String)
    fun toggleSaveEmergencyCase(caseId: String)
    fun recordCaseView(caseId: String)
    fun addResponse(caseId: String, response: EmergencyResponse)
    fun toggleHelpfulResponse(caseId: String, responseId: String, authorUserId: String)
    fun toggleVoteHelpful(caseId: String, responseId: String)
    fun reportEmergencyCase(report: EmergencyCaseReport)
    fun blockAuthor(authorId: String)
    fun unblockAuthor(authorId: String)
    fun saveDraft(draft: DraftEmergencyCase)
    fun clearDraft()
    fun getDraft(): DraftEmergencyCase?
    fun addTimelineEvent(caseId: String, event: EmergencyTimelineEvent)
    fun calculateTriage(case: EmergencyCase): EmergencyTriageResult
    fun escalateEmergency(caseId: String, reason: String, performedBy: String): Boolean
    fun resolveEmergency(caseId: String, outcome: String, performedBy: String): Boolean
    fun linkChatConversation(caseId: String, conversationId: String)
}
