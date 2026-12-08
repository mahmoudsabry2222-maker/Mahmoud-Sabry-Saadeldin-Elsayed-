package com.example.models

enum class VerificationType(val displayName: String, val description: String) {
    VETERINARIAN("Licensed Veterinarian", "Provide veterinary medical license or registration number"),
    CLINIC("Veterinary Clinic / Hospital", "Provide commercial clinic registration or accreditation"),
    TRAINER("Veterinary Trainer / Educator", "Provide academic credential or board certification"),
    COMPANY("Veterinary Supply / Pharma Company", "Provide corporate registry and veterinary authorization")
}

enum class RegistrationCategory(val displayName: String, val displayNameAr: String) {
    SYNDICATE_LICENSE("Veterinary Syndicate Registration / License", "قيد / ترخيص نقابة الأطباء البيطريين"),
    STUDENT_REGISTRATION("University Student Registration", "رقم القيد الجامعي للطالب")
}

data class VerificationSubmission(
    val id: String,
    val userId: String,
    val type: VerificationType,
    val fullNameOrEntity: String,
    val licenseOrRegistrationNumber: String = "",
    val issuingAuthorityOrCountry: String = "",
    val graduationOrEstablishmentYear: String = "",
    val notes: String = "",
    val status: VerificationStatus = VerificationStatus.PENDING,
    val submittedTimestamp: String,
    val documentType: SupportedDocumentType = SupportedDocumentType.UNKNOWN,
    val suggestedRole: AppRole? = null,
    val confidenceScore: Double = 0.0,
    val imageQuality: String = "UNSPECIFIED",
    val detectedIssues: List<String> = emptyList(),
    val documentVerificationStatus: DocumentVerificationStatus = status.toDocumentVerificationStatus(),
    val storagePath: String? = null,
    val imageSha256: String? = null,
    val rejectionReason: String? = null,
    val reviewedByUid: String? = null,
    val reviewedAtMillis: Long? = null,
    val submittedAtMillis: Long = 0L,
    val applicantEmail: String = "",
    val registrationCategory: RegistrationCategory = if (documentType == SupportedDocumentType.VETERINARY_STUDENT_ID) {
        RegistrationCategory.STUDENT_REGISTRATION
    } else {
        RegistrationCategory.SYNDICATE_LICENSE
    }
) {
    /**
     * Never treat a university student registration number as a professional veterinary license.
     */
    val isProfessionalLicenseNumber: Boolean
        get() = documentType == SupportedDocumentType.VETERINARY_SYNDICATE_CARD &&
            registrationCategory == RegistrationCategory.SYNDICATE_LICENSE &&
            licenseOrRegistrationNumber.isNotBlank()
}
