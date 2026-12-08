package com.example.core.security

import com.example.models.AccountStatus
import com.example.models.AppRole
import com.example.models.BadgeApplication
import com.example.models.Permission
import com.example.models.ProfessionalBadgeType
import com.example.models.User

/**
 * Single authoritative RBAC permissions matrix for VETO.
 *
 * Security invariants:
 * 1. Privileged capabilities (OWNER, ADMIN, MODERATOR, Badge Reviewer, Distinguished Committee)
 *    require verified server-minted Firebase Auth Custom Claims.
 *    Firestore `role` strings alone NEVER grant privileged permissions.
 * 2. Suspended accounts receive ZERO permissions across the entire application.
 * 3. No Admin or client action can ever suspend, delete, or demote an OWNER account.
 * 4. Only OWNER can grant or revoke ADMIN/MODERATOR/Badge Reviewer/Committee roles or App Settings.
 * 5. Ordinary ADMIN claims do NOT automatically grant University Faculty, Verified Specialist,
 *    or Distinguished Professional badge review/committee approval permissions.
 * 6. Dedicated Badge Reviewers & Distinguished Committee members do NOT receive ordinary ADMIN
 *    powers (user suspension, moderation, standard role assignment).
 * 7. No reviewer or committee member may approve, reject, suspend, expire, or revoke their own
 *    application, badge, or nomination (anti-self-approval).
 */
object RolePermissionMatrix {

    private val standardUserPermissions: Set<Permission> = setOf(
        Permission.PARTICIPATE_COMMUNITY,
        Permission.SUBMIT_VERIFICATION,
        Permission.NOMINATE_DISTINGUISHED_PROFESSIONAL
    )

    private val moderatorPermissions: Set<Permission> = standardUserPermissions + setOf(
        Permission.ACCESS_OWNER_DASHBOARD,
        Permission.VIEW_REPORTS,
        Permission.MODERATE_COMMUNITY_CONTENT,
        Permission.RESOLVE_REPORTS
    )

    private val adminPermissions: Set<Permission> = moderatorPermissions + setOf(
        Permission.VIEW_ANALYTICS_OVERVIEW,
        Permission.VIEW_ALL_USERS,
        Permission.SUSPEND_REACTIVATE_USER,
        Permission.ASSIGN_STANDARD_ROLES,
        Permission.REVIEW_VERIFICATIONS,
        Permission.VIEW_PRIVATE_VERIFICATION_DOCS,
        Permission.APPROVE_REJECT_VERIFICATIONS,
        Permission.VIEW_AUDIT_LOGS
    )

    private val badgeReviewerPermissions: Set<Permission> = setOf(
        Permission.ACCESS_VERIFICATION_CENTER,
        Permission.VIEW_PRIVATE_BADGE_EVIDENCE,
        Permission.REVIEW_FACULTY_AND_SPECIALIST_BADGES,
        Permission.MANAGE_BADGE_LIFECYCLE,
        Permission.VIEW_AUDIT_LOGS
    )

    private val distinguishedCommitteePermissions: Set<Permission> = setOf(
        Permission.ACCESS_VERIFICATION_CENTER,
        Permission.VIEW_PRIVATE_BADGE_EVIDENCE,
        Permission.REVIEW_DISTINGUISHED_BADGES,
        Permission.MANAGE_BADGE_LIFECYCLE,
        Permission.VIEW_AUDIT_LOGS
    )

    private val ownerPermissions: Set<Permission> = adminPermissions +
        badgeReviewerPermissions +
        distinguishedCommitteePermissions +
        setOf(
            Permission.MANAGE_ADMINS_MODERATORS,
            Permission.PROTECTED_FROM_MODERATION,
            Permission.MANAGE_APP_SETTINGS,
            Permission.MANAGE_BADGE_GOVERNANCE_ROLES
        )

    /**
     * Resolves effective RBAC role using trusted Auth custom claims first,
     * falling back strictly to non-privileged domain roles for regular accounts.
     */
    fun resolveEffectiveRole(user: User?): AppRole {
        if (user == null) return AppRole.VETERINARIAN
        return when {
            user.isOwnerClaim -> AppRole.OWNER
            user.isAdminClaim -> AppRole.ADMIN
            user.isModeratorClaim -> AppRole.MODERATOR
            user.appRole.isPrivilegedStaff() -> AppRole.VETERINARIAN // Never trust unbacked claimless staff role
            else -> user.appRole
        }
    }

    fun getPermissions(user: User?): Set<Permission> {
        if (user == null || user.id.isBlank()) return emptySet()
        if (user.accountStatus == AccountStatus.SUSPENDED) return emptySet()

        val base = when (resolveEffectiveRole(user)) {
            AppRole.OWNER -> ownerPermissions
            AppRole.ADMIN -> adminPermissions
            AppRole.MODERATOR -> moderatorPermissions
            AppRole.VETERINARIAN,
            AppRole.VETERINARY_STUDENT,
            AppRole.CLINIC_OWNER,
            AppRole.TRAINING_PROVIDER -> standardUserPermissions
        }

        val dynamicClaims = mutableSetOf<Permission>()
        if (user.isBadgeReviewerClaim) {
            dynamicClaims += badgeReviewerPermissions
        }
        if (user.isDistinguishedCommitteeClaim) {
            dynamicClaims += distinguishedCommitteePermissions
        }
        return base + dynamicClaims
    }

    fun hasPermission(user: User?, permission: Permission): Boolean {
        return getPermissions(user).contains(permission)
    }

    fun canAccessAdminDashboard(user: User?): Boolean {
        return hasPermission(user, Permission.ACCESS_OWNER_DASHBOARD)
    }

    fun canAccessVerificationCenter(user: User?): Boolean {
        return hasPermission(user, Permission.ACCESS_VERIFICATION_CENTER) ||
            hasPermission(user, Permission.REVIEW_FACULTY_AND_SPECIALIST_BADGES) ||
            hasPermission(user, Permission.REVIEW_DISTINGUISHED_BADGES)
    }

    fun canViewBadgeAuditLogs(user: User?): Boolean {
        if (user == null || user.id.isBlank()) return false
        if (user.accountStatus == AccountStatus.SUSPENDED) return false
        return user.isOwnerClaim || user.isBadgeReviewerClaim || user.isDistinguishedCommitteeClaim
    }

    fun canViewAnalytics(user: User?): Boolean {
        return hasPermission(user, Permission.VIEW_ANALYTICS_OVERVIEW)
    }

    fun canReviewVerifications(user: User?): Boolean {
        return hasPermission(user, Permission.APPROVE_REJECT_VERIFICATIONS)
    }

    fun canReviewTargetSubmission(actor: User?, targetUserId: String): Boolean {
        if (actor == null || actor.id.isBlank()) return false
        if (actor.id == targetUserId) return false
        return canReviewVerifications(actor)
    }

    fun canViewPrivateBadgeEvidence(user: User?): Boolean {
        return hasPermission(user, Permission.VIEW_PRIVATE_BADGE_EVIDENCE)
    }

    fun canReviewBadgeType(user: User?, badgeType: ProfessionalBadgeType): Boolean {
        if (user == null || user.id.isBlank()) return false
        if (user.accountStatus == AccountStatus.SUSPENDED) return false
        return when (badgeType) {
            ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL ->
                hasPermission(user, Permission.REVIEW_DISTINGUISHED_BADGES)
            ProfessionalBadgeType.VERIFIED_VETERINARIAN,
            ProfessionalBadgeType.UNIVERSITY_FACULTY,
            ProfessionalBadgeType.VERIFIED_SPECIALIST ->
                hasPermission(user, Permission.REVIEW_FACULTY_AND_SPECIALIST_BADGES)
        }
    }

    fun isSelfBadgeInvolvement(
        actor: User?,
        targetUid: String,
        applicantUid: String? = null,
        nominatorUid: String? = null
    ): Boolean {
        if (actor == null || actor.id.isBlank()) return true
        return actor.id == targetUid ||
            (!applicantUid.isNullOrBlank() && actor.id == applicantUid) ||
            (!nominatorUid.isNullOrBlank() && actor.id == nominatorUid)
    }

    fun canReviewBadgeApplication(actor: User?, application: BadgeApplication): Boolean {
        if (actor == null || actor.id.isBlank()) return false
        if (actor.accountStatus == AccountStatus.SUSPENDED) return false
        if (isSelfBadgeInvolvement(actor, application.targetUid, application.applicantUid, application.nominatorUid)) {
            return false
        }
        return canReviewBadgeType(actor, application.badgeType)
    }

    fun canManageBadgeLifecycle(
        actor: User?,
        badgeType: ProfessionalBadgeType,
        targetUid: String,
        applicantUid: String? = null,
        nominatorUid: String? = null
    ): Boolean {
        if (actor == null || actor.id.isBlank()) return false
        if (actor.accountStatus == AccountStatus.SUSPENDED) return false
        if (isSelfBadgeInvolvement(actor, targetUid, applicantUid, nominatorUid)) return false
        return hasPermission(actor, Permission.MANAGE_BADGE_LIFECYCLE) &&
            canReviewBadgeType(actor, badgeType)
    }

    fun canNominateColleagueForDistinguished(actor: User?, targetUid: String): Boolean {
        if (actor == null || actor.id.isBlank()) return false
        if (actor.accountStatus == AccountStatus.SUSPENDED) return false
        if (actor.id == targetUid || targetUid.isBlank()) return false
        return hasPermission(actor, Permission.NOMINATE_DISTINGUISHED_PROFESSIONAL)
    }

    fun canManageBadgeGovernanceRoles(actor: User?): Boolean {
        return hasPermission(actor, Permission.MANAGE_BADGE_GOVERNANCE_ROLES)
    }

    fun canModerateContent(user: User?): Boolean {
        return hasPermission(user, Permission.MODERATE_COMMUNITY_CONTENT)
    }

    fun canManageAdminsAndModerators(user: User?): Boolean {
        return hasPermission(user, Permission.MANAGE_ADMINS_MODERATORS)
    }

    fun canEditAppSettings(user: User?): Boolean {
        return hasPermission(user, Permission.MANAGE_APP_SETTINGS)
    }

    fun isTargetProtectedOwner(target: User): Boolean {
        return target.isOwnerClaim || target.appRole == AppRole.OWNER
    }

    fun canSuspendOrReactivateTarget(actor: User?, target: User): Boolean {
        if (actor == null || !hasPermission(actor, Permission.SUSPEND_REACTIVATE_USER)) return false
        if (actor.id == target.id) return false
        if (isTargetProtectedOwner(target)) return false
        val actorRole = resolveEffectiveRole(actor)
        val targetRole = target.appRole
        // Admins cannot suspend other Admins or Moderators unless actor is OWNER
        if ((targetRole.isPrivilegedStaff() || target.isAdminClaim || target.isModeratorClaim) &&
            actorRole != AppRole.OWNER
        ) {
            return false
        }
        return true
    }

    fun canAssignRole(actor: User?, target: User, newRole: AppRole): Boolean {
        if (actor == null || actor.id.isBlank()) return false
        if (actor.accountStatus == AccountStatus.SUSPENDED) return false
        if (actor.id == target.id) return false
        // OWNER is protected and cannot be assigned or demoted via dashboard/client calls
        if (isTargetProtectedOwner(target) || newRole == AppRole.OWNER) return false

        val actorRole = resolveEffectiveRole(actor)
        val touchesPrivilegedStaff = newRole.isPrivilegedStaff() ||
            target.isAdminClaim ||
            target.isModeratorClaim ||
            target.appRole.isPrivilegedStaff()

        return if (touchesPrivilegedStaff) {
            actorRole == AppRole.OWNER && hasPermission(actor, Permission.MANAGE_ADMINS_MODERATORS)
        } else {
            (actorRole == AppRole.OWNER || actorRole == AppRole.ADMIN) &&
                hasPermission(actor, Permission.ASSIGN_STANDARD_ROLES)
        }
    }
}
