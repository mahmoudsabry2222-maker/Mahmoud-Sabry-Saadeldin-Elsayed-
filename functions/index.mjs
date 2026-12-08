import { createHash } from 'node:crypto';
import { getApps, initializeApp } from 'firebase-admin/app';
import { getFirestore, FieldValue } from 'firebase-admin/firestore';
import { getAuth } from 'firebase-admin/auth';
import { onCall, HttpsError } from 'firebase-functions/v2/https';
import { FIRESTORE_DATABASE_ID } from './firestore-config.mjs';
import {
  BadgeGovernanceError,
  buildBadgeAuditRecord,
  buildPublicBadgeProjection,
  buildPublicBadgeProfile,
  describeActorGovernanceRole,
  deriveVerifiedSpecialties,
  hasSeparatedBadgeAuthority,
  isOwnerClaim as isBadgeOwnerClaim,
  isSelfBadgeInvolvement,
  validateBadgeLifecycleTransition,
  validateBadgeSubmission
} from './badge-governance.mjs';

export { FIRESTORE_DATABASE_ID };

// Initialize admin app if not already initialized
const adminApp = getApps().length ? getApps()[0] : initializeApp();

export const db = getFirestore(adminApp, FIRESTORE_DATABASE_ID);
const auth = getAuth(adminApp);

// Explicit production region for all callable endpoints.
// App Check enforcement (`enforceAppCheck: true`) remains disabled until signed Release builds
// verify Play Integrity token attestation in Firebase Console monitoring mode.
export const CALLABLE_OPTIONS = {
  region: 'us-central1'
  // enforceAppCheck: true
};

export { HttpsError };

function isOwnerClaim(token = {}) {
  return token.owner === true || token.role === 'OWNER';
}

function isAdminClaim(token = {}) {
  return isOwnerClaim(token) || token.admin === true || token.role === 'ADMIN';
}

function isModeratorClaim(token = {}) {
  return isAdminClaim(token) || token.moderator === true || token.role === 'MODERATOR';
}

async function getSafeAuthUser(uid) {
  try {
    return await auth.getUser(uid);
  } catch (err) {
    if (err?.code === 'auth/user-not-found') {
      return null;
    }
    // In local Firestore-only emulator tests Auth emulator may not be running; fall back gracefully
    return null;
  }
}

async function setSafeCustomClaims(uid, claims) {
  try {
    await auth.setCustomUserClaims(uid, claims);
  } catch (err) {
    if (err?.code === 'auth/user-not-found' || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
      // Allow Firestore-only test suites without Auth Emulator running
      if (process.env.NODE_ENV === 'production' && err?.code !== 'auth/user-not-found') {
        throw err;
      }
    }
  }
}

async function setSafeAuthDisabled(uid, disabled) {
  try {
    await auth.updateUser(uid, { disabled });
  } catch (err) {
    if (err?.code === 'auth/user-not-found' || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
      if (process.env.NODE_ENV === 'production' && err?.code !== 'auth/user-not-found') {
        throw err;
      }
    }
  }
}

async function isCallerSuspended(uid) {
  const userSnap = await db.collection('users').doc(uid).get();
  return userSnap.exists && userSnap.data()?.accountStatus === 'SUSPENDED';
}

async function assertCallerNotSuspended(uid, token = {}) {
  if (token.suspended === true || await isCallerSuspended(uid)) {
    throw new HttpsError('permission-denied', 'Suspended accounts cannot perform operations');
  }
}

function buildAuthoritativeAuditRecord({
  id,
  eventType,
  actorUid,
  targetUid = null,
  action,
  previousRole = '',
  newRole = '',
  result = 'SUCCESS',
  contextId = null,
  metadata = {}
}) {
  return {
    id,
    eventType,
    actorId: actorUid,
    actorUid,
    targetEntityId: targetUid || actorUid,
    targetUid: targetUid || actorUid,
    action,
    previousRole: String(previousRole || ''),
    newRole: String(newRole || ''),
    result,
    ...(contextId ? { contextId } : {}),
    timestamp: FieldValue.serverTimestamp(),
    metadata: {
      ...metadata,
      source: 'backend_cloud_function'
    }
  };
}

function mapAppRoleToUserType(appRole) {
  switch (appRole) {
    case 'VETERINARY_STUDENT':
      return 'STUDENT';
    case 'CLINIC_OWNER':
      return 'CLINIC_OWNER';
    case 'TRAINING_PROVIDER':
      return 'TRAINER';
    default:
      return 'VETERINARIAN';
  }
}

function buildAuthoritativeNotificationRecord({
  id,
  userId,
  type = 'SYSTEM',
  title,
  message,
  relatedEntityId = null,
  timestamp = 'Just now',
  createdAtMillis = Date.now()
}) {
  return {
    id,
    userId,
    type,
    title,
    message,
    relatedEntityId: relatedEntityId || null,
    timestamp,
    isRead: false,
    createdAtMillis,
    createdAtEpochMs: createdAtMillis
  };
}

/**
 * Core business logic: enrollInTrainingHandler
 */
export async function enrollInTrainingHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated to enroll in training');
  }

  const studentUid = authContext.uid;
  await assertCallerNotSuspended(studentUid, authContext.token || {});

  const trainingId = data?.trainingId;
  if (!trainingId || typeof trainingId !== 'string') {
    throw new HttpsError('invalid-argument', 'Valid trainingId must be provided');
  }

  const trainingRef = db.collection('trainings').doc(trainingId);
  const enrollmentRef = trainingRef.collection('enrollments').doc(studentUid);

  return await db.runTransaction(async (tx) => {
    const trainingDoc = await tx.get(trainingRef);
    if (!trainingDoc.exists) {
      throw new HttpsError('not-found', `Training with ID '${trainingId}' does not exist`);
    }

    const trainingData = trainingDoc.data();
    if (trainingData.approvalStatus !== 'APPROVED') {
      throw new HttpsError(
        'failed-precondition',
        `Training '${trainingId}' is not approved for public enrollment (current status: ${trainingData.approvalStatus || 'PENDING_REVIEW'})`
      );
    }

    const existingEnrollmentDoc = await tx.get(enrollmentRef);
    if (existingEnrollmentDoc.exists && existingEnrollmentDoc.data().status === 'CONFIRMED') {
      return {
        success: true,
        alreadyEnrolled: true,
        trainingId,
        userId: studentUid,
        status: 'CONFIRMED',
        message: 'Student is already enrolled in this training session'
      };
    }

    const currentEnrolled = typeof trainingData.enrolledCount === 'number' ? trainingData.enrolledCount : 0;
    const maxSeats = typeof trainingData.maxSeats === 'number' ? trainingData.maxSeats : 20;

    if (currentEnrolled >= maxSeats) {
      throw new HttpsError(
        'resource-exhausted',
        `Training session '${trainingData.title || trainingId}' is fully booked (${currentEnrolled}/${maxSeats} seats)`
      );
    }

    const newEnrolledCount = currentEnrolled + 1;
    tx.update(trainingRef, { enrolledCount: newEnrolledCount });

    tx.set(enrollmentRef, {
      userId: studentUid,
      userName: data.userName || 'Enrolled Student',
      userEmail: authContext.token?.email || '',
      status: 'CONFIRMED',
      enrolledAt: FieldValue.serverTimestamp()
    });

    const auditId = `audit_enroll_${Date.now()}_${studentUid.slice(0, 8)}`;
    const auditRef = db.collection('auditLogs').doc(auditId);
    tx.set(auditRef, {
      id: auditId,
      eventType: 'TRAINING_ENROLLED',
      actorId: studentUid,
      targetEntityId: trainingId,
      timestamp: FieldValue.serverTimestamp(),
      metadata: {
        trainingTitle: trainingData.title || '',
        enrolledCountAfter: String(newEnrolledCount),
        source: 'backend_cloud_function'
      }
    });

    return {
      success: true,
      alreadyEnrolled: false,
      trainingId,
      userId: studentUid,
      enrolledCount: newEnrolledCount,
      status: 'CONFIRMED'
    };
  });
}

/**
 * Core business logic: setReviewerRoleHandler
 */
export async function setReviewerRoleHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated');
  }

  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(authContext.uid, callerClaims);

  if (!isAdminClaim(callerClaims)) {
    throw new HttpsError('permission-denied', 'Only administrators can manage privileged reviewer roles');
  }

  const targetUid = data?.targetUid;
  const targetRole = data?.role;

  if (!targetUid || typeof targetUid !== 'string') {
    throw new HttpsError('invalid-argument', 'Valid targetUid must be provided');
  }

  if (targetUid === authContext.uid) {
    throw new HttpsError('failed-precondition', 'Administrators cannot alter their own roles via this endpoint');
  }

  const targetUserRef = db.collection('users').doc(targetUid);
  const targetUserDoc = await targetUserRef.get();
  const targetUserData = targetUserDoc.data() || {};
  const targetAuthUser = await getSafeAuthUser(targetUid);
  const targetExistingClaims = targetAuthUser?.customClaims || {};
  const targetIsOwner = isOwnerClaim(targetExistingClaims) ||
    targetUserData.appRole === 'OWNER' ||
    targetUserData.role === 'OWNER';

  if (targetIsOwner) {
    throw new HttpsError('permission-denied', 'Owner account privileges cannot be modified remotely');
  }

  const allowedRoles = ['SPECIALIST', 'TRAINER', 'ADMIN', 'MODERATOR'];
  if (!allowedRoles.includes(targetRole)) {
    throw new HttpsError('invalid-argument', `Invalid role. Allowed roles are: ${allowedRoles.join(', ')}`);
  }

  const targetIsCurrentlyStaff = targetExistingClaims.admin === true ||
    targetExistingClaims.moderator === true ||
    ['ADMIN', 'MODERATOR'].includes(targetExistingClaims.role) ||
    ['ADMIN', 'MODERATOR'].includes(targetUserData.appRole) ||
    ['ADMIN', 'MODERATOR'].includes(targetUserData.role);

  if ((targetRole === 'ADMIN' || targetRole === 'MODERATOR' || targetIsCurrentlyStaff) && !isOwnerClaim(callerClaims)) {
    throw new HttpsError('permission-denied', 'Only the Owner account can grant or alter ADMIN or MODERATOR roles');
  }

  const previousRole = String(targetUserData.appRole || targetExistingClaims.role || targetUserData.role || 'VETERINARIAN');
  const now = Date.now();

  await setSafeCustomClaims(targetUid, {
    ...targetExistingClaims,
    role: targetRole,
    owner: false,
    admin: targetRole === 'ADMIN',
    moderator: targetRole === 'MODERATOR',
    trainingReviewer: targetRole === 'SPECIALIST' || targetRole === 'TRAINER',
    verified: true
  });

  if (targetRole === 'ADMIN' || targetRole === 'MODERATOR') {
    await targetUserRef.set({
      id: targetUid,
      appRole: targetRole,
      role: targetRole,
      appointedByUid: authContext.uid,
      appointedByEmail: callerClaims.email || '',
      appointedAtMillis: now,
      staffStatus: 'ACTIVE',
      revokedByUid: null,
      revokedAtMillis: null
    }, { merge: true });
  }

  const auditId = `audit_role_${now}_${targetUid.slice(0, 8)}`;
  await db.collection('auditLogs').doc(auditId).set(
    buildAuthoritativeAuditRecord({
      id: auditId,
      eventType: targetRole === 'ADMIN'
        ? 'ADMIN_ROLE_UPDATED'
        : (targetRole === 'MODERATOR' ? 'MODERATOR_ROLE_UPDATED' : 'REVIEWER_ROLE_ASSIGNED'),
      actorUid: authContext.uid,
      targetUid,
      action: 'SET_REVIEWER_ROLE',
      previousRole,
      newRole: targetRole,
      result: 'SUCCESS',
      metadata: {
        assignedRole: targetRole,
        assignedBy: authContext.uid
      }
    })
  );

  return {
    success: true,
    targetUid,
    role: targetRole,
    verified: true
  };
}

/**
 * Core business logic: revokeReviewerRoleHandler
 */
export async function revokeReviewerRoleHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated');
  }

  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(authContext.uid, callerClaims);

  if (!isAdminClaim(callerClaims)) {
    throw new HttpsError('permission-denied', 'Only administrators can revoke reviewer roles');
  }

  const targetUid = data?.targetUid;
  if (!targetUid || typeof targetUid !== 'string') {
    throw new HttpsError('invalid-argument', 'Valid targetUid must be provided');
  }

  if (targetUid === authContext.uid) {
    throw new HttpsError('failed-precondition', 'Administrators cannot revoke their own admin claim');
  }

  const targetUserRef = db.collection('users').doc(targetUid);
  const targetUserDoc = await targetUserRef.get();
  const targetUserData = targetUserDoc.data() || {};
  const targetAuthUser = await getSafeAuthUser(targetUid);
  const targetExistingClaims = targetAuthUser?.customClaims || {};
  const targetIsOwner = isOwnerClaim(targetExistingClaims) ||
    targetUserData.appRole === 'OWNER' ||
    targetUserData.role === 'OWNER';

  if (targetIsOwner) {
    throw new HttpsError('permission-denied', 'Owner account privileges cannot be revoked');
  }

  const targetIsStaff = targetExistingClaims.admin === true ||
    targetExistingClaims.moderator === true ||
    ['ADMIN', 'MODERATOR'].includes(targetExistingClaims.role) ||
    ['ADMIN', 'MODERATOR'].includes(targetUserData.appRole) ||
    ['ADMIN', 'MODERATOR'].includes(targetUserData.role);

  if (targetIsStaff && !isOwnerClaim(callerClaims)) {
    throw new HttpsError('permission-denied', 'Only the Owner account can revoke ADMIN or MODERATOR permissions');
  }

  const previousRole = String(targetUserData.appRole || targetExistingClaims.role || targetUserData.role || 'NONE');
  const now = Date.now();
  const restoredRole = targetUserData.userType === 'STUDENT' ? 'VETERINARY_STUDENT' : 'VETERINARIAN';

  await setSafeCustomClaims(targetUid, {
    ...targetExistingClaims,
    role: null,
    owner: false,
    admin: false,
    moderator: false,
    trainingReviewer: false,
    verified: false
  });

  if (targetIsStaff || targetUserDoc.exists) {
    await targetUserRef.set({
      id: targetUid,
      appRole: targetIsStaff ? restoredRole : (targetUserData.appRole || restoredRole),
      role: targetIsStaff ? restoredRole : (targetUserData.role || restoredRole),
      staffStatus: 'REVOKED',
      revokedByUid: authContext.uid,
      revokedAtMillis: now
    }, { merge: true });
  }

  const auditId = `audit_revoke_${now}_${targetUid.slice(0, 8)}`;
  await db.collection('auditLogs').doc(auditId).set(
    buildAuthoritativeAuditRecord({
      id: auditId,
      eventType: targetIsStaff ? 'STAFF_PERMISSIONS_REVOKED' : 'REVIEWER_ROLE_REVOKED',
      actorUid: authContext.uid,
      targetUid,
      action: 'REVOKE_STAFF_OR_REVIEWER_ROLE',
      previousRole,
      newRole: targetIsStaff ? restoredRole : 'NONE',
      result: 'SUCCESS',
      metadata: {
        revokedBy: authContext.uid
      }
    })
  );

  return {
    success: true,
    targetUid,
    role: null,
    verified: false
  };
}

/**
 * AI-assisted Professional Identity Verification Submission.
 * Never permits AI or clients to write APPROVED / VERIFIED — strictly stores PENDING for Admin/Owner review.
 */
export async function submitVerificationRequestHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'Authentication is required to submit verification documents');
  }

  const uid = authContext.uid;
  if (await isCallerSuspended(uid)) {
    throw new HttpsError('permission-denied', 'Suspended accounts cannot submit verification requests');
  }

  const documentType = data?.documentType || 'UNKNOWN';
  const supportedDocTypes = ['VETERINARY_SYNDICATE_CARD', 'VETERINARY_STUDENT_ID'];
  if (!supportedDocTypes.includes(documentType)) {
    throw new HttpsError('invalid-argument', 'Unsupported or unrecognized document type cannot be submitted');
  }

  const requestId = (typeof data?.id === 'string' && data.id.trim().length > 0)
    ? data.id.trim()
    : `verif_${Date.now()}_${uid.slice(0, 6)}`;

  const storagePath = typeof data?.storagePath === 'string' ? data.storagePath.trim() : '';
  if (storagePath && !storagePath.startsWith(`verificationDocuments/${uid}/`)) {
    throw new HttpsError('permission-denied', 'Verification document path must belong to the authenticated user');
  }

  const imageSha256 = typeof data?.imageSha256 === 'string' ? data.imageSha256.trim() : '';

  const existingSnap = await db.collection('verificationRequests')
    .where('userId', '==', uid)
    .get();

  for (const docSnap of existingSnap.docs) {
    const existing = docSnap.data();
    const existingDocStatus = existing.documentVerificationStatus || existing.status;
    if (existingDocStatus === 'PENDING') {
      throw new HttpsError('failed-precondition', 'You already have an active verification request pending review');
    }
    if (imageSha256 &&
      (existingDocStatus === 'REJECTED' || existingDocStatus === 'NEEDS_RESUBMISSION') &&
      existing.imageSha256 === imageSha256
    ) {
      throw new HttpsError('failed-precondition', 'Rejected document image cannot be resubmitted; please capture a clearer new photo');
    }
  }

  const submittedAtMillis = Date.now();
  const registrationCategory = documentType === 'VETERINARY_STUDENT_ID'
    ? 'STUDENT_REGISTRATION'
    : 'SYNDICATE_LICENSE';

  const payload = {
    id: requestId,
    userId: uid,
    type: data?.type || 'VETERINARIAN',
    fullNameOrEntity: String(data?.fullNameOrEntity || '').trim(),
    licenseOrRegistrationNumber: String(data?.licenseOrRegistrationNumber || '').trim(),
    registrationCategory,
    issuingAuthorityOrCountry: String(data?.issuingAuthorityOrCountry || '').trim(),
    graduationOrEstablishmentYear: String(data?.graduationOrEstablishmentYear || '').trim(),
    notes: String(data?.notes || '').trim(),
    status: 'PENDING',
    documentVerificationStatus: 'PENDING',
    documentType,
    suggestedRole: documentType === 'VETERINARY_STUDENT_ID' ? 'VETERINARY_STUDENT' : 'VETERINARIAN',
    confidenceScore: typeof data?.confidenceScore === 'number' ? data.confidenceScore : 0.0,
    imageQuality: String(data?.imageQuality || 'ACCEPTABLE'),
    detectedIssues: Array.isArray(data?.detectedIssues) ? data.detectedIssues : [],
    storagePath,
    imageSha256,
    rejectionReason: null,
    reviewedByUid: null,
    reviewedAtMillis: null,
    submittedTimestamp: data?.submittedTimestamp || 'Just now',
    submittedAtMillis,
    applicantEmail: authContext.token?.email || String(data?.applicantEmail || '')
  };

  await db.collection('verificationRequests').doc(requestId).set(payload);

  // Reflect pending state on user profile without modifying appRole
  await db.collection('users').doc(uid).set({
    id: uid,
    verificationStatus: 'PENDING',
    documentVerificationStatus: 'PENDING',
    verified: false,
    isVerified: false
  }, { merge: true });

  // Notify Owner/Admins
  const staffSnap = await db.collection('users')
    .where('appRole', 'in', ['OWNER', 'ADMIN'])
    .get();
  const batch = db.batch();
  staffSnap.docs.forEach((staffDoc) => {
    const staffUid = staffDoc.id;
    const notifId = `notif_verif_${requestId}_${staffUid.slice(0, 6)}`;
    batch.set(
      db.collection('notifications').doc(notifId),
      buildAuthoritativeNotificationRecord({
        id: notifId,
        userId: staffUid,
        type: 'SYSTEM',
        title: 'New Verification Request',
        message: `${payload.fullNameOrEntity || 'A VETO member'} submitted a ${documentType === 'VETERINARY_STUDENT_ID' ? 'Student ID' : 'Syndicate Card'} for review.`,
        relatedEntityId: requestId,
        timestamp: 'Just now',
        createdAtMillis: submittedAtMillis
      })
    );
  });

  const auditId = `audit_verif_sub_${submittedAtMillis}_${uid.slice(0, 6)}`;
  batch.set(
    db.collection('auditLogs').doc(auditId),
    buildAuthoritativeAuditRecord({
      id: auditId,
      eventType: 'VERIFICATION_SUBMITTED',
      actorUid: uid,
      targetUid: uid,
      action: 'SUBMIT_VERIFICATION_REQUEST',
      previousRole: '',
      newRole: payload.suggestedRole,
      result: 'PENDING',
      contextId: requestId,
      metadata: {
        documentType,
        registrationCategory,
        requestId
      }
    })
  );
  await batch.commit();

  return { success: true, requestId, documentVerificationStatus: 'PENDING', registrationCategory };
}

/**
 * Authoritative Owner/Admin review for verification requests.
 */
export async function reviewVerificationRequestHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated');
  }

  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(authContext.uid, callerClaims);

  if (!isAdminClaim(callerClaims)) {
    throw new HttpsError('permission-denied', 'Only Owner or Admin accounts can review verification submissions');
  }

  const requestId = data?.requestId;
  const decision = data?.decision;
  const rejectionReason = typeof data?.rejectionReason === 'string' ? data.rejectionReason.trim() : '';

  if (!requestId || typeof requestId !== 'string') {
    throw new HttpsError('invalid-argument', 'Valid requestId is required');
  }

  const allowedDecisions = ['APPROVED', 'REJECTED', 'NEEDS_RESUBMISSION'];
  if (!allowedDecisions.includes(decision)) {
    throw new HttpsError('invalid-argument', `Decision must be one of: ${allowedDecisions.join(', ')}`);
  }

  if ((decision === 'REJECTED' || decision === 'NEEDS_RESUBMISSION') && rejectionReason.length === 0) {
    throw new HttpsError('invalid-argument', 'A clear rejection or resubmission reason is mandatory');
  }

  const reqRef = db.collection('verificationRequests').doc(requestId);
  const reqSnap = await reqRef.get();
  if (!reqSnap.exists) {
    throw new HttpsError('not-found', `Verification request '${requestId}' was not found`);
  }

  const reqData = reqSnap.data();
  const targetUid = reqData.userId;

  if (targetUid === authContext.uid) {
    throw new HttpsError('failed-precondition', 'Reviewers cannot approve or reject their own verification submission');
  }

  const userRef = db.collection('users').doc(targetUid);
  const userSnap = await userRef.get();
  const userData = userSnap.data() || {};
  const existingRole = userData.appRole || userData.role || 'VETERINARIAN';

  const resolvedVerifiedRole = (() => {
    if (['OWNER', 'ADMIN', 'MODERATOR', 'CLINIC_OWNER', 'TRAINING_PROVIDER'].includes(existingRole)) {
      return existingRole;
    }
    if (reqData.documentType === 'VETERINARY_STUDENT_ID' || reqData.suggestedRole === 'VETERINARY_STUDENT') {
      return 'VETERINARY_STUDENT';
    }
    return 'VETERINARIAN';
  })();

  const reviewedAtMillis = Date.now();
  const legacyStatus = decision === 'APPROVED' ? 'VERIFIED' : 'REJECTED';

  await reqRef.update({
    status: legacyStatus,
    documentVerificationStatus: decision,
    rejectionReason: decision === 'APPROVED' ? null : rejectionReason,
    reviewedByUid: authContext.uid,
    reviewedAtMillis
  });

  if (decision === 'APPROVED') {
    const existingBadges = Array.isArray(userData.badges) ? userData.badges : [];
    const isVeterinarianLicense = reqData.documentType === 'VETERINARY_SYNDICATE_CARD' &&
      resolvedVerifiedRole !== 'VETERINARY_STUDENT';
    const updatedBadges = isVeterinarianLicense && !existingBadges.includes('VERIFIED_VET')
      ? [...existingBadges, 'VERIFIED_VET']
      : existingBadges;

    const existingProfessionalBadges = Array.isArray(userData.professionalBadges)
      ? userData.professionalBadges
      : [];
    let updatedProfessionalBadges = existingProfessionalBadges;
    if (isVeterinarianLicense) {
      const filtered = existingProfessionalBadges.filter((b) => b?.type !== 'VERIFIED_VETERINARIAN');
      const vetBadge = buildPublicBadgeProjection({
        badgeId: `badge_verified_veterinarian_${targetUid.slice(0, 8)}_${reviewedAtMillis}`,
        type: 'VERIFIED_VETERINARIAN',
        publicTitleEn: 'Verified Veterinarian',
        publicTitleAr: 'طبيب بيطري موثق',
        status: 'ACTIVE',
        issuingAuthorityOrInstitution: String(reqData.issuingAuthorityOrCountry || 'Veterinary Syndicate').trim(),
        issuedAtMillis: reviewedAtMillis,
        expiresAtMillis: null,
        lastReverifiedAtMillis: reviewedAtMillis,
        nextReverificationAtMillis: reviewedAtMillis + (730 * 24 * 60 * 60 * 1000),
        reviewerUid: authContext.uid,
        auditHistoryCount: 1
      });
      updatedProfessionalBadges = [...filtered, vetBadge];
    }

    await userRef.set({
      id: targetUid,
      verificationStatus: 'VERIFIED',
      documentVerificationStatus: 'APPROVED',
      verified: true,
      isVerified: true,
      appRole: resolvedVerifiedRole,
      role: resolvedVerifiedRole,
      userType: mapAppRoleToUserType(resolvedVerifiedRole),
      badges: updatedBadges,
      professionalBadges: updatedProfessionalBadges,
      verifiedSpecialties: deriveVerifiedSpecialties(updatedProfessionalBadges, reviewedAtMillis)
    }, { merge: true });

    await db.collection('publicBadgeProfiles').doc(targetUid).set(
      buildPublicBadgeProfile({
        uid: targetUid,
        userData: {
          ...userData,
          verificationStatus: 'VERIFIED'
        },
        badges: updatedProfessionalBadges,
        nowMillis: reviewedAtMillis
      }),
      { merge: true }
    );

    const targetAuthUser = await getSafeAuthUser(targetUid);
    const currentClaims = targetAuthUser?.customClaims || {};
    await setSafeCustomClaims(targetUid, {
      ...currentClaims,
      role: currentClaims.owner ? 'OWNER' : (currentClaims.admin ? 'ADMIN' : (currentClaims.moderator ? 'MODERATOR' : resolvedVerifiedRole)),
      verified: true
    });
  } else {
    await userRef.set({
      id: targetUid,
      verificationStatus: 'REJECTED',
      documentVerificationStatus: decision,
      verified: false,
      isVerified: false
    }, { merge: true });

    const targetAuthUser = await getSafeAuthUser(targetUid);
    const currentClaims = targetAuthUser?.customClaims || {};
    await setSafeCustomClaims(targetUid, {
      ...currentClaims,
      verified: false
    });
  }

  const notifId = `notif_review_${reviewedAtMillis}_${targetUid.slice(0, 6)}`;
  const auditEventType = decision === 'APPROVED'
    ? 'VERIFICATION_APPROVED'
    : (decision === 'NEEDS_RESUBMISSION' ? 'VERIFICATION_RESUBMISSION_REQUESTED' : 'VERIFICATION_REJECTED');

  await db.collection('notifications').doc(notifId).set(
    buildAuthoritativeNotificationRecord({
      id: notifId,
      userId: targetUid,
      type: 'SYSTEM',
      title: decision === 'APPROVED' ? 'Credential Approved' : 'Verification Update Required',
      message: decision === 'APPROVED'
        ? `Your veterinary verification has been approved (${resolvedVerifiedRole}).`
        : `Your verification status is ${decision}: ${rejectionReason}`,
      relatedEntityId: requestId,
      timestamp: 'Just now',
      createdAtMillis: reviewedAtMillis
    })
  );

  const assignedRoleAfter = decision === 'APPROVED' ? resolvedVerifiedRole : existingRole;
  const auditId = `audit_verif_${reviewedAtMillis}_${targetUid.slice(0, 6)}`;
  await db.collection('auditLogs').doc(auditId).set(
    buildAuthoritativeAuditRecord({
      id: auditId,
      eventType: auditEventType,
      actorUid: authContext.uid,
      targetUid,
      action: `REVIEW_VERIFICATION_${decision}`,
      previousRole: existingRole,
      newRole: assignedRoleAfter,
      result: decision,
      contextId: requestId,
      metadata: {
        decision,
        requestId,
        targetUserId: targetUid,
        rejectionReason: decision === 'APPROVED' ? '' : rejectionReason,
        assignedRole: assignedRoleAfter
      }
    })
  );

  return {
    success: true,
    requestId,
    targetUid,
    decision,
    assignedRole: assignedRoleAfter
  };
}

/**
 * User Account & Role Governance (SUSPEND, REACTIVATE, ASSIGN_ROLE, REVOKE_STAFF).
 * Strictly enforces OWNER immutability and restricts ADMIN/MODERATOR delegation & revocation to OWNER only.
 */
export async function manageUserAccountHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated');
  }

  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(authContext.uid, callerClaims);

  if (!isAdminClaim(callerClaims)) {
    throw new HttpsError('permission-denied', 'Only Owner or Admin accounts can manage user accounts');
  }

  const targetUid = data?.targetUid;
  const action = data?.action;
  const reason = typeof data?.reason === 'string' ? data.reason.trim() : '';
  const newRole = data?.newRole;

  if (!targetUid || typeof targetUid !== 'string') {
    throw new HttpsError('invalid-argument', 'Valid targetUid is required');
  }

  if (targetUid === authContext.uid) {
    throw new HttpsError('failed-precondition', 'Administrators cannot suspend or modify their own account via dashboard');
  }

  const allowedActions = ['SUSPEND', 'REACTIVATE', 'ASSIGN_ROLE', 'REVOKE_STAFF'];
  if (!allowedActions.includes(action)) {
    throw new HttpsError('invalid-argument', `Invalid action. Allowed actions: ${allowedActions.join(', ')}`);
  }

  const userRef = db.collection('users').doc(targetUid);
  const userSnap = await userRef.get();
  const userData = userSnap.data() || {};
  const targetAuthUser = await getSafeAuthUser(targetUid);
  const targetClaims = targetAuthUser?.customClaims || {};

  const targetIsOwner = isOwnerClaim(targetClaims) ||
    userData.appRole === 'OWNER' ||
    userData.role === 'OWNER';

  if (targetIsOwner) {
    throw new HttpsError('permission-denied', 'The Owner account is protected and cannot be suspended, deleted, or demoted');
  }

  const previousRole = String(userData.appRole || targetClaims.role || userData.role || 'VETERINARIAN');
  const targetIsPrivilegedStaff = targetClaims.admin === true ||
    targetClaims.moderator === true ||
    ['ADMIN', 'MODERATOR'].includes(targetClaims.role) ||
    ['ADMIN', 'MODERATOR'].includes(userData.appRole) ||
    ['ADMIN', 'MODERATOR'].includes(userData.role);

  if (targetIsPrivilegedStaff && !isOwnerClaim(callerClaims)) {
    throw new HttpsError('permission-denied', 'Only the Owner can modify, suspend, or revoke an Administrator or Moderator account');
  }

  const now = Date.now();

  if (action === 'REVOKE_STAFF') {
    if (!isOwnerClaim(callerClaims)) {
      throw new HttpsError('permission-denied', 'Only the Owner can revoke Administrator or Moderator permissions');
    }

    const restoredRole = userData.userType === 'STUDENT' ? 'VETERINARY_STUDENT' : 'VETERINARIAN';
    await setSafeCustomClaims(targetUid, {
      ...targetClaims,
      role: restoredRole,
      owner: false,
      admin: false,
      moderator: false
    });

    await userRef.set({
      id: targetUid,
      appRole: restoredRole,
      role: restoredRole,
      userType: mapAppRoleToUserType(restoredRole),
      staffStatus: 'REVOKED',
      revokedByUid: authContext.uid,
      revokedAtMillis: now
    }, { merge: true });

    const auditId = `audit_revoke_staff_${now}_${targetUid.slice(0, 6)}`;
    await db.collection('auditLogs').doc(auditId).set(
      buildAuthoritativeAuditRecord({
        id: auditId,
        eventType: 'STAFF_PERMISSIONS_REVOKED',
        actorUid: authContext.uid,
        targetUid,
        action: 'REVOKE_STAFF',
        previousRole,
        newRole: restoredRole,
        result: 'SUCCESS',
        metadata: {
          previousRole,
          newRole: restoredRole,
          revokedBy: authContext.uid
        }
      })
    );

    return { success: true, targetUid, action, newRole: restoredRole, staffStatus: 'REVOKED' };
  }

  if (action === 'ASSIGN_ROLE') {
    const assignableRoles = [
      'ADMIN', 'MODERATOR', 'VETERINARIAN', 'VETERINARY_STUDENT', 'CLINIC_OWNER', 'TRAINING_PROVIDER'
    ];
    if (!assignableRoles.includes(newRole)) {
      throw new HttpsError('invalid-argument', `Invalid role '${newRole}'. OWNER cannot be assigned through client tools.`);
    }

    const touchesPrivilegedStaff = ['ADMIN', 'MODERATOR'].includes(newRole) || targetIsPrivilegedStaff;
    if (touchesPrivilegedStaff && !isOwnerClaim(callerClaims)) {
      throw new HttpsError('permission-denied', 'Only the Owner can assign or revoke ADMIN or MODERATOR roles');
    }

    const isAppointingStaff = newRole === 'ADMIN' || newRole === 'MODERATOR';
    const isRevokingStaff = !isAppointingStaff && targetIsPrivilegedStaff;

    await setSafeCustomClaims(targetUid, {
      ...targetClaims,
      role: newRole,
      admin: newRole === 'ADMIN',
      moderator: newRole === 'MODERATOR',
      owner: false
    });

    const userUpdate = {
      id: targetUid,
      appRole: newRole,
      role: newRole,
      userType: mapAppRoleToUserType(newRole)
    };
    if (isAppointingStaff) {
      userUpdate.appointedByUid = authContext.uid;
      userUpdate.appointedByEmail = callerClaims.email || '';
      userUpdate.appointedAtMillis = now;
      userUpdate.staffStatus = 'ACTIVE';
      userUpdate.revokedByUid = null;
      userUpdate.revokedAtMillis = null;
    } else if (isRevokingStaff) {
      userUpdate.staffStatus = 'REVOKED';
      userUpdate.revokedByUid = authContext.uid;
      userUpdate.revokedAtMillis = now;
    }

    await userRef.set(userUpdate, { merge: true });

    const eventType = isRevokingStaff
      ? 'STAFF_PERMISSIONS_REVOKED'
      : (newRole === 'ADMIN'
        ? 'ADMIN_ROLE_UPDATED'
        : (newRole === 'MODERATOR' ? 'MODERATOR_ROLE_UPDATED' : 'ADMIN_USER_ROLE_CHANGED'));

    const auditId = `audit_assign_${now}_${targetUid.slice(0, 6)}`;
    await db.collection('auditLogs').doc(auditId).set(
      buildAuthoritativeAuditRecord({
        id: auditId,
        eventType,
        actorUid: authContext.uid,
        targetUid,
        action: isRevokingStaff ? 'REVOKE_STAFF' : 'ASSIGN_ROLE',
        previousRole,
        newRole,
        result: 'SUCCESS',
        metadata: {
          newRole,
          previousRole
        }
      })
    );

    return { success: true, targetUid, action, newRole };
  }

  if (action === 'SUSPEND') {
    if (!reason) {
      throw new HttpsError('invalid-argument', 'A suspension reason is required');
    }
    await setSafeAuthDisabled(targetUid, true);
    await setSafeCustomClaims(targetUid, { ...targetClaims, suspended: true });
    await userRef.set({
      id: targetUid,
      accountStatus: 'SUSPENDED',
      suspensionReason: reason,
      ...(targetIsPrivilegedStaff ? { staffStatus: 'SUSPENDED' } : {})
    }, { merge: true });

    const auditId = `audit_suspend_${now}_${targetUid.slice(0, 6)}`;
    await db.collection('auditLogs').doc(auditId).set(
      buildAuthoritativeAuditRecord({
        id: auditId,
        eventType: 'USER_SUSPENDED',
        actorUid: authContext.uid,
        targetUid,
        action: 'SUSPEND_USER',
        previousRole,
        newRole: previousRole,
        result: 'SUSPENDED',
        metadata: { reason }
      })
    );

    return { success: true, targetUid, action, accountStatus: 'SUSPENDED' };
  }

  // REACTIVATE
  await setSafeAuthDisabled(targetUid, false);
  await setSafeCustomClaims(targetUid, { ...targetClaims, suspended: false });
  await userRef.set({
    id: targetUid,
    accountStatus: 'ACTIVE',
    suspensionReason: null,
    ...(targetIsPrivilegedStaff ? { staffStatus: 'ACTIVE' } : {})
  }, { merge: true });

  const auditId = `audit_reactivate_${now}_${targetUid.slice(0, 6)}`;
  await db.collection('auditLogs').doc(auditId).set(
    buildAuthoritativeAuditRecord({
      id: auditId,
      eventType: 'USER_REACTIVATED',
      actorUid: authContext.uid,
      targetUid,
      action: 'REACTIVATE_USER',
      previousRole,
      newRole: previousRole,
      result: 'ACTIVE'
    })
  );

  return { success: true, targetUid, action, accountStatus: 'ACTIVE' };
}

/**
 * Community Moderation handler for MODERATOR / ADMIN / OWNER.
 */
export async function moderateCommunityContentHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated');
  }

  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(authContext.uid, callerClaims);

  if (!isModeratorClaim(callerClaims)) {
    throw new HttpsError('permission-denied', 'Moderator, Admin, or Owner privileges required for content moderation');
  }

  const action = data?.action;
  const targetCollection = data?.targetCollection;
  const targetId = data?.targetId;
  const reportId = data?.reportId;
  const note = typeof data?.note === 'string' ? data.note.trim() : '';

  const allowedCollections = ['posts', 'marketplaceListings', 'emergencyCases', 'conversations', 'comments'];
  if (!allowedCollections.includes(targetCollection) || !targetId) {
    throw new HttpsError('invalid-argument', 'Valid moderated targetCollection and targetId are required');
  }

  if (!['REMOVE_CONTENT', 'DISMISS_REPORT'].includes(action)) {
    throw new HttpsError('invalid-argument', 'Moderation action must be REMOVE_CONTENT or DISMISS_REPORT');
  }

  const now = Date.now();
  if (action === 'REMOVE_CONTENT') {
    await db.collection(targetCollection).doc(targetId).delete();
  }

  if (reportId && typeof reportId === 'string') {
    const reportRef = db.collection(targetCollection).doc(targetId).collection('reports').doc(reportId);
    const reportSnap = await reportRef.get();
    if (reportSnap.exists) {
      await reportRef.update({
        status: action === 'REMOVE_CONTENT' ? 'REMOVED' : 'DISMISSED',
        resolvedByUid: authContext.uid,
        resolvedAtMillis: now,
        resolutionNote: note
      });
    }
  }

  const callerRole = String(callerClaims.role || (isOwnerClaim(callerClaims) ? 'OWNER' : (callerClaims.admin ? 'ADMIN' : 'MODERATOR')));
  const eventType = action === 'REMOVE_CONTENT' ? 'CONTENT_REMOVED_MODERATION' : 'REPORT_RESOLVED';
  const auditId = `audit_mod_${now}_${targetId.slice(0, 6)}`;
  await db.collection('auditLogs').doc(auditId).set(
    buildAuthoritativeAuditRecord({
      id: auditId,
      eventType,
      actorUid: authContext.uid,
      targetUid: targetId,
      action,
      previousRole: callerRole,
      newRole: callerRole,
      result: action === 'REMOVE_CONTENT' ? 'REMOVED' : 'DISMISSED',
      contextId: reportId || targetCollection,
      metadata: {
        targetCollection,
        action,
        note
      }
    })
  );

  return { success: true, action, targetCollection, targetId };
}

/**
 * Owner-only App Settings update handler.
 */
export async function updateAdminSettingsHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated');
  }

  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(authContext.uid, callerClaims);

  if (!isOwnerClaim(callerClaims)) {
    throw new HttpsError('permission-denied', 'Only the Owner account can modify application governance settings');
  }

  const now = Date.now();
  const maxSizeMb = Math.max(1, Math.min(16, Number(data?.maxVerificationUploadSizeMb ?? 8)));
  const minConfidence = Math.max(0.1, Math.min(0.99, Number(data?.minimumAiConfidenceThreshold ?? 0.55)));

  const settingsPayload = {
    verificationRequiredForPublishing: Boolean(data?.verificationRequiredForPublishing),
    aiVerificationPreCheckEnabled: data?.aiVerificationPreCheckEnabled !== false,
    maxVerificationUploadSizeMb: maxSizeMb,
    minimumAiConfidenceThreshold: minConfidence,
    maintenanceBannerMessage: String(data?.maintenanceBannerMessage || '').trim(),
    updatedByUid: authContext.uid,
    updatedAtMillis: now
  };

  await db.collection('adminSettings').doc('global').set(settingsPayload, { merge: true });

  const auditId = `audit_settings_${now}`;
  await db.collection('auditLogs').doc(auditId).set(
    buildAuthoritativeAuditRecord({
      id: auditId,
      eventType: 'ADMIN_SETTINGS_UPDATED',
      actorUid: authContext.uid,
      targetUid: 'global',
      action: 'UPDATE_APP_SETTINGS',
      previousRole: 'OWNER',
      newRole: 'OWNER',
      result: 'SUCCESS',
      metadata: {
        verificationRequiredForPublishing: String(settingsPayload.verificationRequiredForPublishing),
        aiVerificationPreCheckEnabled: String(settingsPayload.aiVerificationPreCheckEnabled)
      }
    })
  );

  return { success: true, settings: settingsPayload };
}

function buildDeterministicVerificationCode(seed) {
  const digest = createHash('sha256').update(String(seed)).digest('hex').slice(0, 8).toUpperCase();
  return `VETO-CPD-${digest}`;
}

function assertSelfOnlyCmePayload(data, callerUid) {
  const suppliedUid = data?.userId ?? data?.uid;
  if (suppliedUid !== undefined && suppliedUid !== null && String(suppliedUid).trim() !== '' && String(suppliedUid).trim() !== callerUid) {
    throw new HttpsError('permission-denied', 'Cannot perform CME operations on behalf of another user');
  }
}

/**
 * Core business logic: completeTrainingCourseHandler
 * Authoritatively verifies course approval, confirmed enrollment, completion criteria,
 * prevents duplicate submissions, updates cmeProgress/{uid}, and issues cmeCertificates/{certId}.
 */
export async function completeTrainingCourseHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated to complete a training course');
  }

  const callerUid = authContext.uid;
  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(callerUid, callerClaims);
  assertSelfOnlyCmePayload(data, callerUid);

  if (data?.cpdPoints !== undefined || data?.certificateId !== undefined || data?.verificationCode !== undefined) {
    throw new HttpsError('permission-denied', 'Clients cannot specify CPD points or certificate identifiers');
  }

  const trainingId = typeof data?.trainingId === 'string' ? data.trainingId.trim() : '';
  if (!trainingId) {
    throw new HttpsError('invalid-argument', 'Valid trainingId must be provided');
  }

  if (data?.completionConfirmed === false) {
    throw new HttpsError('failed-precondition', 'Training completion criteria have not been satisfied');
  }

  if (data?.completedPercentage !== undefined) {
    const pct = Number(data.completedPercentage);
    if (!Number.isFinite(pct) || pct < 100) {
      throw new HttpsError('failed-precondition', 'Course must be 100% completed before claiming a CME certificate');
    }
  }

  if (data?.assessmentPassed === false) {
    throw new HttpsError('failed-precondition', 'Course assessment must be passed before issuing a CME certificate');
  }

  const trainingRef = db.collection('trainings').doc(trainingId);
  const enrollmentRef = trainingRef.collection('enrollments').doc(callerUid);
  const completionRef = trainingRef.collection('completions').doc(callerUid);
  const certId = `cert_${trainingId}_${callerUid}`;
  const certRef = db.collection('cmeCertificates').doc(certId);
  const cmeProgressRef = db.collection('cmeProgress').doc(callerUid);
  const userRef = db.collection('users').doc(callerUid);

  return await db.runTransaction(async (tx) => {
    const [trainingSnap, enrollmentSnap, completionSnap, certSnap, cmeSnap, userSnap] = await Promise.all([
      tx.get(trainingRef),
      tx.get(enrollmentRef),
      tx.get(completionRef),
      tx.get(certRef),
      tx.get(cmeProgressRef),
      tx.get(userRef)
    ]);

    if (!trainingSnap.exists) {
      throw new HttpsError('not-found', `Training with ID '${trainingId}' does not exist`);
    }

    const trainingData = trainingSnap.data() || {};
    if (trainingData.approvalStatus !== 'APPROVED') {
      throw new HttpsError('failed-precondition', `Training '${trainingId}' is not approved for CME certification`);
    }
    if (trainingData.status === 'CANCELLED') {
      throw new HttpsError('failed-precondition', `Cancelled training '${trainingId}' cannot award CME credit`);
    }

    if (!enrollmentSnap.exists || enrollmentSnap.data()?.status !== 'CONFIRMED') {
      throw new HttpsError('failed-precondition', 'Confirmed enrollment is required before completing this training course');
    }

    if (completionSnap.exists || certSnap.exists) {
      throw new HttpsError('already-exists', `Training '${trainingId}' has already been completed by this user`);
    }

    const now = Date.now();
    const cpdPoints = Math.max(0, Math.min(100, Number(trainingData.cpdPoints ?? 0) || 0));
    const durationMinutes = Math.max(15, Math.min(1440, Number(trainingData.durationMinutes ?? 90) || 90));
    const userData = userSnap.data() || {};
    const recipientName = String(userData.name || callerClaims.name || 'Verified Veterinarian');
    const accreditationBody = String(
      trainingData.accreditationBody ||
      trainingData.organization ||
      'VETO Veterinary Continuing Education Board'
    );
    const specialty = String(trainingData.specialty || 'Veterinary Continuing Professional Development');
    const issueDate = new Date(now).toISOString().slice(0, 10);
    const verificationCode = buildDeterministicVerificationCode(`${certId}:${trainingId}:${callerUid}`);

    const certificateRecord = {
      certificateId: certId,
      trainingId,
      caseId: null,
      userId: callerUid,
      certificateTitle: String(trainingData.title || 'Veterinary Continuing Education Course'),
      recipientName,
      cpdPoints,
      accreditationBody,
      issueDate,
      verificationCode,
      specialty,
      instructorOrDeanSignature: String(trainingData.instructorName || 'VETO Continuing Education Board'),
      issuedBy: 'backend_cloud_function',
      issuedAtMillis: now
    };

    const prevCme = cmeSnap.exists ? (cmeSnap.data() || {}) : {};
    const prevCerts = Array.isArray(prevCme.certificates) ? prevCme.certificates : [];
    const prevStreak = Math.max(1, Number(prevCme.currentStreakDays ?? 1) || 1);
    const prevLongest = Math.max(prevStreak, Number(prevCme.longestStreakDays ?? 1) || 1);
    const targetAnnualPoints = Math.max(5, Number(prevCme.targetAnnualPoints ?? 30) || 30);

    const updatedCmeProgress = {
      userId: callerUid,
      totalCpdPoints: (Number(prevCme.totalCpdPoints) || 0) + cpdPoints,
      completedTrainingsCount: (Number(prevCme.completedTrainingsCount) || 0) + 1,
      completedClinicalCasesCount: Number(prevCme.completedClinicalCasesCount) || 0,
      certificates: [certificateRecord, ...prevCerts.filter((c) => c?.certificateId !== certId)],
      learningMinutes: (Number(prevCme.learningMinutes) || 0) + durationMinutes,
      currentStreakDays: prevStreak,
      longestStreakDays: prevLongest,
      targetAnnualPoints,
      updatedAtMillis: now
    };

    tx.set(completionRef, {
      trainingId,
      userId: callerUid,
      certificateId: certId,
      cpdPoints,
      learningMinutes: durationMinutes,
      completedAtMillis: now,
      completedAt: FieldValue.serverTimestamp()
    });

    tx.set(certRef, {
      ...certificateRecord,
      createdAt: FieldValue.serverTimestamp()
    });

    tx.set(cmeProgressRef, {
      ...updatedCmeProgress,
      updatedAt: FieldValue.serverTimestamp()
    }, { merge: true });

    const auditId = `audit_cme_complete_${now}_${callerUid.slice(0, 8)}`;
    tx.set(
      db.collection('auditLogs').doc(auditId),
      buildAuthoritativeAuditRecord({
        id: auditId,
        eventType: 'CME_TRAINING_COMPLETED',
        actorUid: callerUid,
        targetUid: callerUid,
        action: 'COMPLETE_TRAINING_COURSE',
        result: 'SUCCESS',
        contextId: trainingId,
        metadata: {
          trainingId,
          certificateId: certId,
          cpdPoints: String(cpdPoints),
          verificationCode
        }
      })
    );

    const notifId = `notif_cme_${now}_${callerUid.slice(0, 8)}`;
    tx.set(
      db.collection('notifications').doc(notifId),
      buildAuthoritativeNotificationRecord({
        id: notifId,
        userId: callerUid,
        type: 'CME_CERTIFICATE',
        title: 'CME Certificate Issued',
        message: `Earned +${cpdPoints} CPD credits for ${certificateRecord.certificateTitle}.`,
        relatedEntityId: certId,
        timestamp: 'Just now',
        createdAtMillis: now
      })
    );

    return {
      success: true,
      certificate: certificateRecord,
      cmeProgress: updatedCmeProgress
    };
  });
}

/**
 * Core business logic: updateCmeProgressHandler
 * Authoritatively manages bounded CME progress updates and interactive clinical case completion.
 * Prevents clients from directly setting arbitrary CPD totals or minting certificates.
 */
export async function updateCmeProgressHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated to update CME progress');
  }

  const callerUid = authContext.uid;
  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(callerUid, callerClaims);
  assertSelfOnlyCmePayload(data, callerUid);

  if (
    data?.totalCpdPoints !== undefined ||
    data?.completedTrainingsCount !== undefined ||
    data?.certificates !== undefined ||
    data?.certificateId !== undefined ||
    data?.cpdPoints !== undefined
  ) {
    throw new HttpsError('permission-denied', 'Clients cannot directly assign CPD totals or certificates');
  }

  const action = typeof data?.action === 'string' ? data.action.trim() : '';
  const allowedActions = ['UPDATE_ANNUAL_GOAL', 'RECORD_STUDY_MINUTES', 'COMPLETE_CLINICAL_CASE'];
  if (!allowedActions.includes(action)) {
    throw new HttpsError('invalid-argument', `action must be one of: ${allowedActions.join(', ')}`);
  }

  const cmeProgressRef = db.collection('cmeProgress').doc(callerUid);
  const userRef = db.collection('users').doc(callerUid);

  return await db.runTransaction(async (tx) => {
    const now = Date.now();
    const [cmeSnap, userSnap] = await Promise.all([
      tx.get(cmeProgressRef),
      tx.get(userRef)
    ]);

    const prevCme = cmeSnap.exists ? (cmeSnap.data() || {}) : {};
    const prevCerts = Array.isArray(prevCme.certificates) ? prevCme.certificates : [];
    const baseState = {
      userId: callerUid,
      totalCpdPoints: Number(prevCme.totalCpdPoints) || 0,
      completedTrainingsCount: Number(prevCme.completedTrainingsCount) || 0,
      completedClinicalCasesCount: Number(prevCme.completedClinicalCasesCount) || 0,
      certificates: prevCerts,
      learningMinutes: Number(prevCme.learningMinutes) || 0,
      currentStreakDays: Math.max(1, Number(prevCme.currentStreakDays ?? 1) || 1),
      longestStreakDays: Math.max(1, Number(prevCme.longestStreakDays ?? 1) || 1),
      targetAnnualPoints: Math.max(5, Number(prevCme.targetAnnualPoints ?? 30) || 30),
      updatedAtMillis: now
    };

    let issuedCertificate = null;
    let auditEventType = 'CME_PROGRESS_UPDATED';
    let auditContextId = callerUid;
    const auditMeta = { action };

    if (action === 'UPDATE_ANNUAL_GOAL') {
      const targetAnnualPoints = Number(data?.targetAnnualPoints);
      if (!Number.isInteger(targetAnnualPoints) || targetAnnualPoints < 5 || targetAnnualPoints > 200) {
        throw new HttpsError('invalid-argument', 'targetAnnualPoints must be an integer between 5 and 200');
      }
      baseState.targetAnnualPoints = targetAnnualPoints;
      auditMeta.targetAnnualPoints = String(targetAnnualPoints);
    } else if (action === 'RECORD_STUDY_MINUTES') {
      const minutes = Number(data?.minutes);
      if (!Number.isInteger(minutes) || minutes < 1 || minutes > 180) {
        throw new HttpsError('invalid-argument', 'minutes must be an integer between 1 and 180');
      }
      baseState.learningMinutes += minutes;
      auditMeta.minutesAdded = String(minutes);
    } else if (action === 'COMPLETE_CLINICAL_CASE') {
      const caseId = typeof data?.caseId === 'string' ? data.caseId.trim() : '';
      if (!caseId) {
        throw new HttpsError('invalid-argument', 'Valid caseId must be provided');
      }
      const caseRef = db.collection('clinicalLearningCases').doc(caseId);
      const caseProgressRef = caseRef.collection('progress').doc(callerUid);
      const caseCompletionRef = caseRef.collection('completions').doc(callerUid);
      const caseCertId = `cert_case_${caseId}_${callerUid}`;
      const caseCertRef = db.collection('cmeCertificates').doc(caseCertId);

      const [caseSnap, caseProgressSnap, caseCompletionSnap, caseCertSnap] = await Promise.all([
        tx.get(caseRef),
        tx.get(caseProgressRef),
        tx.get(caseCompletionRef),
        tx.get(caseCertRef)
      ]);

      if (!caseSnap.exists) {
        throw new HttpsError('not-found', `Clinical learning case '${caseId}' does not exist`);
      }
      if (!caseProgressSnap.exists) {
        throw new HttpsError('failed-precondition', 'Interactive case progress must be recorded before completion');
      }
      if (caseCompletionSnap.exists || caseCertSnap.exists) {
        throw new HttpsError('already-exists', `Clinical learning case '${caseId}' has already been completed`);
      }

      const caseData = caseSnap.data() || {};
      const progressData = caseProgressSnap.data() || {};
      const stepResults = progressData.stepResults && typeof progressData.stepResults === 'object'
        ? Object.values(progressData.stepResults)
        : [];
      const derivedScore = stepResults.length > 0
        ? Math.round((stepResults.filter(Boolean).length * 100) / stepResults.length)
        : Number(progressData.score ?? 0);

      if (!Number.isFinite(derivedScore) || derivedScore < 70) {
        throw new HttpsError('failed-precondition', 'A minimum score of 70% is required to earn CME credit for this clinical case');
      }

      const caseCpdPoints = Math.max(0, Math.min(50, Number(caseData.cpdPoints ?? 0) || 0));
      const estimatedMinutes = Math.max(10, Math.min(240, Number(caseData.estimatedMinutes ?? 20) || 20));
      const userData = userSnap.data() || {};
      const recipientName = String(userData.name || callerClaims.name || 'Verified Veterinarian');
      const issueDate = new Date(now).toISOString().slice(0, 10);
      const verificationCode = buildDeterministicVerificationCode(`${caseCertId}:${caseId}:${callerUid}`);

      issuedCertificate = {
        certificateId: caseCertId,
        trainingId: null,
        caseId,
        userId: callerUid,
        certificateTitle: `Interactive Clinical Simulation: ${String(caseData.title || caseId)}`,
        recipientName,
        cpdPoints: caseCpdPoints,
        accreditationBody: 'VETO Interactive Clinical Board',
        issueDate,
        verificationCode,
        specialty: String(caseData.specialty || 'Clinical Case Simulation'),
        instructorOrDeanSignature: String(caseData.authorName || 'VETO Interactive Clinical Board'),
        issuedBy: 'backend_cloud_function',
        issuedAtMillis: now
      };

      baseState.totalCpdPoints += caseCpdPoints;
      baseState.completedClinicalCasesCount += 1;
      baseState.learningMinutes += estimatedMinutes;
      baseState.certificates = [issuedCertificate, ...prevCerts.filter((c) => c?.certificateId !== caseCertId)];

      tx.set(caseCompletionRef, {
        caseId,
        userId: callerUid,
        score: derivedScore,
        cpdPoints: caseCpdPoints,
        certificateId: caseCertId,
        completedAtMillis: now,
        completedAt: FieldValue.serverTimestamp()
      });

      tx.set(caseCertRef, {
        ...issuedCertificate,
        createdAt: FieldValue.serverTimestamp()
      });

      auditEventType = 'CME_CASE_COMPLETED';
      auditContextId = caseId;
      auditMeta.caseId = caseId;
      auditMeta.score = String(derivedScore);
      auditMeta.certificateId = caseCertId;
      auditMeta.cpdPoints = String(caseCpdPoints);
    }

    tx.set(cmeProgressRef, {
      ...baseState,
      updatedAt: FieldValue.serverTimestamp()
    }, { merge: true });

    const auditId = `audit_cme_prog_${now}_${callerUid.slice(0, 8)}`;
    tx.set(
      db.collection('auditLogs').doc(auditId),
      buildAuthoritativeAuditRecord({
        id: auditId,
        eventType: auditEventType,
        actorUid: callerUid,
        targetUid: callerUid,
        action,
        result: 'SUCCESS',
        contextId: auditContextId,
        metadata: auditMeta
      })
    );

    return {
      success: true,
      certificate: issuedCertificate,
      cmeProgress: baseState
    };
  });
}

function canAccessCaseDiscussion(caseData = {}, uid) {
  if (!uid) return false;
  if (caseData.authorId === uid) return true;
  const mode = String(caseData.discussionAccessMode || 'OPEN').trim().toUpperCase();
  if (mode !== 'RESTRICTED') return true;
  const allowed = Array.isArray(caseData.discussionAllowedUserIds) ? caseData.discussionAllowedUserIds : [];
  return allowed.includes(uid);
}

/**
 * Authoritative clinical case discussion notification dispatcher.
 * Derives caller UID from Firebase Auth context, verifies chat & case relationship,
 * enforces conversation participant + restricted case access privacy, and prevents
 * arbitrary notification injection by ordinary clients.
 */
export async function notifyCaseDiscussionMessageHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated to dispatch case discussion notifications');
  }

  const callerUid = authContext.uid;
  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(callerUid, callerClaims);

  const spoofedActor = data?.actorId ?? data?.senderId ?? data?.userId;
  if (spoofedActor !== undefined && spoofedActor !== null && String(spoofedActor).trim() !== '' && String(spoofedActor).trim() !== callerUid) {
    throw new HttpsError('permission-denied', 'Cannot spoof notification sender identity');
  }

  const caseId = typeof data?.caseId === 'string' ? data.caseId.trim() : '';
  const chatId = typeof data?.chatId === 'string' ? data.chatId.trim() : '';
  const messageId = typeof data?.messageId === 'string' ? data.messageId.trim() : '';
  const rawPreview = typeof data?.messagePreview === 'string' ? data.messagePreview.trim() : '';
  const requestedRecipient = typeof data?.targetUserId === 'string'
    ? data.targetUserId.trim()
    : (typeof data?.recipientUserId === 'string' ? data.recipientUserId.trim() : '');

  if (!caseId || !chatId) {
    throw new HttpsError('invalid-argument', 'Valid caseId and chatId are required');
  }

  const caseRef = db.collection('clinicalCases').doc(caseId);
  const convRef = db.collection('conversations').doc(chatId);
  const callerUserRef = db.collection('users').doc(callerUid);

  const [caseSnap, convSnap, callerUserSnap] = await Promise.all([
    caseRef.get(),
    convRef.get(),
    callerUserRef.get()
  ]);

  if (!caseSnap.exists) {
    throw new HttpsError('not-found', `Clinical case '${caseId}' was not found`);
  }
  if (!convSnap.exists) {
    throw new HttpsError('not-found', `Case discussion conversation '${chatId}' was not found`);
  }

  const caseData = caseSnap.data() || {};
  const convData = convSnap.data() || {};
  const caseAuthorId = typeof caseData.authorId === 'string' ? caseData.authorId.trim() : '';

  const isLinkedConversation =
    String(convData.type || '').toUpperCase() === 'CLINICAL_CASE' &&
    (convData.contextId === caseId || caseData.dedicatedChatId === chatId);
  if (!isLinkedConversation) {
    throw new HttpsError('failed-precondition', 'Conversation is not linked to the specified clinical case');
  }

  const participants = Array.isArray(convData.participantIds) ? convData.participantIds : [];
  if (!participants.includes(callerUid)) {
    throw new HttpsError('permission-denied', 'Caller is not a participant in this case discussion');
  }

  if (!canAccessCaseDiscussion(caseData, callerUid)) {
    throw new HttpsError('permission-denied', 'Discussion access for this clinical case is restricted');
  }

  if (messageId) {
    const msgSnap = await convRef.collection('messages').doc(messageId).get();
    if (msgSnap.exists && msgSnap.data()?.senderId !== callerUid) {
      throw new HttpsError('permission-denied', 'Cannot notify for a message authored by another user');
    }
  }

  let recipientIds = [];
  if (callerUid !== caseAuthorId) {
    if (!caseAuthorId) {
      throw new HttpsError('failed-precondition', 'Clinical case has no valid author to notify');
    }
    if (requestedRecipient && requestedRecipient !== caseAuthorId) {
      throw new HttpsError('permission-denied', 'Arbitrary notification recipient injection is forbidden');
    }
    recipientIds = [caseAuthorId];
  } else if (requestedRecipient) {
    if (
      requestedRecipient === callerUid ||
      !participants.includes(requestedRecipient) ||
      !canAccessCaseDiscussion(caseData, requestedRecipient)
    ) {
      throw new HttpsError('permission-denied', 'Requested recipient is not an authorized participant of this case discussion');
    }
    recipientIds = [requestedRecipient];
  } else {
    recipientIds = participants
      .filter((pid) => typeof pid === 'string' && pid && pid !== callerUid && canAccessCaseDiscussion(caseData, pid))
      .slice(0, 25);
  }

  if (recipientIds.length === 0) {
    return {
      success: true,
      deliveredCount: 0,
      recipientIds: [],
      skippedReason: 'NO_PEER_RECIPIENTS'
    };
  }

  const callerUserData = callerUserSnap.data() || {};
  const senderName = String(callerUserData.name || callerClaims.name || 'VETO Veterinarian').trim();
  const caseTitle = String(caseData.title || caseId).slice(0, 32);
  const sanitizedPreview = (rawPreview || 'New message in clinical case discussion').slice(0, 80);
  const now = Date.now();

  const batch = db.batch();
  recipientIds.forEach((recipientUid, idx) => {
    const notifId = `notif_case_${now}_${idx}_${recipientUid.slice(0, 6)}`;
    batch.set(
      db.collection('notifications').doc(notifId),
      buildAuthoritativeNotificationRecord({
        id: notifId,
        userId: recipientUid,
        type: 'CASE_UPDATE',
        title: `Case Discussion • ${caseTitle}`,
        message: `${senderName}: ${sanitizedPreview}`,
        relatedEntityId: caseId,
        timestamp: 'Just now',
        createdAtMillis: now
      })
    );
  });
  await batch.commit();

  return {
    success: true,
    deliveredCount: recipientIds.length,
    recipientIds,
    caseId,
    chatId
  };
}

/**
 * Submits a professional badge application (VERIFIED_VETERINARIAN, UNIVERSITY_FACULTY,
 * VERIFIED_SPECIALIST, DISTINGUISHED_PROFESSIONAL) or peer nomination.
 *
 * Security invariants:
 * - Client or AI can NEVER mint ACTIVE/APPROVED status; forced to PENDING.
 * - Rejects suspected fabricated evidence and duplicate SHA-256 evidence hashes.
 * - Stores sensitive evidence strictly in `privateBadgeEvidence` & `badgeApplications`.
 */
export async function submitBadgeApplicationHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'Authentication is required to submit a badge application');
  }

  const callerUid = authContext.uid;
  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(callerUid, callerClaims);

  let validated;
  try {
    validated = validateBadgeSubmission(data || {}, callerUid);
  } catch (err) {
    if (err instanceof BadgeGovernanceError) {
      throw new HttpsError(err.code, err.message);
    }
    throw err;
  }

  const now = Date.now();
  const evidenceSha256 = String(data?.evidenceSha256 || '').trim().toLowerCase();
  if (evidenceSha256) {
    const dupApps = await db.collection('badgeApplications')
      .where('evidenceSha256', '==', evidenceSha256)
      .limit(3)
      .get();
    for (const snap of dupApps.docs) {
      const existing = snap.data();
      if (existing.targetUid !== validated.targetUid ||
        ['PENDING', 'REJECTED', 'REVOKED', 'ACTIVE'].includes(existing.status)
      ) {
        throw new HttpsError(
          'failed-precondition',
          'Duplicate evidence document detected; please upload an original, non-reused credential'
        );
      }
    }
  }

  // Prevent duplicate concurrent pending requests for the same target/type/specialty
  const pendingSnap = await db.collection('badgeApplications')
    .where('targetUid', '==', validated.targetUid)
    .where('badgeType', '==', validated.badgeType)
    .where('status', '==', 'PENDING')
    .get();
  for (const snap of pendingSnap.docs) {
    const existing = snap.data();
    const existingSpec = String(existing.declaredSpecialty || existing.aiExtractedSpecialty || '').trim().toLowerCase();
    if (validated.badgeType !== 'VERIFIED_SPECIALIST' || existingSpec === validated.specialty.toLowerCase()) {
      throw new HttpsError(
        'failed-precondition',
        `A pending ${validated.badgeType} request is already awaiting human review`
      );
    }
  }

  const targetSnap = await db.collection('users').doc(validated.targetUid).get();
  if (!targetSnap.exists && validated.applicationKind === 'NOMINATION') {
    throw new HttpsError('not-found', `Nominated user '${validated.targetUid}' was not found`);
  }
  const targetData = targetSnap.data() || {};
  const targetName = String(data?.targetName || targetData.name || 'Veterinary Colleague').trim();
  const callerUserSnap = validated.targetUid === callerUid
    ? targetSnap
    : await db.collection('users').doc(callerUid).get();
  const nominatorName = validated.applicationKind === 'NOMINATION'
    ? String(data?.nominatorName || callerUserSnap.data()?.name || 'VETO Colleague').trim()
    : null;

  const appId = (typeof data?.id === 'string' && data.id.trim())
    ? data.id.trim()
    : `badgeapp_${now}_${validated.targetUid.slice(0, 6)}`;
  const evidenceRefId = (typeof data?.evidenceRefId === 'string' && data.evidenceRefId.trim())
    ? data.evidenceRefId.trim()
    : `evid_${now}_${appId.slice(-8)}`;

  const redactedPreview = String(data?.submittedDocumentNumberOrCardCode || '').trim()
    ? `***${String(data.submittedDocumentNumberOrCardCode).trim().slice(-4)}`
    : '';

  const applicationRecord = {
    id: appId,
    targetUid: validated.targetUid,
    targetName,
    applicantUid: callerUid,
    nominatorUid: validated.nominatorUid,
    nominatorName,
    applicationKind: validated.applicationKind,
    badgeType: validated.badgeType,
    status: 'PENDING',
    submittedDocumentType: String(data?.submittedDocumentType || '').trim(),
    declaredInstitution: String(data?.declaredInstitution || '').trim(),
    declaredFaculty: String(data?.declaredFaculty || '').trim(),
    declaredDepartment: String(data?.declaredDepartment || '').trim(),
    declaredAcademicPosition: String(data?.declaredAcademicPosition || '').trim(),
    declaredSpecialty: String(data?.declaredSpecialty || '').trim(),
    achievementSummary: String(data?.achievementSummary || '').trim(),
    nominationRationale: String(data?.nominationRationale || '').trim(),
    aiExtractedName: String(data?.aiExtractedName || '').trim(),
    aiExtractedInstitution: String(data?.aiExtractedInstitution || '').trim(),
    aiExtractedFaculty: String(data?.aiExtractedFaculty || '').trim(),
    aiExtractedDepartment: String(data?.aiExtractedDepartment || '').trim(),
    aiExtractedAcademicPosition: String(data?.aiExtractedAcademicPosition || '').trim(),
    aiExtractedSpecialty: String(data?.aiExtractedSpecialty || '').trim(),
    aiConfidenceScore: typeof data?.aiConfidenceScore === 'number' ? data.aiConfidenceScore : 0.0,
    aiPreCheckStatus: validated.aiPreCheckStatus,
    aiDetectedIssues: Array.isArray(data?.aiDetectedIssues) ? data.aiDetectedIssues : [],
    isSuspectedFabricated: false,
    reviewerCorrectedInstitution: null,
    reviewerCorrectedFaculty: null,
    reviewerCorrectedDepartment: null,
    reviewerCorrectedAcademicPosition: null,
    reviewerCorrectedSpecialty: null,
    evidenceRefId,
    privateStoragePath: validated.privateStoragePath,
    evidenceSha256,
    decisionReason: null,
    decisionRationale: null,
    reviewerUid: null,
    reviewedAtMillis: null,
    reviewVersion: 1,
    submittedAtMillis: now,
    updatedAtMillis: now,
    linkedBadgeId: null
  };

  const privateEvidenceRecord = {
    evidenceRefId,
    applicationId: appId,
    badgeId: null,
    ownerUid: callerUid,
    targetUid: validated.targetUid,
    badgeType: validated.badgeType,
    storagePath: validated.privateStoragePath,
    evidenceSha256,
    submittedDocumentType: applicationRecord.submittedDocumentType,
    redactedCredentialPreview: redactedPreview,
    aiExtractedRawSummary: String(data?.aiExtractedRawSummary || '').trim(),
    tamperFlags: Array.isArray(data?.tamperFlags) ? data.tamperFlags : [],
    internalReviewerNotes: '',
    createdAtMillis: now
  };

  const auditId = `badge_audit_sub_${now}_${appId.slice(-8)}`;
  const auditAction = validated.applicationKind === 'NOMINATION' ? 'NOMINATED' : 'SUBMITTED';

  const batch = db.batch();
  batch.set(db.collection('badgeApplications').doc(appId), applicationRecord);
  batch.set(db.collection('privateBadgeEvidence').doc(evidenceRefId), privateEvidenceRecord);
  batch.set(
    db.collection('badgeAuditLogs').doc(auditId),
    buildBadgeAuditRecord({
      id: auditId,
      applicationId: appId,
      targetUid: validated.targetUid,
      badgeType: validated.badgeType,
      action: auditAction,
      actorUid: callerUid,
      actorRoleSummary: describeActorGovernanceRole(callerClaims),
      previousStatus: 'NONE',
      newStatus: 'PENDING',
      reason: validated.applicationKind === 'NOMINATION' ? 'Peer nomination submitted' : 'Applicant submitted evidence',
      nowMillis: now
    })
  );
  batch.set(
    db.collection('auditLogs').doc(auditId),
    buildAuthoritativeAuditRecord({
      id: auditId,
      eventType: validated.applicationKind === 'NOMINATION' ? 'BADGE_NOMINATION_SUBMITTED' : 'BADGE_APPLICATION_SUBMITTED',
      actorUid: callerUid,
      targetUid: validated.targetUid,
      action: auditAction,
      newRole: validated.badgeType,
      result: 'PENDING',
      contextId: appId,
      metadata: {
        badgeType: validated.badgeType,
        applicationKind: validated.applicationKind
      }
    })
  );

  // Notify authorized separated reviewers / committee without leaking private evidence details
  const reviewerQueryField = validated.badgeType === 'DISTINGUISHED_PROFESSIONAL'
    ? 'isDistinguishedCommitteeClaim'
    : 'isBadgeReviewerClaim';
  const reviewerSnap = await db.collection('users')
    .where(reviewerQueryField, '==', true)
    .get();
  const ownerSnap = await db.collection('users')
    .where('appRole', '==', 'OWNER')
    .get();
  const recipientUids = new Set();
  reviewerSnap.docs.forEach((d) => recipientUids.add(d.id));
  ownerSnap.docs.forEach((d) => recipientUids.add(d.id));
  recipientUids.delete(callerUid);
  recipientUids.delete(validated.targetUid);

  recipientUids.forEach((recUid) => {
    const notifId = `notif_badge_sub_${now}_${recUid.slice(0, 6)}`;
    batch.set(
      db.collection('notifications').doc(notifId),
      buildAuthoritativeNotificationRecord({
        id: notifId,
        userId: recUid,
        type: 'SYSTEM',
        title: `Professional Badge Queue • ${validated.badgeType}`,
        message: `${targetName} has a new ${validated.badgeType} submission awaiting authorized review.`,
        relatedEntityId: appId,
        createdAtMillis: now
      })
    );
  });

  await batch.commit();

  return {
    success: true,
    applicationId: appId,
    evidenceRefId,
    badgeType: validated.badgeType,
    status: 'PENDING',
    aiPreCheckStatus: validated.aiPreCheckStatus
  };
}

/**
 * Authoritative transactional review & lifecycle governance for Professional Badges.
 * Enforces separated permissions, anti-self-approval, optimistic concurrency,
 * mandatory rationale/reason checks, public/private projection isolation, and audit logs.
 */
export async function reviewBadgeApplicationHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated');
  }

  const actorUid = authContext.uid;
  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(actorUid, callerClaims);

  const applicationId = typeof data?.applicationId === 'string' ? data.applicationId.trim() : '';
  const operation = String(data?.operation || '').trim().toUpperCase();
  const reason = typeof data?.reason === 'string' ? data.reason.trim() : '';
  const overrides = data?.overrides && typeof data.overrides === 'object' ? data.overrides : {};
  const expiresAtMillis = data?.expiresAtMillis ?? null;
  const expectedReviewVersion = data?.expectedReviewVersion ?? null;
  const now = Date.now();

  if (!applicationId && (!data?.targetUid || !data?.badgeType)) {
    throw new HttpsError('invalid-argument', 'Valid applicationId (or targetUid + badgeType) is required');
  }

  const emitBlockedAudit = async (targetUid, badgeType, errMessage) => {
    const auditId = `badge_audit_blk_${now}_${actorUid.slice(0, 6)}`;
    const record = buildBadgeAuditRecord({
      id: auditId,
      applicationId,
      targetUid: targetUid || actorUid,
      badgeType: badgeType || 'UNKNOWN',
      action: 'UNAUTHORIZED_ATTEMPT_BLOCKED',
      actorUid,
      actorRoleSummary: describeActorGovernanceRole(callerClaims),
      previousStatus: '',
      newStatus: 'BLOCKED',
      reason: errMessage,
      nowMillis: now
    });
    const batch = db.batch();
    batch.set(db.collection('badgeAuditLogs').doc(auditId), record);
    batch.set(
      db.collection('auditLogs').doc(auditId),
      buildAuthoritativeAuditRecord({
        id: auditId,
        eventType: 'BADGE_UNAUTHORIZED_ATTEMPT_BLOCKED',
        actorUid,
        targetUid: targetUid || actorUid,
        action: operation || 'REVIEW_BADGE',
        result: 'BLOCKED',
        contextId: applicationId || null,
        metadata: { reason: errMessage }
      })
    );
    await batch.commit();
  };

  try {
    return await db.runTransaction(async (tx) => {
      const appRef = applicationId ? db.collection('badgeApplications').doc(applicationId) : null;
      const appSnap = appRef ? await tx.get(appRef) : null;
      if (appRef && !appSnap.exists) {
        throw new HttpsError('not-found', `Badge application '${applicationId}' not found`);
      }

      const appData = appSnap ? appSnap.data() : null;
      const resolvedTargetUid = String(data?.targetUid || appData?.targetUid || '').trim();
      const resolvedBadgeType = String(data?.badgeType || appData?.badgeType || '').trim().toUpperCase();

      const userRef = db.collection('users').doc(resolvedTargetUid);
      const userSnap = await tx.get(userRef);
      const userData = userSnap.data() || {};
      const existingBadges = Array.isArray(userData.professionalBadges) ? userData.professionalBadges : [];
      const targetBadgeId = data?.badgeId || appData?.linkedBadgeId;
      const existingBadge = targetBadgeId
        ? existingBadges.find((b) => b?.badgeId === targetBadgeId)
        : existingBadges.find((b) =>
          b?.type === resolvedBadgeType &&
          (resolvedBadgeType !== 'VERIFIED_SPECIALIST' ||
            String(b?.verifiedSpecialty || '').toLowerCase() ===
            String(overrides?.verifiedSpecialty || appData?.declaredSpecialty || '').toLowerCase())
        );

      let transition;
      try {
        transition = validateBadgeLifecycleTransition({
          actorUid,
          actorClaims,
          application: appData,
          existingBadge,
          badgeType: resolvedBadgeType,
          targetUid: resolvedTargetUid,
          operation,
          reason,
          overrides,
          expiresAtMillis,
          expectedReviewVersion,
          nowMillis: now
        });
      } catch (err) {
        if (err instanceof BadgeGovernanceError) {
          throw err;
        }
        throw err;
      }

      const publicBadge = buildPublicBadgeProjection(transition.updatedBadge);

      // Update user's badge list without any private evidence keys
      const retained = existingBadges.filter((b) => b?.badgeId !== publicBadge.badgeId);
      const nextBadges = [...retained, publicBadge];
      const activeSpecialties = deriveVerifiedSpecialties(nextBadges, now);

      tx.set(userRef, {
        id: resolvedTargetUid,
        professionalBadges: nextBadges,
        verifiedSpecialties: activeSpecialties
      }, { merge: true });

      const publicProfileRef = db.collection('publicBadgeProfiles').doc(resolvedTargetUid);
      tx.set(
        publicProfileRef,
        buildPublicBadgeProfile({
          uid: resolvedTargetUid,
          userData,
          badges: nextBadges,
          nowMillis: now
        }),
        { merge: true }
      );

      if (appRef && appData) {
        const nextVersion = Number(appData.reviewVersion || 1) + 1;
        tx.update(appRef, {
          status: transition.nextStatus,
          reviewerUid: actorUid,
          reviewedAtMillis: now,
          updatedAtMillis: now,
          reviewVersion: nextVersion,
          decisionReason: transition.cleanReason || null,
          decisionRationale: publicBadge.decisionRationale || null,
          linkedBadgeId: publicBadge.badgeId,
          reviewerCorrectedInstitution: overrides.institution ?? appData.reviewerCorrectedInstitution ?? null,
          reviewerCorrectedFaculty: overrides.faculty ?? appData.reviewerCorrectedFaculty ?? null,
          reviewerCorrectedDepartment: overrides.department ?? appData.reviewerCorrectedDepartment ?? null,
          reviewerCorrectedAcademicPosition: overrides.academicPosition ?? appData.reviewerCorrectedAcademicPosition ?? null,
          reviewerCorrectedSpecialty: overrides.verifiedSpecialty ?? appData.reviewerCorrectedSpecialty ?? null,
          ...(operation === 'REQUEST_REVERIFICATION' ? { reverificationRequestedAtMillis: now } : {})
        });
      }

      if (appData?.evidenceRefId) {
        const evidRef = db.collection('privateBadgeEvidence').doc(appData.evidenceRefId);
        tx.set(evidRef, {
          badgeId: publicBadge.badgeId,
          ...(typeof data?.internalReviewerNotes === 'string'
            ? { internalReviewerNotes: data.internalReviewerNotes.trim() }
            : {})
        }, { merge: true });
      }

      const overrideKeys = Object.keys(overrides).filter((k) => overrides[k] != null && String(overrides[k]).trim() !== '');
      const overrideSummary = overrideKeys.length > 0 ? `Overrode fields: ${overrideKeys.join(', ')}` : '';

      const auditId = `badge_audit_${transition.auditAction.toLowerCase()}_${now}_${resolvedTargetUid.slice(0, 6)}`;
      tx.set(
        db.collection('badgeAuditLogs').doc(auditId),
        buildBadgeAuditRecord({
          id: auditId,
          badgeId: publicBadge.badgeId,
          applicationId: applicationId || publicBadge.badgeId,
          targetUid: resolvedTargetUid,
          badgeType: resolvedBadgeType,
          action: transition.auditAction,
          actorUid,
          actorRoleSummary: describeActorGovernanceRole(callerClaims),
          previousStatus: transition.previousStatus,
          newStatus: transition.nextStatus,
          reason: transition.cleanReason,
          overrideSummary,
          nowMillis: now
        })
      );

      const globalEventType = (() => {
        switch (operation) {
          case 'APPROVE': return 'BADGE_APPROVED';
          case 'REJECT': return 'BADGE_REJECTED';
          case 'REQUEST_MORE_EVIDENCE': return 'BADGE_MORE_EVIDENCE_REQUESTED';
          case 'SUSPEND': return 'BADGE_SUSPENDED';
          case 'EXPIRE': return 'BADGE_EXPIRED';
          case 'REVOKE': return 'BADGE_REVOKED';
          case 'REQUEST_REVERIFICATION': return 'BADGE_REVERIFICATION_REQUESTED';
          default: return 'BADGE_APPROVED';
        }
      })();

      tx.set(
        db.collection('auditLogs').doc(auditId),
        buildAuthoritativeAuditRecord({
          id: auditId,
          eventType: globalEventType,
          actorUid,
          targetUid: resolvedTargetUid,
          action: operation,
          previousRole: transition.previousStatus,
          newRole: transition.nextStatus,
          result: 'SUCCESS',
          contextId: publicBadge.badgeId,
          metadata: {
            badgeType: resolvedBadgeType,
            reason: transition.cleanReason,
            overrideSummary
          }
        })
      );

      const notifId = `notif_badge_rev_${now}_${resolvedTargetUid.slice(0, 6)}`;
      tx.set(
        db.collection('notifications').doc(notifId),
        buildAuthoritativeNotificationRecord({
          id: notifId,
          userId: resolvedTargetUid,
          type: 'SYSTEM',
          title: `Badge Update • ${publicBadge.publicTitleEn}`,
          message: transition.cleanReason
            ? `Status updated to ${transition.nextStatus}: ${transition.cleanReason}`
            : `Your ${publicBadge.publicTitleEn} badge is now ${transition.nextStatus}.`,
          relatedEntityId: publicBadge.badgeId,
          createdAtMillis: now
        })
      );

      return {
        success: true,
        badgeId: publicBadge.badgeId,
        targetUid: resolvedTargetUid,
        badgeType: resolvedBadgeType,
        status: transition.nextStatus,
        badge: publicBadge
      };
    });
  } catch (err) {
    if (err instanceof BadgeGovernanceError) {
      if (err.auditBlocked) {
        try {
          await emitBlockedAudit(data?.targetUid, data?.badgeType, err.message);
        } catch (_) {
          // Preserve primary security error if blocked audit write fails
        }
      }
      throw new HttpsError(err.code, err.message);
    }
    throw err;
  }
}

/**
 * Owner-only governance delegation for separated Badge Reviewer and Distinguished Committee claims.
 * Intentionally does NOT grant ordinary ADMIN moderation/suspension claims.
 */
export async function manageBadgeGovernanceRoleHandler(data, authContext) {
  if (!authContext || !authContext.uid) {
    throw new HttpsError('unauthenticated', 'User must be authenticated');
  }

  const callerClaims = authContext.token || {};
  await assertCallerNotSuspended(authContext.uid, callerClaims);

  if (!isBadgeOwnerClaim(callerClaims)) {
    throw new HttpsError(
      'permission-denied',
      'Only the Owner can assign or revoke Badge Reviewer and Distinguished Committee permissions'
    );
  }

  const targetUid = typeof data?.targetUid === 'string' ? data.targetUid.trim() : '';
  if (!targetUid) {
    throw new HttpsError('invalid-argument', 'Valid targetUid is required');
  }
  if (targetUid === authContext.uid) {
    throw new HttpsError('failed-precondition', 'Owner governance account already holds full verification claims');
  }

  const badgeReviewer = data?.badgeReviewer;
  const distinguishedCommittee = data?.distinguishedCommittee;
  if (typeof badgeReviewer !== 'boolean' && typeof distinguishedCommittee !== 'boolean') {
    throw new HttpsError(
      'invalid-argument',
      'Specify boolean badgeReviewer and/or distinguishedCommittee permission flags'
    );
  }

  const userRef = db.collection('users').doc(targetUid);
  const userSnap = await userRef.get();
  const userData = userSnap.data() || {};
  const targetAuthUser = await getSafeAuthUser(targetUid);
  const existingClaims = targetAuthUser?.customClaims || {};

  if (isBadgeOwnerClaim(existingClaims) || userData.appRole === 'OWNER') {
    throw new HttpsError('permission-denied', 'Owner account claims cannot be altered remotely');
  }

  const nextBadgeReviewer = typeof badgeReviewer === 'boolean'
    ? badgeReviewer
    : existingClaims.badgeReviewer === true;
  const nextCommittee = typeof distinguishedCommittee === 'boolean'
    ? distinguishedCommittee
    : existingClaims.distinguishedCommittee === true;
  const now = Date.now();

  await setSafeCustomClaims(targetUid, {
    ...existingClaims,
    badgeReviewer: nextBadgeReviewer,
    distinguishedCommittee: nextCommittee
  });

  await userRef.set({
    id: targetUid,
    isBadgeReviewerClaim: nextBadgeReviewer,
    isDistinguishedCommitteeClaim: nextCommittee
  }, { merge: true });

  const auditId = `audit_badge_gov_${now}_${targetUid.slice(0, 6)}`;
  const batch = db.batch();
  batch.set(
    db.collection('auditLogs').doc(auditId),
    buildAuthoritativeAuditRecord({
      id: auditId,
      eventType: 'BADGE_GOVERNANCE_ROLE_UPDATED',
      actorUid: authContext.uid,
      targetUid,
      action: 'MANAGE_BADGE_GOVERNANCE_ROLE',
      newRole: `badgeReviewer=${nextBadgeReviewer},distinguishedCommittee=${nextCommittee}`,
      result: 'SUCCESS',
      metadata: {
        badgeReviewer: String(nextBadgeReviewer),
        distinguishedCommittee: String(nextCommittee)
      }
    })
  );
  batch.set(
    db.collection('badgeAuditLogs').doc(auditId),
    buildBadgeAuditRecord({
      id: auditId,
      targetUid,
      badgeType: nextCommittee ? 'DISTINGUISHED_PROFESSIONAL' : 'UNIVERSITY_FACULTY',
      action: 'APPROVED',
      actorUid: authContext.uid,
      actorRoleSummary: 'OWNER',
      previousStatus: 'ROLE_UPDATE',
      newStatus: `badgeReviewer=${nextBadgeReviewer};committee=${nextCommittee}`,
      reason: 'Owner updated separated verification governance role',
      nowMillis: now
    })
  );
  await batch.commit();

  return {
    success: true,
    targetUid,
    badgeReviewer: nextBadgeReviewer,
    distinguishedCommittee: nextCommittee
  };
}

// Adapters for direct invocation in unit tests (data, context) where context = { auth: ... }
export async function enrollInTrainingDirect(data, context) {
  return enrollInTrainingHandler(data, context?.auth);
}
export async function completeTrainingCourseDirect(data, context) {
  return completeTrainingCourseHandler(data, context?.auth);
}
export async function updateCmeProgressDirect(data, context) {
  return updateCmeProgressHandler(data, context?.auth);
}
export async function setReviewerRoleDirect(data, context) {
  return setReviewerRoleHandler(data, context?.auth);
}
export async function revokeReviewerRoleDirect(data, context) {
  return revokeReviewerRoleHandler(data, context?.auth);
}
export async function submitVerificationRequestDirect(data, context) {
  return submitVerificationRequestHandler(data, context?.auth);
}
export async function reviewVerificationRequestDirect(data, context) {
  return reviewVerificationRequestHandler(data, context?.auth);
}
export async function manageUserAccountDirect(data, context) {
  return manageUserAccountHandler(data, context?.auth);
}
export async function moderateCommunityContentDirect(data, context) {
  return moderateCommunityContentHandler(data, context?.auth);
}
export async function updateAdminSettingsDirect(data, context) {
  return updateAdminSettingsHandler(data, context?.auth);
}
export async function notifyCaseDiscussionMessageDirect(data, context) {
  return notifyCaseDiscussionMessageHandler(data, context?.auth);
}
export async function submitBadgeApplicationDirect(data, context) {
  return submitBadgeApplicationHandler(data, context?.auth);
}
export async function reviewBadgeApplicationDirect(data, context) {
  return reviewBadgeApplicationHandler(data, context?.auth);
}
export async function manageBadgeGovernanceRoleDirect(data, context) {
  return manageBadgeGovernanceRoleHandler(data, context?.auth);
}

// Callable Cloud Functions (Firebase Functions v2 https.onCall exports in us-central1)
export const enrollInTraining = onCall(CALLABLE_OPTIONS, async (request) => {
  return enrollInTrainingHandler(request.data, request.auth);
});

export const completeTrainingCourse = onCall(CALLABLE_OPTIONS, async (request) => {
  return completeTrainingCourseHandler(request.data, request.auth);
});

export const updateCmeProgress = onCall(CALLABLE_OPTIONS, async (request) => {
  return updateCmeProgressHandler(request.data, request.auth);
});

export const setReviewerRole = onCall(CALLABLE_OPTIONS, async (request) => {
  return setReviewerRoleHandler(request.data, request.auth);
});

export const revokeReviewerRole = onCall(CALLABLE_OPTIONS, async (request) => {
  return revokeReviewerRoleHandler(request.data, request.auth);
});

export const submitVerificationRequest = onCall(CALLABLE_OPTIONS, async (request) => {
  return submitVerificationRequestHandler(request.data, request.auth);
});

export const reviewVerificationRequest = onCall(CALLABLE_OPTIONS, async (request) => {
  return reviewVerificationRequestHandler(request.data, request.auth);
});

export const manageUserAccount = onCall(CALLABLE_OPTIONS, async (request) => {
  return manageUserAccountHandler(request.data, request.auth);
});

export const moderateCommunityContent = onCall(CALLABLE_OPTIONS, async (request) => {
  return moderateCommunityContentHandler(request.data, request.auth);
});

export const updateAdminSettings = onCall(CALLABLE_OPTIONS, async (request) => {
  return updateAdminSettingsHandler(request.data, request.auth);
});

export const notifyCaseDiscussionMessage = onCall(CALLABLE_OPTIONS, async (request) => {
  return notifyCaseDiscussionMessageHandler(request.data, request.auth);
});

export const submitBadgeApplication = onCall(CALLABLE_OPTIONS, async (request) => {
  return submitBadgeApplicationHandler(request.data, request.auth);
});

export const reviewBadgeApplication = onCall(CALLABLE_OPTIONS, async (request) => {
  return reviewBadgeApplicationHandler(request.data, request.auth);
});

export const manageBadgeGovernanceRole = onCall(CALLABLE_OPTIONS, async (request) => {
  return manageBadgeGovernanceRoleHandler(request.data, request.auth);
});
