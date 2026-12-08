package com.example.data.remote.dto

/**
 * Remote schema for Emergency Cases and clinical triage logs.
 */
data class EmergencyCaseDto(
    val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorProfessionalTitle: String = "",
    val authorVerificationStatus: String = "VERIFIED",
    val authorAvatarInitials: String = "",
    val authorLocation: String = "",
    val createdAt: String = "Just now",
    val updatedAt: String = "Just now",
    val status: String = "ACTIVE",
    val priority: String = "CRITICAL",
    val species: String = "CANINE",
    val breed: String? = null,
    val age: String? = null,
    val weight: String? = null,
    val sex: String? = null,
    val chiefEmergency: String = "",
    val emergencyCategory: String = "TRAUMA",
    val briefHistory: String = "",
    val clinicalSigns: String = "",
    val currentMedications: String? = null,
    val allergies: String? = null,
    val temperature: String? = null,
    val heartRate: String? = null,
    val respiratoryRate: String? = null,
    val mucousMembranes: String? = null,
    val hydrationStatus: String? = null,
    val currentActions: String? = null,
    val diagnosticSummary: String? = null,
    val media: List<String> = emptyList(),
    val helpRequested: String = "",
    val redFlags: List<String> = emptyList(),
    val timeline: List<EmergencyTimelineEventDto> = emptyList(),
    val chatConversationId: String? = null,
    val responsesCount: Int = 0,
    val viewsCount: Int = 0,
    val savesCount: Int = 0,
    val isSaved: Boolean = false,
    val isReported: Boolean = false,
    val savedByUserIds: List<String> = emptyList(),
    val authorBadges: List<ProfessionalBadgeDto> = emptyList()
)

data class EmergencyTimelineEventDto(
    val id: String = "",
    val caseId: String = "",
    val type: String = "",
    val title: String = "",
    val description: String = "",
    val timestamp: String = "Just now",
    val performedBy: String = "Attending Clinician"
)

data class EmergencyResponseDto(
    val id: String = "",
    val caseId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorProfessionalTitle: String = "",
    val authorVerificationStatus: String = "VERIFIED",
    val authorSpecialties: List<String> = emptyList(),
    val authorAvatarInitials: String = "",
    val createdAt: String = "Just now",
    val responseType: String = "IMMEDIATE_ACTION",
    val content: String = "",
    val helpfulVotes: Int = 0,
    val isMarkedHelpful: Boolean = false,
    val isVotedHelpfulByMe: Boolean = false,
    val helpfulVotedByUserIds: List<String> = emptyList(),
    val authorBadges: List<ProfessionalBadgeDto> = emptyList()
)

data class EmergencyCaseReportDto(
    val id: String = "",
    val caseId: String = "",
    val reportedByUserId: String = "",
    val reason: String = "",
    val details: String = "",
    val timestamp: String = "Just now"
)
