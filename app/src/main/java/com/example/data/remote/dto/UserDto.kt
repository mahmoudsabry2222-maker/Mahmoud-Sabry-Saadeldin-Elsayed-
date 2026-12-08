package com.example.data.remote.dto

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

/**
 * Remote schema representation of a VETO user profile.
 */
@Keep
@IgnoreExtraProperties
data class UserDto(
    val id: String = "",
    val name: String = "",
    val title: String = "",
    val email: String = "",
    val role: String = "VETERINARIAN",
    val verified: Boolean = false,
    val specialty: String? = null,
    val avatarUrl: String? = null,
    val profilePhotoPath: String? = null,
    val clinicAffiliation: String? = null,
    val yearsExperience: Int = 0,
    val bio: String = "",
    val licenseNumber: String = "",
    val phone: String = "",
    val location: String = "",
    val education: List<String> = emptyList(),
    val certifications: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val badges: List<String> = emptyList(),
    val totalCasesShared: Int = 0,
    val totalConsultationsGiven: Int = 0,
    val endorsementCount: Int = 0,
    val cpdPoints: Int = 0,
    val memberSince: String = "",
    val isOnline: Boolean = false,
    val profileVisibility: String = "PUBLIC",
    val verificationStatus: String = "UNVERIFIED",
    val appRole: String? = null,
    val documentVerificationStatus: String? = null,
    val accountStatus: String = "ACTIVE",
    val suspensionReason: String? = null,
    val appointedByUid: String? = null,
    val appointedByEmail: String? = null,
    val appointedAtMillis: Long? = null,
    val staffStatus: String? = null,
    val professionalType: String? = null,
    @get:PropertyName("isBadgeReviewerClaim")
    @PropertyName("isBadgeReviewerClaim")
    val isBadgeReviewerClaim: Boolean = false,
    @get:PropertyName("isDistinguishedCommitteeClaim")
    @PropertyName("isDistinguishedCommitteeClaim")
    val isDistinguishedCommitteeClaim: Boolean = false,
    val professionalBadges: List<ProfessionalBadgeDto> = emptyList(),
    val verifiedSpecialties: List<String> = emptyList()
)
