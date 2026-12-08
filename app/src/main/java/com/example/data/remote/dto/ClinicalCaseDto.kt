package com.example.data.remote.dto

/**
 * Remote schema for Clinical Cases and collaborative veterinary case logs.
 */
data class ClinicalCaseDto(
    val id: String = "",
    val title: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorTitle: String = "",
    val authorAvatarUrl: String? = null,
    val authorSpecialty: String? = null,
    val authorVerified: Boolean = true,
    val timestamp: String = "Just now",
    val species: String = "CANINE",
    val breed: String = "",
    val age: String = "",
    val sex: String = "",
    val weight: String? = null,
    val chiefComplaint: String = "",
    val medicalHistory: String = "",
    val clinicalSigns: List<String> = emptyList(),
    val physicalExamination: String = "",
    val laboratoryResults: String = "",
    val imagingFindings: String? = null,
    val differentialDiagnosis: List<String> = emptyList(),
    val finalDiagnosis: String? = null,
    val treatmentApproach: String = "",
    val followUpNotes: String? = null,
    val outcome: String? = null,
    val additionalNotes: String? = null,
    val discussionQuestion: String = "",
    val timeline: List<CaseTimelineStepDto> = emptyList(),
    val diagnosticAttachments: List<CaseDiagnosticAttachmentDto> = emptyList(),
    val references: List<ReferenceDto> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val dedicatedChatId: String? = null,
    val discussionAccessMode: String = "OPEN",
    val discussionAllowedUserIds: List<String> = emptyList(),
    val likesCount: Int = 0,
    val commentsCount: Int = 0,
    val savesCount: Int = 0,
    val sharesCount: Int = 0,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val isVerifiedCase: Boolean = true,
    val difficultyLevel: String = "INTERMEDIATE",
    val caseCategory: String = "GENERAL",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val likedByUserIds: List<String> = emptyList(),
    val savedByUserIds: List<String> = emptyList(),
    val authorBadges: List<ProfessionalBadgeDto> = emptyList()
)

data class CaseTimelineStepDto(
    val stage: String = "",
    val description: String = "",
    val dateOrTime: String = "",
    val findings: String? = null
)

data class CaseDiagnosticAttachmentDto(
    val id: String = "",
    val title: String = "",
    val type: String = "",
    val summary: String = "",
    val attachmentUrl: String? = null
)
