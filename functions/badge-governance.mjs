export const PROFESSIONAL_BADGE_TYPES = Object.freeze([
  'VERIFIED_VETERINARIAN',
  'UNIVERSITY_FACULTY',
  'VERIFIED_SPECIALIST',
  'DISTINGUISHED_PROFESSIONAL'
]);

export const PROFESSIONAL_BADGE_STATUSES = Object.freeze([
  'PENDING',
  'MORE_EVIDENCE_REQUIRED',
  'ACTIVE',
  'SUSPENDED',
  'EXPIRED',
  'REVOKED',
  'REJECTED'
]);

export const LIFECYCLE_OPERATIONS = Object.freeze([
  'APPROVE',
  'REJECT',
  'REQUEST_MORE_EVIDENCE',
  'SUSPEND',
  'EXPIRE',
  'REVOKE',
  'REQUEST_REVERIFICATION'
]);

export const REASON_REQUIRED_OPERATIONS = Object.freeze([
  'REJECT',
  'REQUEST_MORE_EVIDENCE',
  'SUSPEND',
  'EXPIRE',
  'REVOKE',
  'REQUEST_REVERIFICATION'
]);

export const FORBIDDEN_PUBLIC_KEYS = Object.freeze([
  'evidenceRefId',
  'privateEvidenceRef',
  'privateStoragePath',
  'storagePath',
  'downloadUrl',
  'evidenceSha256',
  'imageSha256',
  'submittedDocumentNumberOrCardCode',
  'licenseOrRegistrationNumber',
  'licenseNumber',
  'nationalId',
  'internalReviewerNotes',
  'aiExtractedRawSummary',
  'tamperFlags',
  'applicantEmail',
  'email',
  'phone'
]);

export const BADGE_TITLES = Object.freeze({
  VERIFIED_VETERINARIAN: {
    en: 'Verified Veterinarian',
    ar: 'طبيب بيطري موثق'
  },
  UNIVERSITY_FACULTY: {
    en: 'University Faculty',
    ar: 'هيئة تدريس جامعية'
  },
  VERIFIED_SPECIALIST: {
    en: 'Verified Specialist',
    ar: 'أخصائي موثق'
  },
  DISTINGUISHED_PROFESSIONAL: {
    en: 'Distinguished Professional',
    ar: 'شخصية مهنية متميزة'
  }
});

const OVERBROAD_SPECIALTY_TERMS = new Set([
  'all',
  'all specialties',
  'all veterinary medicine',
  'everything',
  'general',
  'general practice',
  'any',
  'full scope',
  'كل التخصصات',
  'جميع التخصصات',
  'عام'
]);

export class BadgeGovernanceError extends Error {
  constructor(code, message, auditBlocked = false) {
    super(message);
    this.name = 'BadgeGovernanceError';
    this.code = code;
    this.auditBlocked = auditBlocked;
  }
}

export function isOwnerClaim(token = {}) {
  return token?.owner === true || token?.role === 'OWNER';
}

export function isBadgeReviewerClaim(token = {}) {
  return isOwnerClaim(token) || token?.badgeReviewer === true;
}

export function isDistinguishedCommitteeClaim(token = {}) {
  return isOwnerClaim(token) || token?.distinguishedCommittee === true;
}

/**
 * Enforces strict permission separation:
 * - Ordinary ADMIN (`admin: true` without `badgeReviewer` or `owner`) CANNOT review/modify
 *   University Faculty, Verified Specialist, or Distinguished Professional badges.
 * - Distinguished Committee CANNOT review/modify University Faculty or Verified Specialist
 *   unless explicitly holding `badgeReviewer` or `owner`.
 * - Badge Reviewer CANNOT review/modify Distinguished Professional unless explicitly holding
 *   `distinguishedCommittee` or `owner`.
 */
export function hasSeparatedBadgeAuthority(token = {}, badgeType) {
  if (!token || token.suspended === true) return false;
  if (badgeType === 'DISTINGUISHED_PROFESSIONAL') {
    return isDistinguishedCommitteeClaim(token);
  }
  return isBadgeReviewerClaim(token);
}

export function describeActorGovernanceRole(token = {}) {
  if (isOwnerClaim(token)) return 'OWNER';
  const parts = [];
  if (token.badgeReviewer === true) parts.push('BADGE_REVIEWER');
  if (token.distinguishedCommittee === true) parts.push('DISTINGUISHED_COMMITTEE');
  if (token.admin === true || token.role === 'ADMIN') parts.push('ADMIN');
  return parts.length ? parts.join('+') : 'STANDARD_USER';
}

export function isSelfBadgeInvolvement(actorUid, { targetUid, applicantUid, nominatorUid } = {}) {
  if (!actorUid) return true;
  if (targetUid && actorUid === targetUid) return true;
  if (applicantUid && actorUid === applicantUid) return true;
  if (nominatorUid && actorUid === nominatorUid) return true;
  return false;
}

export function isOverbroadSpecialty(specialty) {
  const normalized = String(specialty || '').trim().toLowerCase();
  if (normalized.length < 3) return true;
  return OVERBROAD_SPECIALTY_TERMS.has(normalized);
}

export function clampAiPreCheckStatus(rawAiStatus, { isSuspectedFabricated = false } = {}) {
  if (isSuspectedFabricated) return 'NEEDS_RESUBMISSION';
  return rawAiStatus === 'PENDING' ? 'PENDING' : 'NEEDS_RESUBMISSION';
}

export function validateBadgeSubmission(input = {}, callerUid) {
  if (!callerUid || typeof callerUid !== 'string') {
    throw new BadgeGovernanceError('unauthenticated', 'Authentication is required');
  }

  const badgeType = String(input.badgeType || '').trim().toUpperCase();
  if (!PROFESSIONAL_BADGE_TYPES.includes(badgeType)) {
    throw new BadgeGovernanceError('invalid-argument', `Unsupported badgeType: ${badgeType || 'EMPTY'}`);
  }

  const applicationKind = String(input.applicationKind || 'SELF_APPLICATION').trim().toUpperCase();
  if (!['SELF_APPLICATION', 'NOMINATION'].includes(applicationKind)) {
    throw new BadgeGovernanceError('invalid-argument', `Invalid applicationKind: ${applicationKind}`);
  }

  if (applicationKind === 'NOMINATION' && badgeType !== 'DISTINGUISHED_PROFESSIONAL') {
    throw new BadgeGovernanceError(
      'invalid-argument',
      'Peer nomination is supported exclusively for DISTINGUISHED_PROFESSIONAL'
    );
  }

  const targetUid = applicationKind === 'NOMINATION'
    ? String(input.targetUid || '').trim()
    : (String(input.targetUid || '').trim() || callerUid);

  if (applicationKind === 'SELF_APPLICATION' && targetUid !== callerUid) {
    throw new BadgeGovernanceError(
      'permission-denied',
      'Self-applications may only target your own authenticated UID'
    );
  }

  if (applicationKind === 'NOMINATION') {
    if (!targetUid) {
      throw new BadgeGovernanceError('invalid-argument', 'targetUid is required for peer nominations');
    }
    if (targetUid === callerUid) {
      throw new BadgeGovernanceError('failed-precondition', 'Self-nomination as a peer is not permitted; use SELF_APPLICATION');
    }
  }

  if (input.isSuspectedFabricated === true) {
    throw new BadgeGovernanceError(
      'failed-precondition',
      'Submitted evidence failed anti-tamper screening and cannot enter human review'
    );
  }

  const privateStoragePath = String(input.privateStoragePath || input.storagePath || '').trim();
  if (privateStoragePath) {
    const allowedPrefix1 = `badgeEvidence/${callerUid}/`;
    const allowedPrefix2 = `verificationDocuments/${callerUid}/`;
    if (!privateStoragePath.startsWith(allowedPrefix1) && !privateStoragePath.startsWith(allowedPrefix2)) {
      throw new BadgeGovernanceError(
        'permission-denied',
        'Evidence storage path must belong to the authenticated submitting user'
      );
    }
  }

  const institution = String(input.declaredInstitution || input.aiExtractedInstitution || '').trim();
  const specialty = String(input.declaredSpecialty || input.aiExtractedSpecialty || '').trim();
  const achievementSummary = String(input.achievementSummary || '').trim();
  const nominationRationale = String(input.nominationRationale || '').trim();

  if (badgeType === 'UNIVERSITY_FACULTY' && !institution) {
    throw new BadgeGovernanceError(
      'invalid-argument',
      'University or institution name is required for UNIVERSITY_FACULTY verification'
    );
  }

  if (badgeType === 'VERIFIED_SPECIALIST') {
    if (!specialty) {
      throw new BadgeGovernanceError(
        'invalid-argument',
        'Explicit veterinary specialty is required for VERIFIED_SPECIALIST verification'
      );
    }
    if (isOverbroadSpecialty(specialty)) {
      throw new BadgeGovernanceError(
        'invalid-argument',
        'Overbroad specialty claims are not allowed; specify the exact verified specialty'
      );
    }
  }

  if (badgeType === 'DISTINGUISHED_PROFESSIONAL') {
    if (!achievementSummary && !nominationRationale) {
      throw new BadgeGovernanceError(
        'invalid-argument',
        'Documented achievements or committee nomination rationale is required'
      );
    }
  }

  return {
    badgeType,
    applicationKind,
    targetUid,
    applicantUid: callerUid,
    nominatorUid: applicationKind === 'NOMINATION' ? callerUid : null,
    status: 'PENDING', // Server-enforced: client can NEVER self-grant ACTIVE/APPROVED
    aiPreCheckStatus: clampAiPreCheckStatus(input.aiPreCheckStatus, {
      isSuspectedFabricated: input.isSuspectedFabricated === true
    }),
    privateStoragePath,
    institution,
    specialty
  };
}

export function validateBadgeLifecycleTransition({
  actorUid,
  actorClaims = {},
  application = null,
  existingBadge = null,
  badgeType,
  targetUid,
  operation,
  reason = '',
  overrides = {},
  expiresAtMillis = null,
  expectedReviewVersion = null,
  nowMillis = Date.now()
}) {
  if (!actorUid) {
    throw new BadgeGovernanceError('unauthenticated', 'User must be authenticated');
  }

  const resolvedType = badgeType || application?.badgeType || existingBadge?.type;
  if (!PROFESSIONAL_BADGE_TYPES.includes(resolvedType)) {
    throw new BadgeGovernanceError('invalid-argument', `Invalid badgeType: ${resolvedType}`);
  }

  if (!LIFECYCLE_OPERATIONS.includes(operation)) {
    throw new BadgeGovernanceError('invalid-argument', `Unsupported lifecycle operation: ${operation}`);
  }

  if (!hasSeparatedBadgeAuthority(actorClaims, resolvedType)) {
    const reqRole = resolvedType === 'DISTINGUISHED_PROFESSIONAL'
      ? 'Distinguished Committee or Owner'
      : 'Badge Reviewer or Owner';
    throw new BadgeGovernanceError(
      'permission-denied',
      `Permission denied: ${reqRole} claim is required to manage ${resolvedType}`,
      true
    );
  }

  const resolvedTargetUid = targetUid || application?.targetUid;
  if (!resolvedTargetUid) {
    throw new BadgeGovernanceError('invalid-argument', 'Target user UID is required');
  }

  if (
    isSelfBadgeInvolvement(actorUid, {
      targetUid: resolvedTargetUid,
      applicantUid: application?.applicantUid,
      nominatorUid: application?.nominatorUid
    })
  ) {
    throw new BadgeGovernanceError(
      'failed-precondition',
      'Anti-self-approval policy: reviewers and committee members cannot approve, modify, or revoke their own badge or nomination',
      true
    );
  }

  if (
    expectedReviewVersion != null &&
    application?.reviewVersion != null &&
    Number(expectedReviewVersion) !== Number(application.reviewVersion)
  ) {
    throw new BadgeGovernanceError(
      'failed-precondition',
      'Concurrent review conflict: another reviewer updated this application. Reload before deciding.'
    );
  }

  const cleanReason = String(reason || '').trim();
  if (REASON_REQUIRED_OPERATIONS.includes(operation) && cleanReason.length === 0) {
    throw new BadgeGovernanceError(
      'invalid-argument',
      `A non-blank reason is mandatory for operation '${operation}'`
    );
  }

  const previousStatus = existingBadge?.status || application?.status || 'PENDING';
  const nextStatus = (() => {
    switch (operation) {
      case 'APPROVE':
        return 'ACTIVE';
      case 'REJECT':
        return 'REJECTED';
      case 'REQUEST_MORE_EVIDENCE':
        return 'MORE_EVIDENCE_REQUIRED';
      case 'SUSPEND':
        return 'SUSPENDED';
      case 'EXPIRE':
        return 'EXPIRED';
      case 'REVOKE':
        return 'REVOKED';
      case 'REQUEST_REVERIFICATION':
        return existingBadge?.status === 'ACTIVE' ? 'ACTIVE' : 'MORE_EVIDENCE_REQUIRED';
      default:
        return previousStatus;
    }
  })();

  const effectiveInstitution = String(
    overrides?.institution ??
      existingBadge?.issuingAuthorityOrInstitution ??
      application?.reviewerCorrectedInstitution ??
      application?.aiExtractedInstitution ??
      application?.declaredInstitution ??
      (resolvedType === 'DISTINGUISHED_PROFESSIONAL' ? 'VETO Distinguished Committee' : '')
  ).trim();

  const effectiveFaculty = String(
    overrides?.faculty ??
      existingBadge?.faculty ??
      application?.reviewerCorrectedFaculty ??
      application?.aiExtractedFaculty ??
      application?.declaredFaculty ??
      ''
  ).trim();

  const effectiveDepartment = String(
    overrides?.department ??
      existingBadge?.department ??
      application?.reviewerCorrectedDepartment ??
      application?.aiExtractedDepartment ??
      application?.declaredDepartment ??
      ''
  ).trim();

  const effectiveAcademicPosition = String(
    overrides?.academicPosition ??
      existingBadge?.academicPosition ??
      application?.reviewerCorrectedAcademicPosition ??
      application?.aiExtractedAcademicPosition ??
      application?.declaredAcademicPosition ??
      ''
  ).trim();

  const effectiveSpecialty = String(
    overrides?.verifiedSpecialty ??
      existingBadge?.verifiedSpecialty ??
      application?.reviewerCorrectedSpecialty ??
      application?.aiExtractedSpecialty ??
      application?.declaredSpecialty ??
      ''
  ).trim();

  if (operation === 'APPROVE' && resolvedType === 'VERIFIED_SPECIALIST') {
    if (!effectiveSpecialty || isOverbroadSpecialty(effectiveSpecialty)) {
      throw new BadgeGovernanceError(
        'invalid-argument',
        'Approving VERIFIED_SPECIALIST requires an explicit, narrow verified specialty'
      );
    }
  }

  const effectiveCriteria = String(
    overrides?.criteria ??
      existingBadge?.criteria ??
      application?.achievementSummary ??
      application?.nominationRationale ??
      ''
  ).trim();

  const effectiveRationale = String(
    overrides?.decisionRationale ??
      cleanReason ??
      existingBadge?.decisionRationale ??
      ''
  ).trim();

  if (operation === 'APPROVE' && resolvedType === 'DISTINGUISHED_PROFESSIONAL' && !effectiveRationale && !effectiveCriteria) {
    throw new BadgeGovernanceError(
      'invalid-argument',
      'Distinguished Professional approval requires committee criteria or decision rationale'
    );
  }

  const titles = BADGE_TITLES[resolvedType];
  const defaultReverifDays = resolvedType === 'DISTINGUISHED_PROFESSIONAL'
    ? null
    : (resolvedType === 'VERIFIED_VETERINARIAN' ? 730 : 365);

  const badgeId = existingBadge?.badgeId ||
    application?.linkedBadgeId ||
    `badge_${resolvedType.toLowerCase()}_${resolvedTargetUid.slice(0, 8)}_${nowMillis}`;

  const computedNextReverif = (() => {
    if (operation === 'REQUEST_REVERIFICATION') return nowMillis;
    if (operation === 'APPROVE' && defaultReverifDays != null) {
      return nowMillis + defaultReverifDays * 24 * 60 * 60 * 1000;
    }
    return existingBadge?.nextReverificationAtMillis ?? null;
  })();

  const updatedBadge = {
    badgeId,
    type: resolvedType,
    publicTitleEn: titles.en,
    publicTitleAr: titles.ar,
    status: nextStatus,
    issuingAuthorityOrInstitution: effectiveInstitution,
    verifiedSpecialty: resolvedType === 'VERIFIED_SPECIALIST' ? effectiveSpecialty : null,
    faculty: resolvedType === 'UNIVERSITY_FACULTY' ? (effectiveFaculty || null) : null,
    department: resolvedType === 'UNIVERSITY_FACULTY' ? (effectiveDepartment || null) : null,
    academicPosition: resolvedType === 'UNIVERSITY_FACULTY' ? (effectiveAcademicPosition || null) : null,
    criteria: resolvedType === 'DISTINGUISHED_PROFESSIONAL' ? (effectiveCriteria || null) : null,
    decisionRationale: resolvedType === 'DISTINGUISHED_PROFESSIONAL' ? (effectiveRationale || null) : null,
    issuedAtMillis: existingBadge?.issuedAtMillis && existingBadge.issuedAtMillis > 0
      ? existingBadge.issuedAtMillis
      : (operation === 'APPROVE' ? nowMillis : 0),
    expiresAtMillis: operation === 'EXPIRE'
      ? nowMillis
      : (expiresAtMillis != null ? Number(expiresAtMillis) : (existingBadge?.expiresAtMillis ?? null)),
    lastReverifiedAtMillis: operation === 'APPROVE'
      ? nowMillis
      : (existingBadge?.lastReverifiedAtMillis ?? null),
    nextReverificationAtMillis: computedNextReverif,
    reviewerUid: actorUid,
    statusNote: cleanReason || null,
    auditHistoryCount: Number(existingBadge?.auditHistoryCount || 0) + 1
  };

  const auditAction = (() => {
    switch (operation) {
      case 'APPROVE': return 'APPROVED';
      case 'REJECT': return 'REJECTED';
      case 'REQUEST_MORE_EVIDENCE': return 'MORE_EVIDENCE_REQUESTED';
      case 'SUSPEND': return 'SUSPENDED';
      case 'EXPIRE': return 'EXPIRED';
      case 'REVOKE': return 'REVOKED';
      case 'REQUEST_REVERIFICATION': return 'REVERIFICATION_REQUESTED';
      default: return 'SUBMITTED';
    }
  })();

  return {
    badgeId,
    resolvedType,
    previousStatus,
    nextStatus,
    auditAction,
    cleanReason,
    updatedBadge
  };
}

export function isPublicBadgeActive(badge, nowMillis = Date.now()) {
  if (!badge || badge.status !== 'ACTIVE') return false;
  if (badge.expiresAtMillis != null && Number(badge.expiresAtMillis) <= nowMillis) return false;
  return true;
}

/**
 * Strips any internal/private fields so only safe badge attributes appear on public profiles/DTOs.
 */
export function buildPublicBadgeProjection(badge) {
  return {
    badgeId: String(badge.badgeId || ''),
    type: String(badge.type || ''),
    publicTitleEn: String(badge.publicTitleEn || BADGE_TITLES[badge.type]?.en || ''),
    publicTitleAr: String(badge.publicTitleAr || BADGE_TITLES[badge.type]?.ar || ''),
    status: String(badge.status || 'PENDING'),
    issuingAuthorityOrInstitution: String(badge.issuingAuthorityOrInstitution || ''),
    verifiedSpecialty: badge.verifiedSpecialty || null,
    faculty: badge.faculty || null,
    department: badge.department || null,
    academicPosition: badge.academicPosition || null,
    criteria: badge.criteria || null,
    decisionRationale: badge.decisionRationale || null,
    issuedAtMillis: Number(badge.issuedAtMillis || 0),
    expiresAtMillis: badge.expiresAtMillis != null ? Number(badge.expiresAtMillis) : null,
    lastReverifiedAtMillis: badge.lastReverifiedAtMillis != null ? Number(badge.lastReverifiedAtMillis) : null,
    nextReverificationAtMillis: badge.nextReverificationAtMillis != null ? Number(badge.nextReverificationAtMillis) : null,
    reviewerUid: String(badge.reviewerUid || ''),
    auditHistoryCount: Number(badge.auditHistoryCount || 0)
  };
}

export function filterPublicBadges(badges = [], nowMillis = Date.now()) {
  if (!Array.isArray(badges)) return [];
  return badges
    .filter((b) => isPublicBadgeActive(b, nowMillis))
    .map(buildPublicBadgeProjection);
}

export function deriveVerifiedSpecialties(badges = [], nowMillis = Date.now()) {
  const specs = new Set();
  for (const badge of filterPublicBadges(badges, nowMillis)) {
    if (badge.type === 'VERIFIED_SPECIALIST' && badge.verifiedSpecialty) {
      const clean = String(badge.verifiedSpecialty).trim();
      if (clean) specs.add(clean);
    }
  }
  return Array.from(specs);
}

export function buildPublicBadgeProfile({
  uid,
  userData = {},
  badges = [],
  nowMillis = Date.now()
}) {
  const activeBadges = filterPublicBadges(badges, nowMillis);
  return {
    uid: String(uid || ''),
    name: String(userData.name || ''),
    title: String(userData.title || ''),
    specialty: String(userData.specialty || ''),
    avatarUrl: userData.avatarUrl || null,
    verificationStatus: String(userData.verificationStatus || 'UNVERIFIED'),
    badges: activeBadges,
    verifiedSpecialties: deriveVerifiedSpecialties(activeBadges, nowMillis),
    updatedAtMillis: nowMillis
  };
}

export function containsForbiddenPublicKeys(payload) {
  if (!payload || typeof payload !== 'object') return false;
  if (Array.isArray(payload)) {
    return payload.some((item) => containsForbiddenPublicKeys(item));
  }
  for (const [key, value] of Object.entries(payload)) {
    if (FORBIDDEN_PUBLIC_KEYS.includes(key)) return true;
    if (value && typeof value === 'object' && containsForbiddenPublicKeys(value)) {
      return true;
    }
  }
  return false;
}

export function buildBadgeAuditRecord({
  id,
  badgeId = null,
  applicationId = '',
  targetUid = '',
  badgeType = 'VERIFIED_VETERINARIAN',
  action,
  actorUid,
  actorRoleSummary = '',
  previousStatus = '',
  newStatus = '',
  reason = '',
  overrideSummary = '',
  nowMillis = Date.now()
}) {
  return {
    id,
    badgeId: badgeId || null,
    applicationId: String(applicationId || ''),
    targetUid: String(targetUid || ''),
    badgeType: String(badgeType || ''),
    action: String(action || ''),
    actorUid: String(actorUid || ''),
    actorRoleSummary: String(actorRoleSummary || ''),
    previousStatus: String(previousStatus || ''),
    newStatus: String(newStatus || ''),
    reason: String(reason || ''),
    overrideSummary: String(overrideSummary || ''),
    timestampMillis: nowMillis
  };
}
