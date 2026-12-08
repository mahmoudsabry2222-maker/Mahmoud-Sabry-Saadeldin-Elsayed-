package com.example.models

enum class UserType(val displayName: String) {
    STUDENT("Veterinary Student"),
    INTERN("Intern"),
    FRESH_GRADUATE("Fresh Graduate"),
    VETERINARIAN("Veterinarian"),
    SPECIALIST("Specialist"),
    CLINIC_OWNER("Clinic Owner"),
    TRAINER("Veterinary Trainer"),
    RESEARCHER("Veterinary Researcher"),
    COMPANY("Veterinary Company")
}

enum class VerificationStatus(val displayName: String) {
    UNVERIFIED("Unverified"),
    PENDING("Pending Verification"),
    VERIFIED("Verified"),
    REJECTED("Action Required")
}

enum class BadgeType(val title: String, val iconDescription: String) {
    VERIFIED_VET("Verified Veterinarian", "Official license verified"),
    CASE_EXPERT("Case Expert", "50+ clinical case contributions"),
    HELPFUL_VET("Helpful Veterinarian", "100+ community solutions"),
    TRAINER("Certified Trainer", "Accredited workshop instructor"),
    COMMUNITY_CONTRIBUTOR("Community Contributor", "Top 5% active discussions")
}

data class User(
    val id: String = "",
    val name: String = "",
    val title: String = "Veterinary Professional",
    val specialty: String = "General Practice",
    val userType: UserType = UserType.VETERINARIAN,
    val clinicName: String? = null,
    val location: String = "Global Veterinary Network",
    val email: String = "",
    val city: String = "",
    val country: String = "",
    val avatarUrl: String? = null,
    val profilePhotoPath: String? = null,
    val avatarInitials: String = if (name.isNotBlank()) name.take(2).uppercase() else "VT",
    val verificationStatus: VerificationStatus = VerificationStatus.UNVERIFIED,
    val bio: String = "",
    val experienceYears: Int = 0,
    val education: String = "",
    val skills: List<String> = emptyList(),
    val certifications: List<String> = emptyList(),
    val languages: List<String> = listOf("English", "Arabic"),
    val stats: UserStats = UserStats(),
    val badges: List<BadgeType> = emptyList(),
    val isFollowing: Boolean = false,
    val appRole: AppRole = userType.toDefaultAppRole(),
    val documentVerificationStatus: DocumentVerificationStatus = verificationStatus.toDocumentVerificationStatus(),
    val accountStatus: AccountStatus = AccountStatus.ACTIVE,
    val suspensionReason: String? = null,
    val isOwnerClaim: Boolean = false,
    val isAdminClaim: Boolean = false,
    val isModeratorClaim: Boolean = false,
    val isBadgeReviewerClaim: Boolean = false,
    val isDistinguishedCommitteeClaim: Boolean = false,
    val appointedByUid: String? = null,
    val appointedByEmail: String? = null,
    val appointedAtMillis: Long? = null,
    val staffStatus: String? = null,
    val professionalBadges: List<ProfessionalBadge> = emptyList(),
    val verifiedSpecialties: List<String> = emptyList()
) {
    fun activeProfessionalBadges(nowMillis: Long = System.currentTimeMillis()): List<ProfessionalBadge> {
        val active = BadgeSanitizer.filterActivePublicBadges(professionalBadges, nowMillis)
        if (active.isNotEmpty()) return active
        // Backward-compatibility bridge for verified practitioners without explicit badge documents yet
        if (verificationStatus == VerificationStatus.VERIFIED && userType != UserType.STUDENT) {
            return listOf(
                ProfessionalBadge(
                    badgeId = "legacy_vet_$id",
                    type = ProfessionalBadgeType.VERIFIED_VETERINARIAN,
                    status = ProfessionalBadgeStatus.ACTIVE,
                    issuingAuthorityOrInstitution = clinicName?.takeIf { it.isNotBlank() } ?: location
                )
            )
        }
        return emptyList()
    }
}

data class UserStats(
    val postsCount: Int = 0,
    val casesCount: Int = 0,
    val helpfulAnswers: Int = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val reputationPoints: Int = 0
)
