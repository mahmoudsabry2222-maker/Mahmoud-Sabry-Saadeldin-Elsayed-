package com.example.data.remote.dto

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * Public-safe remote projection of a verified professional badge.
 * Intentionally excludes all private evidence paths, Storage URLs, SHA-256 hashes,
 * registration/card numbers, and internal reviewer notes.
 */
@Keep
@IgnoreExtraProperties
data class ProfessionalBadgeDto(
    val badgeId: String = "",
    val type: String = "VERIFIED_VETERINARIAN",
    val publicTitleEn: String = "",
    val publicTitleAr: String = "",
    val status: String = "PENDING",
    val issuingAuthorityOrInstitution: String = "",
    val verifiedSpecialty: String? = null,
    val faculty: String? = null,
    val department: String? = null,
    val academicPosition: String? = null,
    val criteria: String? = null,
    val decisionRationale: String? = null,
    val issuedAtMillis: Long = 0L,
    val expiresAtMillis: Long? = null,
    val lastReverifiedAtMillis: Long? = null,
    val nextReverificationAtMillis: Long? = null,
    val reviewerUid: String = "",
    val auditHistoryCount: Int = 0
)

/**
 * Public badge projection stored at `publicBadgeProfiles/{uid}` for search and community cards.
 */
@Keep
@IgnoreExtraProperties
data class PublicBadgeProfileDto(
    val uid: String = "",
    val name: String = "",
    val title: String = "",
    val specialty: String = "",
    val avatarUrl: String? = null,
    val verificationStatus: String = "UNVERIFIED",
    val badges: List<ProfessionalBadgeDto> = emptyList(),
    val verifiedSpecialties: List<String> = emptyList(),
    val updatedAtMillis: Long = 0L
)
