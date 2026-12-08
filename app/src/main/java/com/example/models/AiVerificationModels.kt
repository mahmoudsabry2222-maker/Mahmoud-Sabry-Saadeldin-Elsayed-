package com.example.models

/**
 * Supported official identity document categories for AI-assisted verification.
 */
enum class SupportedDocumentType(val displayName: String, val displayNameAr: String) {
    VETERINARY_SYNDICATE_CARD("Veterinary Syndicate Membership Card", "كارنيه نقابة الأطباء البيطريين"),
    VETERINARY_STUDENT_ID("Faculty of Veterinary Medicine Student ID", "كارنيه طالب كلية الطب البيطري"),
    UNIVERSITY_STAFF_ID("University Faculty Staff ID Card", "كارنيه عضو هيئة التدريس الجامعية"),
    UNIVERSITY_EMPLOYMENT_LETTER("Official University Employment Letter", "خطاب عمل / تعيين جامعي رسمي"),
    INSTITUTIONAL_APPOINTMENT_DOCUMENT("Institutional Academic Appointment Document", "مستند تعيين أكاديمي مؤسسي"),
    SPECIALTY_BOARD_CERTIFICATE("Veterinary Specialty / Board Certificate", "شهادة تخصص بيطري / بورد معتمد"),
    DISTINCTION_ACHIEVEMENT_PORTFOLIO("Distinguished Professional Evidence Portfolio", "ملف إنجازات التميز المهني"),
    UNKNOWN("Unrecognized / Unsupported Document", "مستند غير مدعوم أو غير واضح");

    fun toRecommendedBadgeType(): ProfessionalBadgeType? = when (this) {
        VETERINARY_SYNDICATE_CARD -> ProfessionalBadgeType.VERIFIED_VETERINARIAN
        UNIVERSITY_STAFF_ID,
        UNIVERSITY_EMPLOYMENT_LETTER,
        INSTITUTIONAL_APPOINTMENT_DOCUMENT -> ProfessionalBadgeType.UNIVERSITY_FACULTY
        SPECIALTY_BOARD_CERTIFICATE -> ProfessionalBadgeType.VERIFIED_SPECIALIST
        DISTINCTION_ACHIEVEMENT_PORTFOLIO -> ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL
        VETERINARY_STUDENT_ID,
        UNKNOWN -> null
    }
}

enum class ImageQualityRating {
    GOOD,
    ACCEPTABLE,
    POOR
}

/**
 * Local validation result for document image quality, dimensions, resolution, and sanitized payload.
 */
data class ImageQualityAssessment(
    val isAcceptable: Boolean,
    val rating: ImageQualityRating,
    val widthPx: Int,
    val heightPx: Int,
    val fileSizeBytes: Int,
    val mimeType: String,
    val blurVariance: Double,
    val averageLuminance: Double,
    val luminanceStdDev: Double,
    val issues: List<String> = emptyList()
)

/**
 * Structured AI + OCR extraction output produced by the VETO Verification Analyzer.
 *
 * Security invariant: [verificationStatus] is strictly bounded to
 * [DocumentVerificationStatus.PENDING] or [DocumentVerificationStatus.NEEDS_RESUBMISSION] —
 * AI can NEVER set [DocumentVerificationStatus.APPROVED].
 */
data class AiVerificationAnalysis(
    val documentType: SupportedDocumentType,
    val extractedName: String,
    val institution: String,
    val membershipOrStudentNumber: String,
    val suggestedRole: AppRole?,
    val confidenceScore: Double,
    val imageQuality: String,
    val detectedIssues: List<String>,
    val verificationStatus: DocumentVerificationStatus,
    val categoryMatched: Boolean = true,
    val analysisSource: String = "MLKit+FirebaseAI",
    val recommendedBadgeType: ProfessionalBadgeType? = documentType.toRecommendedBadgeType(),
    val faculty: String = "",
    val department: String = "",
    val academicPosition: String = "",
    val verifiedSpecialty: String = "",
    val achievementSummary: String = "",
    val tamperOrFabricationWarnings: List<String> = emptyList(),
    val isSuspectedFabricated: Boolean = false
)

/**
 * Aggregated metrics displayed in the Owner Admin Dashboard Overview module.
 */
data class AdminDashboardStats(
    val totalUsers: Int = 0,
    val verifiedVets: Int = 0,
    val verifiedStudents: Int = 0,
    val pendingVerifications: Int = 0,
    val rejectedVerifications: Int = 0,
    val reportedContentCount: Int = 0,
    val activeClinics: Int = 0,
    val trainingProviders: Int = 0,
    val suspendedUsers: Int = 0
)

/**
 * Target types covered by community moderation queue.
 */
enum class ModeratedContentType {
    POST,
    COMMENT,
    MARKETPLACE_LISTING,
    EMERGENCY_CASE,
    CHAT_MESSAGE
}

enum class ModerationReportStatus {
    OPEN,
    REMOVED,
    DISMISSED
}

data class ModerationReportItem(
    val id: String,
    val targetCollection: String,
    val targetId: String,
    val contentType: ModeratedContentType,
    val titleOrPreview: String,
    val authorId: String,
    val authorName: String,
    val reporterId: String,
    val reason: String,
    val details: String = "",
    val status: ModerationReportStatus = ModerationReportStatus.OPEN,
    val createdAtMillis: Long = 0L
)

/**
 * Governance & verification feature controls exclusively editable by OWNER.
 */
data class AdminAppSettings(
    val verificationRequiredForPublishing: Boolean = false,
    val aiVerificationPreCheckEnabled: Boolean = true,
    val maxVerificationUploadSizeMb: Int = 8,
    val minimumAiConfidenceThreshold: Double = 0.55,
    val maintenanceBannerMessage: String = "",
    val updatedByUid: String = "",
    val updatedAtMillis: Long = 0L
)
