package com.example.models

/**
 * Authoritative RBAC application roles enforced across UI, repositories, Cloud Functions,
 * Firestore security rules, and Firebase Storage rules.
 *
 * Keep `appRole` strictly separate from `documentVerificationStatus` — credential verification
 * never grants administrative privileges, and ordinary profile edits cannot escalate `appRole`.
 */
enum class AppRole(val displayName: String, val displayNameAr: String) {
    OWNER("Owner", "المالك"),
    ADMIN("Administrator", "مسؤول"),
    MODERATOR("Community Moderator", "مشرف المجتمع"),
    VETERINARIAN("Veterinarian", "طبيب بيطري"),
    VETERINARY_STUDENT("Veterinary Student", "طالب طب بيطري"),
    CLINIC_OWNER("Clinic Owner", "مالك عيادة"),
    TRAINING_PROVIDER("Training Provider", "مقدم تدريب");

    fun isPrivilegedStaff(): Boolean = this == OWNER || this == ADMIN || this == MODERATOR
}

/**
 * 5-state lifecycle for AI-assisted, human-reviewed professional identity verification.
 * AI can only transition to PENDING or NEEDS_RESUBMISSION — never APPROVED.
 */
enum class DocumentVerificationStatus(val displayName: String, val displayNameAr: String) {
    NOT_SUBMITTED("Not Submitted", "لم يتم التقديم"),
    PENDING("Pending Review", "قيد المراجعة"),
    APPROVED("Approved", "معتمد"),
    REJECTED("Rejected", "مرفوض"),
    NEEDS_RESUBMISSION("Needs Resubmission", "يتطلب إعادة التقديم")
}

/**
 * Account governance status enforced by Owner / Admin moderation.
 */
enum class AccountStatus(val displayName: String, val displayNameAr: String) {
    ACTIVE("Active", "نشط"),
    SUSPENDED("Suspended", "موقوف")
}

/**
 * Fine-grained authorization capabilities evaluated by [com.example.core.security.RolePermissionMatrix].
 */
enum class Permission {
    ACCESS_OWNER_DASHBOARD,
    VIEW_ANALYTICS_OVERVIEW,
    VIEW_ALL_USERS,
    SUSPEND_REACTIVATE_USER,
    ASSIGN_STANDARD_ROLES,
    MANAGE_ADMINS_MODERATORS,
    PROTECTED_FROM_MODERATION,
    REVIEW_VERIFICATIONS,
    VIEW_PRIVATE_VERIFICATION_DOCS,
    APPROVE_REJECT_VERIFICATIONS,
    MODERATE_COMMUNITY_CONTENT,
    VIEW_REPORTS,
    RESOLVE_REPORTS,
    VIEW_AUDIT_LOGS,
    MANAGE_APP_SETTINGS,
    PARTICIPATE_COMMUNITY,
    SUBMIT_VERIFICATION,
    ACCESS_VERIFICATION_CENTER,
    VIEW_PRIVATE_BADGE_EVIDENCE,
    REVIEW_FACULTY_AND_SPECIALIST_BADGES,
    REVIEW_DISTINGUISHED_BADGES,
    MANAGE_BADGE_LIFECYCLE,
    NOMINATE_DISTINGUISHED_PROFESSIONAL,
    MANAGE_BADGE_GOVERNANCE_ROLES
}

fun UserType.toDefaultAppRole(): AppRole = when (this) {
    UserType.STUDENT -> AppRole.VETERINARY_STUDENT
    UserType.CLINIC_OWNER -> AppRole.CLINIC_OWNER
    UserType.TRAINER -> AppRole.TRAINING_PROVIDER
    else -> AppRole.VETERINARIAN
}

fun AppRole.toUserTypeFallback(): UserType = when (this) {
    AppRole.VETERINARY_STUDENT -> UserType.STUDENT
    AppRole.CLINIC_OWNER -> UserType.CLINIC_OWNER
    AppRole.TRAINING_PROVIDER -> UserType.TRAINER
    else -> UserType.VETERINARIAN
}

fun VerificationStatus.toDocumentVerificationStatus(): DocumentVerificationStatus = when (this) {
    VerificationStatus.UNVERIFIED -> DocumentVerificationStatus.NOT_SUBMITTED
    VerificationStatus.PENDING -> DocumentVerificationStatus.PENDING
    VerificationStatus.VERIFIED -> DocumentVerificationStatus.APPROVED
    VerificationStatus.REJECTED -> DocumentVerificationStatus.REJECTED
}

fun DocumentVerificationStatus.toLegacyVerificationStatus(): VerificationStatus = when (this) {
    DocumentVerificationStatus.NOT_SUBMITTED -> VerificationStatus.UNVERIFIED
    DocumentVerificationStatus.PENDING -> VerificationStatus.PENDING
    DocumentVerificationStatus.APPROVED -> VerificationStatus.VERIFIED
    DocumentVerificationStatus.REJECTED,
    DocumentVerificationStatus.NEEDS_RESUBMISSION -> VerificationStatus.REJECTED
}
