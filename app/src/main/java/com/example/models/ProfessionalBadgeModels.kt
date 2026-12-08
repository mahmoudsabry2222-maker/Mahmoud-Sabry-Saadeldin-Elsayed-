package com.example.models

/**
 * Independently assignable official professional identity and distinction badges
 * governed by VETO Verification Center and Distinguished Committee workflows.
 */
enum class ProfessionalBadgeType(
    val titleEn: String,
    val titleAr: String,
    val shortLabelEn: String,
    val shortLabelAr: String,
    val verificationExplanationEn: String,
    val verificationExplanationAr: String,
    val supportsPeerNomination: Boolean = false,
    val defaultReverificationIntervalDays: Int? = 365
) {
    VERIFIED_VETERINARIAN(
        titleEn = "Verified Veterinarian",
        titleAr = "طبيب بيطري موثق",
        shortLabelEn = "Verified Vet",
        shortLabelAr = "طبيب موثق",
        verificationExplanationEn = "Verified veterinary practitioner identity via an official veterinary syndicate card or licensing credential reviewed by an authorized VETO reviewer.",
        verificationExplanationAr = "هوية طبيب بيطري موثقة عبر كارنيه نقابة الأطباء البيطريين أو مستند ترخيص رسمي تمت مراجعته واعتماده.",
        supportsPeerNomination = false,
        defaultReverificationIntervalDays = 730
    ),
    UNIVERSITY_FACULTY(
        titleEn = "University Faculty",
        titleAr = "هيئة تدريس جامعية",
        shortLabelEn = "Faculty",
        shortLabelAr = "أكاديمي",
        verificationExplanationEn = "Verified academic appointment supported by an official university staff ID, employment letter, or institutional credential confirmed through human review.",
        verificationExplanationAr = "تعيين أكاديمي موثق مدعوم بكارنيه هيئة التدريس أو خطاب عمل رسمي أو مستند جامعي معتمد تمت مراجعته بشرياً.",
        supportsPeerNomination = false,
        defaultReverificationIntervalDays = 365
    ),
    VERIFIED_SPECIALIST(
        titleEn = "Verified Specialist",
        titleAr = "أخصائي موثق",
        shortLabelEn = "Specialist",
        shortLabelAr = "أخصائي",
        verificationExplanationEn = "Verified postgraduate or board qualification restricted strictly to the explicitly verified veterinary specialty recorded on this badge.",
        verificationExplanationAr = "مؤهل تخصصي موثق بمستندات رسمية ومقتصر حصرياً على التخصص الدقيق المذكور في هذه الشارة دون تعميم.",
        supportsPeerNomination = false,
        defaultReverificationIntervalDays = 365
    ),
    DISTINGUISHED_PROFESSIONAL(
        titleEn = "Distinguished Professional",
        titleAr = "شخصية مهنية متميزة",
        shortLabelEn = "Distinguished",
        shortLabelAr = "متميز",
        verificationExplanationEn = "Honorary distinction conferred exclusively by the VETO Distinguished Committee based on documented veterinary leadership, clinical excellence, or scientific impact.",
        verificationExplanationAr = "تكريم مهني تمنحه حصرياً لجنة التميز في VETO بناءً على إنجازات موثقة وإسهامات علمية أو إكلينيكية بارزة.",
        supportsPeerNomination = true,
        defaultReverificationIntervalDays = null
    );

    fun localizedTitle(isArabic: Boolean): String = if (isArabic) titleAr else titleEn
    fun localizedShortLabel(isArabic: Boolean): String = if (isArabic) shortLabelAr else shortLabelEn
    fun localizedExplanation(isArabic: Boolean): String =
        if (isArabic) verificationExplanationAr else verificationExplanationEn

    companion object {
        fun fromRaw(raw: String?): ProfessionalBadgeType? {
            val cleaned = raw?.trim()?.uppercase().orEmpty()
            return values().firstOrNull { it.name == cleaned }
        }
    }
}

/**
 * Full server-governed lifecycle states for professional badges and applications.
 */
enum class ProfessionalBadgeStatus(val labelEn: String, val labelAr: String) {
    PENDING("Pending Review", "قيد المراجعة"),
    MORE_EVIDENCE_REQUIRED("More Evidence Required", "مطلوب مستندات إضافية"),
    ACTIVE("Active", "نشطة"),
    SUSPENDED("Suspended", "معلقة"),
    EXPIRED("Expired", "منتهية الصلاحية"),
    REVOKED("Revoked", "مسحوبة"),
    REJECTED("Rejected", "مرفوضة");

    fun localizedLabel(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    fun isPubliclyVisible(expiresAtMillis: Long? = null, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (this != ACTIVE) return false
        return expiresAtMillis == null || expiresAtMillis > nowMillis
    }

    companion object {
        fun fromRaw(raw: String?): ProfessionalBadgeStatus {
            val cleaned = raw?.trim()?.uppercase().orEmpty()
            return values().firstOrNull { it.name == cleaned } ?: PENDING
        }
    }
}

enum class BadgeApplicationKind(val labelEn: String, val labelAr: String) {
    SELF_APPLICATION("Self Application", "طلب شخصي"),
    NOMINATION("Peer Nomination", "ترشيح زميل");

    fun localizedLabel(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): BadgeApplicationKind {
            val cleaned = raw?.trim()?.uppercase().orEmpty()
            return values().firstOrNull { it.name == cleaned } ?: SELF_APPLICATION
        }
    }
}

enum class BadgeLifecycleOperation(
    val labelEn: String,
    val labelAr: String,
    val requiresMandatoryReason: Boolean
) {
    APPROVE("Approve Badge", "اعتماد الشارة", false),
    REJECT("Reject Application", "رفض الطلب", true),
    REQUEST_MORE_EVIDENCE("Request More Evidence", "طلب أدلة إضافية", true),
    SUSPEND("Suspend Badge", "تعليق الشارة", true),
    EXPIRE("Mark Expired", "إنهاء الصلاحية", true),
    REVOKE("Revoke Badge", "سحب الشارة", true),
    REQUEST_REVERIFICATION("Request Re-verification", "طلب إعادة توثيق", true);

    fun localizedLabel(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

enum class BadgeAuditAction(val labelEn: String, val labelAr: String) {
    SUBMITTED("Application Submitted", "تم تقديم الطلب"),
    NOMINATED("Colleague Nominated", "تم ترشيح زميل"),
    AI_PRESCREENED("AI Pre-Screening Completed", "اكتمل الفحص المبدئي بالذكاء الاصطناعي"),
    REVIEWER_FIELDS_OVERRIDDEN("Reviewer Corrected Extracted Fields", "عدّل المراجع الحقول المستخرجة"),
    APPROVED("Badge Approved", "تم اعتماد الشارة"),
    REJECTED("Application Rejected", "تم رفض الطلب"),
    MORE_EVIDENCE_REQUESTED("More Evidence Requested", "طُلبت مستندات إضافية"),
    SUSPENDED("Badge Suspended", "تم تعليق الشارة"),
    EXPIRED("Badge Expired", "انتهت صلاحية الشارة"),
    REVOKED("Badge Revoked", "تم سحب الشارة"),
    REVERIFICATION_REQUESTED("Re-verification Requested", "طُلبت إعادة التوثيق"),
    UNAUTHORIZED_ATTEMPT_BLOCKED("Unauthorized Action Blocked", "تم حظر إجراء غير مصرح به");

    fun localizedLabel(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

/**
 * Public-safe professional badge model displayed on user profiles and across community surfaces.
 *
 * Security Invariant:
 * NEVER includes private document paths, Storage URLs, SHA-256 hashes, registration/license codes,
 * or internal reviewer notes. Private evidence references live strictly in [PrivateBadgeEvidenceRef]
 * and [BadgeApplication] inside private server-enforced collections.
 */
data class ProfessionalBadge(
    val badgeId: String = "",
    val type: ProfessionalBadgeType = ProfessionalBadgeType.VERIFIED_VETERINARIAN,
    val publicTitleEn: String = type.titleEn,
    val publicTitleAr: String = type.titleAr,
    val status: ProfessionalBadgeStatus = ProfessionalBadgeStatus.PENDING,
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
    val statusNote: String? = null,
    val auditHistoryCount: Int = 0
) {
    fun isPubliclyActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        status.isPubliclyVisible(expiresAtMillis, nowMillis)

    fun localizedTitle(isArabic: Boolean): String =
        if (isArabic) publicTitleAr.ifBlank { type.titleAr } else publicTitleEn.ifBlank { type.titleEn }

    fun localizedSummaryTag(isArabic: Boolean): String {
        return when (type) {
            ProfessionalBadgeType.VERIFIED_SPECIALIST -> {
                val spec = verifiedSpecialty?.trim().orEmpty()
                if (spec.isNotBlank()) spec else type.localizedShortLabel(isArabic)
            }
            ProfessionalBadgeType.UNIVERSITY_FACULTY -> {
                academicPosition?.trim()?.takeIf { it.isNotBlank() }
                    ?: type.localizedShortLabel(isArabic)
            }
            else -> type.localizedShortLabel(isArabic)
        }
    }

    fun verifiedScopeSummary(isArabic: Boolean): String {
        return when (type) {
            ProfessionalBadgeType.VERIFIED_VETERINARIAN -> {
                val inst = issuingAuthorityOrInstitution.ifBlank {
                    if (isArabic) "جهة ترخيص بيطرية معتمدة" else "Accredited Veterinary Authority"
                }
                if (isArabic) "الجهة المُصدرة: $inst" else "Issuing Authority: $inst"
            }
            ProfessionalBadgeType.UNIVERSITY_FACULTY -> {
                val parts = listOfNotNull(
                    academicPosition?.takeIf { it.isNotBlank() },
                    department?.takeIf { it.isNotBlank() },
                    faculty?.takeIf { it.isNotBlank() },
                    issuingAuthorityOrInstitution.takeIf { it.isNotBlank() }
                )
                if (parts.isEmpty()) {
                    type.localizedExplanation(isArabic)
                } else {
                    parts.joinToString(" • ")
                }
            }
            ProfessionalBadgeType.VERIFIED_SPECIALIST -> {
                val spec = verifiedSpecialty?.takeIf { it.isNotBlank() }
                    ?: if (isArabic) "تخصص بيطري موثق" else "Verified Specialty"
                val inst = issuingAuthorityOrInstitution.takeIf { it.isNotBlank() }
                if (inst != null) {
                    if (isArabic) "التخصص الموثق: $spec • الجهة: $inst" else "Verified Specialty: $spec • Authority: $inst"
                } else {
                    if (isArabic) "التخصص الموثق: $spec" else "Verified Specialty: $spec"
                }
            }
            ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL -> {
                val cr = criteria?.takeIf { it.isNotBlank() }
                val rat = decisionRationale?.takeIf { it.isNotBlank() }
                listOfNotNull(cr, rat).joinToString("\n").ifBlank { type.localizedExplanation(isArabic) }
            }
        }
    }

    fun searchableText(): String = listOfNotNull(
        publicTitleEn,
        publicTitleAr,
        type.titleEn,
        type.titleAr,
        issuingAuthorityOrInstitution,
        verifiedSpecialty,
        faculty,
        department,
        academicPosition,
        criteria
    ).filter { it.isNotBlank() }.joinToString(" ")
}

/**
 * Private evidence reference linked strictly inside governance-protected storage (`privateBadgeEvidence`).
 * Never serialized onto public profiles, posts, cases, comments, chats, or logs.
 */
data class PrivateBadgeEvidenceRef(
    val evidenceRefId: String = "",
    val applicationId: String = "",
    val badgeId: String? = null,
    val ownerUid: String = "",
    val badgeType: ProfessionalBadgeType = ProfessionalBadgeType.VERIFIED_VETERINARIAN,
    val storagePath: String = "",
    val evidenceSha256: String = "",
    val submittedDocumentType: String = "",
    val redactedCredentialPreview: String = "",
    val aiExtractedRawSummary: String = "",
    val tamperFlags: List<String> = emptyList(),
    val internalReviewerNotes: String = "",
    val createdAtMillis: Long = 0L
)

/**
 * Governance & workflow application record representing a user request or colleague nomination
 * for one of VETO's professional identity or distinction badges.
 */
data class BadgeApplication(
    val id: String = "",
    val targetUid: String = "",
    val targetName: String = "",
    val applicantUid: String = "",
    val nominatorUid: String? = null,
    val nominatorName: String? = null,
    val applicationKind: BadgeApplicationKind = BadgeApplicationKind.SELF_APPLICATION,
    val badgeType: ProfessionalBadgeType = ProfessionalBadgeType.UNIVERSITY_FACULTY,
    val status: ProfessionalBadgeStatus = ProfessionalBadgeStatus.PENDING,
    val submittedDocumentType: String = "",
    val declaredInstitution: String = "",
    val declaredFaculty: String = "",
    val declaredDepartment: String = "",
    val declaredAcademicPosition: String = "",
    val declaredSpecialty: String = "",
    val achievementSummary: String = "",
    val nominationRationale: String = "",
    val aiExtractedName: String = "",
    val aiExtractedInstitution: String = "",
    val aiExtractedFaculty: String = "",
    val aiExtractedDepartment: String = "",
    val aiExtractedAcademicPosition: String = "",
    val aiExtractedSpecialty: String = "",
    val aiConfidenceScore: Double = 0.0,
    val aiPreCheckStatus: String = "PENDING",
    val aiDetectedIssues: List<String> = emptyList(),
    val isSuspectedFabricated: Boolean = false,
    val reviewerCorrectedInstitution: String? = null,
    val reviewerCorrectedFaculty: String? = null,
    val reviewerCorrectedDepartment: String? = null,
    val reviewerCorrectedAcademicPosition: String? = null,
    val reviewerCorrectedSpecialty: String? = null,
    val evidenceRefId: String = "",
    val privateStoragePath: String = "",
    val evidenceSha256: String = "",
    val decisionReason: String? = null,
    val decisionRationale: String? = null,
    val reviewerUid: String? = null,
    val reviewedAtMillis: Long? = null,
    val reviewVersion: Long = 1L,
    val submittedAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val linkedBadgeId: String? = null,
    val reverificationRequestedAtMillis: Long? = null
) {
    fun effectiveInstitution(): String =
        reviewerCorrectedInstitution?.takeIf { it.isNotBlank() }
            ?: aiExtractedInstitution.takeIf { it.isNotBlank() }
            ?: declaredInstitution

    fun effectiveFaculty(): String =
        reviewerCorrectedFaculty?.takeIf { it.isNotBlank() }
            ?: aiExtractedFaculty.takeIf { it.isNotBlank() }
            ?: declaredFaculty

    fun effectiveDepartment(): String =
        reviewerCorrectedDepartment?.takeIf { it.isNotBlank() }
            ?: aiExtractedDepartment.takeIf { it.isNotBlank() }
            ?: declaredDepartment

    fun effectiveAcademicPosition(): String =
        reviewerCorrectedAcademicPosition?.takeIf { it.isNotBlank() }
            ?: aiExtractedAcademicPosition.takeIf { it.isNotBlank() }
            ?: declaredAcademicPosition

    fun effectiveSpecialty(): String =
        reviewerCorrectedSpecialty?.takeIf { it.isNotBlank() }
            ?: aiExtractedSpecialty.takeIf { it.isNotBlank() }
            ?: declaredSpecialty
}

/**
 * Immutable audit trail entry stored for every badge application, override, approval,
 * rejection, suspension, expiration, revocation, reverification, and blocked unauthorized action.
 */
data class BadgeAuditEntry(
    val id: String = "",
    val badgeId: String? = null,
    val applicationId: String = "",
    val targetUid: String = "",
    val badgeType: ProfessionalBadgeType = ProfessionalBadgeType.VERIFIED_VETERINARIAN,
    val action: BadgeAuditAction = BadgeAuditAction.SUBMITTED,
    val actorUid: String = "",
    val actorRoleSummary: String = "",
    val previousStatus: String = "",
    val newStatus: String = "",
    val reason: String = "",
    val overrideSummary: String = "",
    val timestampMillis: Long = 0L
)

/**
 * Safe public projection written to `publicBadgeProfiles/{uid}` for search and cross-author rendering.
 */
data class PublicBadgeProfile(
    val uid: String = "",
    val name: String = "",
    val title: String = "",
    val specialty: String = "",
    val avatarUrl: String? = null,
    val verificationStatus: VerificationStatus = VerificationStatus.UNVERIFIED,
    val badges: List<ProfessionalBadge> = emptyList(),
    val verifiedSpecialties: List<String> = emptyList(),
    val updatedAtMillis: Long = 0L
) {
    val displayName: String get() = name
    val avatarInitials: String get() = if (name.isNotBlank()) name.take(2).uppercase() else "VT"
}

/**
 * Projection & sanitization helpers enforcing public/private isolation and expiration filtering.
 */
object BadgeSanitizer {
    val FORBIDDEN_PUBLIC_KEYS: Set<String> = setOf(
        "evidenceRefId",
        "privateEvidenceRef",
        "privateStoragePath",
        "storagePath",
        "downloadUrl",
        "evidenceSha256",
        "imageSha256",
        "submittedDocumentNumberOrCardCode",
        "licenseOrRegistrationNumber",
        "licenseNumber",
        "nationalId",
        "internalReviewerNotes",
        "aiExtractedRawSummary",
        "tamperFlags",
        "applicantEmail",
        "email",
        "phone"
    )

    fun filterActivePublicBadges(
        badges: List<ProfessionalBadge>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ProfessionalBadge> {
        return badges
            .filter { it.isPubliclyActive(nowMillis) }
            .distinctBy { "${it.type.name}:${it.verifiedSpecialty.orEmpty().lowercase()}" }
    }

    fun deriveVerifiedSpecialties(
        badges: List<ProfessionalBadge>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<String> {
        return filterActivePublicBadges(badges, nowMillis)
            .filter { it.type == ProfessionalBadgeType.VERIFIED_SPECIALIST }
            .mapNotNull { it.verifiedSpecialty?.trim()?.takeIf { s -> s.isNotBlank() } }
            .distinct()
    }

    fun sanitizeBadgeForPublic(badge: ProfessionalBadge): ProfessionalBadge {
        return badge.copy(
            statusNote = null
        )
    }

    fun toPublicProjectionMap(badge: ProfessionalBadge): Map<String, Any?> {
        return mapOf(
            "badgeId" to badge.badgeId,
            "type" to badge.type.name,
            "publicTitleEn" to badge.publicTitleEn,
            "publicTitleAr" to badge.publicTitleAr,
            "status" to badge.status.name,
            "issuingAuthorityOrInstitution" to badge.issuingAuthorityOrInstitution,
            "verifiedSpecialty" to badge.verifiedSpecialty,
            "faculty" to badge.faculty,
            "department" to badge.department,
            "academicPosition" to badge.academicPosition,
            "criteria" to badge.criteria,
            "decisionRationale" to badge.decisionRationale,
            "issuedAtMillis" to badge.issuedAtMillis,
            "expiresAtMillis" to badge.expiresAtMillis,
            "lastReverifiedAtMillis" to badge.lastReverifiedAtMillis,
            "nextReverificationAtMillis" to badge.nextReverificationAtMillis,
            "reviewerUid" to badge.reviewerUid,
            "auditHistoryCount" to badge.auditHistoryCount
        )
    }

    fun buildPublicBadgeProfile(
        user: User,
        nowMillis: Long = System.currentTimeMillis()
    ): PublicBadgeProfile {
        val activeBadges = filterActivePublicBadges(user.professionalBadges, nowMillis)
            .map(::sanitizeBadgeForPublic)
        return PublicBadgeProfile(
            uid = user.id,
            name = user.name,
            title = user.title,
            specialty = user.specialty,
            avatarUrl = user.avatarUrl,
            verificationStatus = user.verificationStatus,
            badges = activeBadges,
            verifiedSpecialties = deriveVerifiedSpecialties(activeBadges, nowMillis),
            updatedAtMillis = nowMillis
        )
    }

    fun containsPrivateEvidenceKeys(payload: Map<String, Any?>): Boolean {
        for ((key, value) in payload) {
            if (key in FORBIDDEN_PUBLIC_KEYS) return true
            if (value is Map<*, *>) {
                @Suppress("UNCHECKED_CAST")
                val nested = value.entries.associate { (k, v) -> k.toString() to v }
                if (containsPrivateEvidenceKeys(nested)) return true
            }
            if (value is Iterable<*>) {
                for (item in value) {
                    if (item is Map<*, *>) {
                        @Suppress("UNCHECKED_CAST")
                        val nested = item.entries.associate { (k, v) -> k.toString() to v }
                        if (containsPrivateEvidenceKeys(nested)) return true
                    }
                }
            }
        }
        return false
    }

    fun isOverbroadSpecialtyClaim(specialty: String): Boolean {
        val normalized = specialty.trim().lowercase()
        if (normalized.length < 3) return true
        val overbroadTerms = setOf(
            "all",
            "all specialties",
            "all veterinary medicine",
            "everything",
            "general",
            "general practice",
            "any",
            "full scope",
            "كل التخصصات",
            "جميع التخصصات",
            "عام"
        )
        return normalized in overbroadTerms
    }
}
