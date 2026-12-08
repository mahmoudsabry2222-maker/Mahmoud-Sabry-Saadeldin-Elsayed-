package com.example.data.remote.dto

/**
 * Remote schemas for Phase 4 Education, Mentorship, CME and Knowledge Library.
 */
data class TrainingDto(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val instructorName: String = "",
    val instructorTitle: String = "",
    val instructorAvatarUrl: String? = null,
    val format: String = "WORKSHOP",
    val category: String = "ALL",
    val level: String = "INTERMEDIATE",
    val cpdPoints: Int = 0,
    val durationMinutes: Int = 90,
    val priceUsd: Double = 0.0,
    val currency: String = "EGP",
    val isFree: Boolean = true,
    val maxSeats: Int? = 20,
    val enrolledCount: Int = 0,
    val rating: Double = 5.0,
    val reviewCount: Int = 0,
    val isAccredited: Boolean = true,
    val accreditationBody: String? = null,
    val bannerImageUrl: String? = null,
    val learningObjectives: List<String> = emptyList(),
    val isEnrolled: Boolean = false,
    val isSaved: Boolean = false,
    // Phase 5B.5.2 Remediation Fields
    val approvalStatus: String? = null,
    val titleAr: String? = null,
    val providerUserId: String? = null,
    val providerClinicId: String? = null,
    val trainingFormat: String? = null,
    val registrationDeadline: String? = null,
    val targetAudience: String? = null,
    val prerequisites: List<String> = emptyList(),
    val venueName: String? = null,
    val locationDetail: LocationDto? = null
)

data class ClinicalLearningCaseDto(
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val species: String = "",
    val difficulty: String = "",
    val specialty: String = "",
    val cpdPoints: Int = 0,
    val estimatedMinutes: Int = 0,
    val patientInfo: String = "",
    val history: String = "",
    val vitals: Map<String, String> = emptyMap(),
    val imageUrls: List<String> = emptyList(),
    val totalSteps: Int = 0,
    val authorName: String = "",
    val isAccredited: Boolean = true
)

data class MentorshipRequestDto(
    val id: String = "",
    val menteeId: String = "",
    val menteeName: String = "",
    val menteeEmail: String = "",
    val menteeTitle: String = "",
    val mentorId: String = "",
    val mentorName: String = "",
    val topicArea: String = "",
    val message: String = "",
    val status: String = "PENDING",
    val createdAt: Long = 0L,
    val linkedConversationId: String? = null
)

data class CmeCertificateDto(
    val certificateId: String = "",
    val trainingId: String? = null,
    val caseId: String? = null,
    val userId: String = "",
    val certificateTitle: String = "",
    val recipientName: String = "",
    val cpdPoints: Int = 0,
    val accreditationBody: String = "",
    val issueDate: String = "",
    val verificationCode: String = "",
    val instructorOrDeanSignature: String = ""
)

data class KnowledgeArticleDto(
    val id: String = "",
    val title: String = "",
    val category: String = "",
    val species: String = "",
    val summary: String = "",
    val content: String = "",
    val author: String = "",
    val authorTitle: String = "",
    val publishedDate: String = "",
    val lastUpdatedDate: String = "",
    val readTimeMinutes: Int = 0,
    val isPeerReviewed: Boolean = true,
    val isBookmarked: Boolean = false,
    val keyTakeaways: List<String> = emptyList(),
    val references: List<ReferenceDto> = emptyList()
)

data class MentorProfileDto(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userTitle: String = "",
    val specialty: String = "",
    val experienceYears: Int = 0,
    val isAvailable: Boolean = true,
    val isOnline: Boolean = true,
    val mentorshipAreas: List<String> = emptyList(),
    val aboutMentorship: String = "",
    val activeMenteesCount: Int = 0,
    val rating: Double = 4.9,
    val qualifications: List<String> = emptyList(),
    val speciesExpertise: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val isVerified: Boolean = true,
    val completedSessionsCount: Int = 0
)

data class CmeProgressDto(
    val userId: String = "",
    val totalCpdPoints: Int = 0,
    val completedTrainingsCount: Int = 0,
    val completedClinicalCasesCount: Int = 0,
    val certificates: List<CmeCertificateDto> = emptyList(),
    val learningMinutes: Int = 0,
    val currentStreakDays: Int = 1,
    val longestStreakDays: Int = 1,
    val targetAnnualPoints: Int = 30
)

data class LearningCaseProgressDto(
    val caseId: String = "",
    val userId: String = "",
    val currentStepIndex: Int = 0,
    val selectedAnswers: Map<String, String> = emptyMap(),
    val stepResults: Map<String, Boolean> = emptyMap(),
    val score: Int = 0,
    val isCompleted: Boolean = false,
    val startedAt: String = "Just now",
    val completedAt: String? = null
)
