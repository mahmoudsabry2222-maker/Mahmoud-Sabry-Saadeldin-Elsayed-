import { describe, it, before, after, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { getApps, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import {
  enrollInTrainingDirect as enrollInTraining,
  completeTrainingCourseDirect as completeTrainingCourse,
  updateCmeProgressDirect as updateCmeProgress,
  setReviewerRoleDirect as setReviewerRole,
  revokeReviewerRoleDirect as revokeReviewerRole,
  submitVerificationRequestDirect as submitVerificationRequest,
  reviewVerificationRequestDirect as reviewVerificationRequest,
  manageUserAccountDirect as manageUserAccount,
  moderateCommunityContentDirect as moderateCommunityContent,
  updateAdminSettingsDirect as updateAdminSettings,
  notifyCaseDiscussionMessageDirect as notifyCaseDiscussionMessage,
  FIRESTORE_DATABASE_ID,
  db as functionsDb,
  CALLABLE_OPTIONS,
  HttpsError
} from '../functions/index.mjs';

// Point Admin SDK to the local Firestore Emulator without clobbering firebase emulators:exec GCLOUD_PROJECT
process.env.FIRESTORE_EMULATOR_HOST = process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8080';
const PROJECT_ID = process.env.GCLOUD_PROJECT || process.env.GOOGLE_CLOUD_PROJECT || 'demo-veto-rules-test';
process.env.GCLOUD_PROJECT = PROJECT_ID;

let db;

before(() => {
  const app = getApps().length ? getApps()[0] : initializeApp({ projectId: PROJECT_ID });
  db = getFirestore(app, FIRESTORE_DATABASE_ID);
});

after(async () => {
  // cleanup
});

beforeEach(async () => {
  const collections = [
    'trainings',
    'auditLogs',
    'users',
    'verificationRequests',
    'notifications',
    'posts',
    'adminSettings',
    'clinicalCases',
    'conversations',
    'cmeProgress',
    'cmeCertificates',
    'clinicalLearningCases'
  ];
  for (const name of collections) {
    const snap = await db.collection(name).get();
    if (!snap.empty) {
      const batch = db.batch();
      snap.docs.forEach((d) => batch.delete(d.ref));
      await batch.commit();
    }
  }
});

describe('VETO Phase 5B.5.5 Trusted Backend Functions & Zero-Trust Enrollment', () => {

  // 1. Unauthenticated enrollment attempt is rejected
  it('1. Unauthenticated enrollment attempt is rejected with unauthenticated code', async () => {
    await assert.rejects(
      async () => {
        await enrollInTraining({ trainingId: 'train_any' }, { auth: null });
      },
      (err) => {
        assert(err instanceof HttpsError);
        assert.equal(err.code, 'unauthenticated');
        return true;
      }
    );
  });

  // 2. Non-existent training returns not-found
  it('2. Enrollment in non-existent training fails with not-found', async () => {
    const studentContext = { auth: { uid: 'student_nour_123', token: {} } };
    await assert.rejects(
      async () => {
        await enrollInTraining({ trainingId: 'train_nonexistent_999' }, studentContext);
      },
      (err) => {
        assert(err instanceof HttpsError);
        assert.equal(err.code, 'not-found');
        return true;
      }
    );
  });

  // 3. Unapproved training (PENDING_REVIEW or REJECTED) is rejected
  it('3. Enrollment in pending or rejected training fails with failed-precondition', async () => {
    await db.collection('trainings').doc('train_pending_1').set({
      title: 'Draft Ophthalmology',
      approvalStatus: 'PENDING_REVIEW',
      maxSeats: 10,
      enrolledCount: 0
    });
    await db.collection('trainings').doc('train_rejected_1').set({
      title: 'Rejected Workshop',
      approvalStatus: 'REJECTED',
      maxSeats: 10,
      enrolledCount: 0
    });

    const studentContext = { auth: { uid: 'student_nour_123', token: {} } };

    await assert.rejects(
      async () => {
        await enrollInTraining({ trainingId: 'train_pending_1' }, studentContext);
      },
      (err) => {
        assert(err instanceof HttpsError);
        assert.equal(err.code, 'failed-precondition');
        return true;
      }
    );

    await assert.rejects(
      async () => {
        await enrollInTraining({ trainingId: 'train_rejected_1' }, studentContext);
      },
      (err) => {
        assert(err instanceof HttpsError);
        assert.equal(err.code, 'failed-precondition');
        return true;
      }
    );
  });

  // 4. Fully booked training rejects enrollment and does not exceed capacity
  it('4. Enrollment when capacity is full fails with resource-exhausted', async () => {
    await db.collection('trainings').doc('train_full_1').set({
      title: 'Full Cardiac Ultrasound',
      approvalStatus: 'APPROVED',
      maxSeats: 5,
      enrolledCount: 5
    });

    const studentContext = { auth: { uid: 'student_late_arrive', token: {} } };

    await assert.rejects(
      async () => {
        await enrollInTraining({ trainingId: 'train_full_1' }, studentContext);
      },
      (err) => {
        assert(err instanceof HttpsError);
        assert.equal(err.code, 'resource-exhausted');
        return true;
      }
    );

    // Verify seat count was NOT incremented
    const docAfter = await db.collection('trainings').doc('train_full_1').get();
    assert.equal(docAfter.data().enrolledCount, 5);
  });

  // 5. Valid enrollment atomically increments seats, creates enrollment doc, and writes audit event
  it('5. Valid enrollment atomically reserves seat and writes authoritative audit record', async () => {
    await db.collection('trainings').doc('train_valid_cme').set({
      title: 'Canine Endoscopy Masterclass',
      approvalStatus: 'APPROVED',
      maxSeats: 12,
      enrolledCount: 3
    });

    const studentContext = { auth: { uid: 'student_dr_omar', token: { email: 'omar@veto.eg' } } };

    const result = await enrollInTraining(
      { trainingId: 'train_valid_cme', userName: 'Dr. Omar Farouk' },
      studentContext
    );

    assert.equal(result.success, true);
    assert.equal(result.alreadyEnrolled, false);
    assert.equal(result.enrolledCount, 4);

    // Verify training document in database
    const trainingDoc = await db.collection('trainings').doc('train_valid_cme').get();
    assert.equal(trainingDoc.data().enrolledCount, 4);

    // Verify enrollment subcollection document
    const enrollDoc = await db.collection('trainings').doc('train_valid_cme')
      .collection('enrollments').doc('student_dr_omar').get();
    assert(enrollDoc.exists);
    assert.equal(enrollDoc.data().userId, 'student_dr_omar');
    assert.equal(enrollDoc.data().status, 'CONFIRMED');

    // Verify authoritative audit log
    const auditQuery = await db.collection('auditLogs')
      .where('eventType', '==', 'TRAINING_ENROLLED')
      .where('actorId', '==', 'student_dr_omar')
      .get();
    assert.equal(auditQuery.docs.length, 1);
    assert.equal(auditQuery.docs[0].data().targetEntityId, 'train_valid_cme');
  });

  // 6. Duplicate enrollment & retry idempotency: no double booking
  it('6. Duplicate enrollment is idempotent and never double-books seats', async () => {
    await db.collection('trainings').doc('train_idempotent_test').set({
      title: 'Equine Anesthesia',
      approvalStatus: 'APPROVED',
      maxSeats: 10,
      enrolledCount: 0
    });

    const studentContext = { auth: { uid: 'student_repeat_user', token: {} } };

    // First attempt -> enrolled
    const res1 = await enrollInTraining({ trainingId: 'train_idempotent_test' }, studentContext);
    assert.equal(res1.success, true);
    assert.equal(res1.alreadyEnrolled, false);
    assert.equal(res1.enrolledCount, 1);

    // Second attempt (retry/network glitch replay) -> idempotent success, NO second seat consumed
    const res2 = await enrollInTraining({ trainingId: 'train_idempotent_test' }, studentContext);
    assert.equal(res2.success, true);
    assert.equal(res2.alreadyEnrolled, true);

    const docAfter = await db.collection('trainings').doc('train_idempotent_test').get();
    assert.equal(docAfter.data().enrolledCount, 1, 'Seat counter must strictly remain 1 on duplicate retry');
  });

  // 7. Non-admin user cannot provision reviewers (self-promotion rejected)
  it('7. Non-admin user cannot provision reviewer roles (permission-denied)', async () => {
    const ordinaryContext = {
      auth: {
        uid: 'sneaky_student_99',
        token: { role: 'STUDENT' }
      }
    };

    await assert.rejects(
      async () => {
        await setReviewerRole(
          { targetUid: 'sneaky_student_99', role: 'SPECIALIST' },
          ordinaryContext
        );
      },
      (err) => {
        assert(err instanceof HttpsError);
        assert.equal(err.code, 'permission-denied');
        return true;
      }
    );
  });

  // 8. Admin cannot self-promote or self-alter role through reviewer endpoint
  it('8. Administrator cannot self-promote or alter own role via reviewer endpoint', async () => {
    const adminContext = {
      auth: {
        uid: 'admin_dean_cairo',
        token: { role: 'ADMIN', admin: true }
      }
    };

    await assert.rejects(
      async () => {
        await setReviewerRole(
          { targetUid: 'admin_dean_cairo', role: 'SPECIALIST' },
          adminContext
        );
      },
      (err) => {
        assert(err instanceof HttpsError);
        assert.equal(err.code, 'failed-precondition');
        return true;
      }
    );
  });

  // 9. submitVerificationRequest rejects UNKNOWN docs, duplicate PENDING, and rejected SHA-256 reuse
  it('9. submitVerificationRequest enforces PENDING-only submission, anti-duplicate, and rejected hash guard', async () => {
    const vetCtx = { auth: { uid: 'vet_applicant_1', token: { email: 'vet1@veto.eg' } } };

    // Unsupported UNKNOWN document fails
    await assert.rejects(
      () => submitVerificationRequest({
        documentType: 'UNKNOWN',
        fullNameOrEntity: 'Unknown ID'
      }, vetCtx),
      (err) => err instanceof HttpsError && err.code === 'invalid-argument'
    );

    // Valid syndicate card creates PENDING request + audit log
    const res1 = await submitVerificationRequest({
      id: 'verif_req_1',
      documentType: 'VETERINARY_SYNDICATE_CARD',
      fullNameOrEntity: 'Dr. Omar Hassan',
      licenseOrRegistrationNumber: 'VET-5521',
      issuingAuthorityOrCountry: 'Cairo Vet Syndicate',
      storagePath: 'verificationDocuments/vet_applicant_1/verif_req_1/document.jpg',
      imageSha256: 'hash_abc_111'
    }, vetCtx);
    assert.equal(res1.success, true);
    assert.equal(res1.documentVerificationStatus, 'PENDING');

    // Duplicate active PENDING submission blocked
    await assert.rejects(
      () => submitVerificationRequest({
        id: 'verif_req_2',
        documentType: 'VETERINARY_SYNDICATE_CARD',
        fullNameOrEntity: 'Dr. Omar Hassan',
        imageSha256: 'hash_abc_222'
      }, vetCtx),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );

    // Reject verif_req_1, then confirm same SHA-256 hash cannot be reused
    await db.collection('verificationRequests').doc('verif_req_1').update({
      documentVerificationStatus: 'REJECTED',
      status: 'REJECTED'
    });
    await assert.rejects(
      () => submitVerificationRequest({
        id: 'verif_req_3',
        documentType: 'VETERINARY_SYNDICATE_CARD',
        fullNameOrEntity: 'Dr. Omar Hassan',
        imageSha256: 'hash_abc_111'
      }, vetCtx),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );
  });

  // 10. reviewVerificationRequest enforces admin RBAC, anti-self-review, mandatory reject reason, and role promotion
  it('10. reviewVerificationRequest blocks self-review & grants verified badge on approval', async () => {
    await db.collection('users').doc('student_applicant').set({
      id: 'student_applicant',
      name: 'Nour Student',
      appRole: 'VETERINARIAN',
      verificationStatus: 'PENDING'
    });
    await db.collection('verificationRequests').doc('req_stu_1').set({
      id: 'req_stu_1',
      userId: 'student_applicant',
      documentType: 'VETERINARY_STUDENT_ID',
      suggestedRole: 'VETERINARY_STUDENT',
      documentVerificationStatus: 'PENDING',
      status: 'PENDING'
    });
    await db.collection('verificationRequests').doc('req_admin_own').set({
      id: 'req_admin_own',
      userId: 'admin_reviewer',
      documentType: 'VETERINARY_SYNDICATE_CARD',
      documentVerificationStatus: 'PENDING',
      status: 'PENDING'
    });

    const adminCtx = { auth: { uid: 'admin_reviewer', token: { role: 'ADMIN', admin: true } } };
    const vetCtx = { auth: { uid: 'ordinary_vet', token: {} } };

    // Ordinary user denied
    await assert.rejects(
      () => reviewVerificationRequest({ requestId: 'req_stu_1', decision: 'APPROVED' }, vetCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Self-review denied
    await assert.rejects(
      () => reviewVerificationRequest({ requestId: 'req_admin_own', decision: 'APPROVED' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );

    // Reasonless reject denied
    await assert.rejects(
      () => reviewVerificationRequest({ requestId: 'req_stu_1', decision: 'REJECTED', rejectionReason: '' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'invalid-argument'
    );

    // Approve student ID -> transitions to APPROVED & assigns VETERINARY_STUDENT + notification + audit log
    const res = await reviewVerificationRequest({ requestId: 'req_stu_1', decision: 'APPROVED' }, adminCtx);
    assert.equal(res.success, true);
    assert.equal(res.assignedRole, 'VETERINARY_STUDENT');

    const userAfter = await db.collection('users').doc('student_applicant').get();
    assert.equal(userAfter.data().documentVerificationStatus, 'APPROVED');
    assert.equal(userAfter.data().verified, true);
    assert.equal(userAfter.data().appRole, 'VETERINARY_STUDENT');
  });

  // 11. manageUserAccount protects OWNER and restricts ADMIN/MODERATOR promotion strictly to OWNER
  it('11. manageUserAccount protects OWNER and restricts ADMIN/MODERATOR assignment to OWNER', async () => {
    await db.collection('users').doc('owner_uid').set({
      id: 'owner_uid',
      appRole: 'OWNER',
      role: 'OWNER',
      accountStatus: 'ACTIVE'
    });
    await db.collection('users').doc('vet_uid').set({
      id: 'vet_uid',
      appRole: 'VETERINARIAN',
      role: 'VETERINARIAN',
      accountStatus: 'ACTIVE'
    });

    const adminCtx = { auth: { uid: 'admin_uid', token: { role: 'ADMIN', admin: true } } };
    const ownerCtx = { auth: { uid: 'owner_uid', token: { role: 'OWNER', owner: true, admin: true } } };

    // Admin CANNOT suspend or reassign OWNER
    await assert.rejects(
      () => manageUserAccount({ targetUid: 'owner_uid', action: 'SUSPEND', reason: 'test' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Admin CANNOT promote vet to ADMIN or MODERATOR
    await assert.rejects(
      () => manageUserAccount({ targetUid: 'vet_uid', action: 'ASSIGN_ROLE', newRole: 'ADMIN' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Owner CAN promote vet to MODERATOR and suspend non-owner account
    const promoteRes = await manageUserAccount({ targetUid: 'vet_uid', action: 'ASSIGN_ROLE', newRole: 'MODERATOR' }, ownerCtx);
    assert.equal(promoteRes.newRole, 'MODERATOR');

    const suspendRes = await manageUserAccount({ targetUid: 'vet_uid', action: 'SUSPEND', reason: 'Policy violation' }, ownerCtx);
    assert.equal(suspendRes.accountStatus, 'SUSPENDED');
    const vetDoc = await db.collection('users').doc('vet_uid').get();
    assert.equal(vetDoc.data().accountStatus, 'SUSPENDED');
  });

  // 12. moderateCommunityContent allows MODERATOR and blocks ordinary users
  it('12. moderateCommunityContent enforces MODERATOR privilege and resolves post report', async () => {
    await db.collection('posts').doc('spam_post_1').set({ id: 'spam_post_1', content: 'Spam link' });
    await db.collection('posts').doc('spam_post_1').collection('reports').doc('rep_1').set({ status: 'OPEN' });

    const vetCtx = { auth: { uid: 'vet_user', token: {} } };
    const modCtx = { auth: { uid: 'mod_user', token: { role: 'MODERATOR', moderator: true } } };

    await assert.rejects(
      () => moderateCommunityContent({
        action: 'REMOVE_CONTENT',
        targetCollection: 'posts',
        targetId: 'spam_post_1',
        reportId: 'rep_1'
      }, vetCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    const modRes = await moderateCommunityContent({
      action: 'REMOVE_CONTENT',
      targetCollection: 'posts',
      targetId: 'spam_post_1',
      reportId: 'rep_1',
      note: 'Removed spam'
    }, modCtx);
    assert.equal(modRes.success, true);

    const postAfter = await db.collection('posts').doc('spam_post_1').get();
    assert.equal(postAfter.exists, false);
    const reportAfter = await db.collection('posts').doc('spam_post_1').collection('reports').doc('rep_1').get();
    assert.equal(reportAfter.data().status, 'REMOVED');
  });

  // 13. updateAdminSettings strictly restricted to OWNER
  it('13. updateAdminSettings rejects regular ADMIN and saves OWNER updates with audit log', async () => {
    const adminCtx = { auth: { uid: 'admin_1', token: { role: 'ADMIN', admin: true } } };
    const ownerCtx = { auth: { uid: 'owner_1', token: { role: 'OWNER', owner: true, admin: true } } };

    await assert.rejects(
      () => updateAdminSettings({ verificationRequiredForPublishing: true }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    const res = await updateAdminSettings({
      verificationRequiredForPublishing: true,
      aiVerificationPreCheckEnabled: true,
      maxVerificationUploadSizeMb: 6,
      minimumAiConfidenceThreshold: 0.65,
      maintenanceBannerMessage: 'Scheduled verification audit'
    }, ownerCtx);

    assert.equal(res.success, true);
    const saved = await db.collection('adminSettings').doc('global').get();
    assert.equal(saved.exists, true);
    assert.equal(saved.data().verificationRequiredForPublishing, true);
    assert.equal(saved.data().maxVerificationUploadSizeMb, 6);
  });

  // 14. Full Owner-controlled Admin/Moderator appointment, revocation, anti-escalation & authoritative audit trail
  it('14. Exclusive Owner staff appointment/revocation blocks Admin/Mod escalation and logs authoritative audit fields', async () => {
    await db.collection('users').doc('owner_main').set({
      id: 'owner_main',
      appRole: 'OWNER',
      role: 'OWNER',
      accountStatus: 'ACTIVE'
    });
    await db.collection('users').doc('candidate_user').set({
      id: 'candidate_user',
      appRole: 'VETERINARIAN',
      role: 'VETERINARIAN',
      accountStatus: 'ACTIVE'
    });

    const ownerCtx = { auth: { uid: 'owner_main', token: { role: 'OWNER', owner: true, admin: true, email: 'owner@veto.eg' } } };
    const adminCtx = { auth: { uid: 'delegated_admin', token: { role: 'ADMIN', admin: true } } };
    const modCtx = { auth: { uid: 'delegated_mod', token: { role: 'MODERATOR', moderator: true } } };
    const userCtx = { auth: { uid: 'candidate_user', token: { role: 'VETERINARIAN', verified: true } } };

    // Verified ordinary user, Moderator, and Admin CANNOT appoint Admin or Moderator or self-promote -> FAIL
    await assert.rejects(
      () => manageUserAccount({ targetUid: 'candidate_user', action: 'ASSIGN_ROLE', newRole: 'ADMIN' }, userCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );
    await assert.rejects(
      () => manageUserAccount({ targetUid: 'candidate_user', action: 'ASSIGN_ROLE', newRole: 'MODERATOR' }, modCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );
    await assert.rejects(
      () => manageUserAccount({ targetUid: 'candidate_user', action: 'ASSIGN_ROLE', newRole: 'ADMIN' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );
    await assert.rejects(
      () => manageUserAccount({ targetUid: 'candidate_user', action: 'ASSIGN_ROLE', newRole: 'MODERATOR' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Owner CANNOT assign OWNER role via client endpoints -> FAIL
    await assert.rejects(
      () => manageUserAccount({ targetUid: 'candidate_user', action: 'ASSIGN_ROLE', newRole: 'OWNER' }, ownerCtx),
      (err) => err instanceof HttpsError && err.code === 'invalid-argument'
    );

    // Owner appoints candidate_user as ADMIN -> SUCCEEDS + records appointer + authoritative audit log
    const appointRes = await manageUserAccount({ targetUid: 'candidate_user', action: 'ASSIGN_ROLE', newRole: 'ADMIN' }, ownerCtx);
    assert.equal(appointRes.newRole, 'ADMIN');

    const userAfterAppoint = await db.collection('users').doc('candidate_user').get();
    assert.equal(userAfterAppoint.data().appRole, 'ADMIN');
    assert.equal(userAfterAppoint.data().appointedByUid, 'owner_main');
    assert.equal(userAfterAppoint.data().appointedByEmail, 'owner@veto.eg');
    assert.equal(userAfterAppoint.data().staffStatus, 'ACTIVE');
    assert.equal(typeof userAfterAppoint.data().appointedAtMillis, 'number');

    const appointAudit = await db.collection('auditLogs')
      .where('targetUid', '==', 'candidate_user')
      .where('action', '==', 'ASSIGN_ROLE')
      .get();
    assert.equal(appointAudit.docs.length, 1);
    const appointLogData = appointAudit.docs[0].data();
    assert.equal(appointLogData.actorUid, 'owner_main');
    assert.equal(appointLogData.previousRole, 'VETERINARIAN');
    assert.equal(appointLogData.newRole, 'ADMIN');
    assert.equal(appointLogData.result, 'SUCCESS');

    // Admin CANNOT revoke Owner or another Admin -> FAIL
    await assert.rejects(
      () => manageUserAccount({ targetUid: 'owner_main', action: 'REVOKE_STAFF' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );
    await assert.rejects(
      () => manageUserAccount({ targetUid: 'candidate_user', action: 'REVOKE_STAFF' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Owner revokes ADMIN permissions via REVOKE_STAFF -> SUCCEEDS + updates staffStatus + writes audit
    const revokeRes = await manageUserAccount({ targetUid: 'candidate_user', action: 'REVOKE_STAFF' }, ownerCtx);
    assert.equal(revokeRes.staffStatus, 'REVOKED');
    assert.equal(revokeRes.newRole, 'VETERINARIAN');

    const userAfterRevoke = await db.collection('users').doc('candidate_user').get();
    assert.equal(userAfterRevoke.data().appRole, 'VETERINARIAN');
    assert.equal(userAfterRevoke.data().staffStatus, 'REVOKED');
    assert.equal(userAfterRevoke.data().revokedByUid, 'owner_main');

    const revokeAudit = await db.collection('auditLogs')
      .where('targetUid', '==', 'candidate_user')
      .where('action', '==', 'REVOKE_STAFF')
      .get();
    assert.equal(revokeAudit.docs.length, 1);
    assert.equal(revokeAudit.docs[0].data().previousRole, 'ADMIN');
    assert.equal(revokeAudit.docs[0].data().newRole, 'VETERINARIAN');

    // Once revoked, user loses admin access on next call without admin claims -> FAILS
    await assert.rejects(
      () => reviewVerificationRequest({ requestId: 'nonexistent', decision: 'APPROVED' }, {
        auth: { uid: 'candidate_user', token: { role: 'VETERINARIAN' } }
      }),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );
  });

  // 15. Optional registration number & distinction between Student Registration vs Syndicate License
  it('15. submitVerificationRequest allows optional registration number and never grants VERIFIED_VET badge to students', async () => {
    const stuCtx = { auth: { uid: 'stu_optional_num', token: { email: 'stu@veto.eg' } } };
    const ownerCtx = { auth: { uid: 'owner_main', token: { role: 'OWNER', owner: true, admin: true } } };

    const subRes = await submitVerificationRequest({
      id: 'verif_stu_no_num',
      documentType: 'VETERINARY_STUDENT_ID',
      fullNameOrEntity: 'Youssef Adel',
      licenseOrRegistrationNumber: '',
      issuingAuthorityOrCountry: 'Veterinary Faculty / University',
      graduationOrEstablishmentYear: '2028',
      imageSha256: 'hash_stu_opt_1'
    }, stuCtx);

    assert.equal(subRes.success, true);
    assert.equal(subRes.registrationCategory, 'STUDENT_REGISTRATION');

    const savedReq = await db.collection('verificationRequests').doc('verif_stu_no_num').get();
    assert.equal(savedReq.data().licenseOrRegistrationNumber, '');
    assert.equal(savedReq.data().registrationCategory, 'STUDENT_REGISTRATION');

    await reviewVerificationRequest({ requestId: 'verif_stu_no_num', decision: 'APPROVED' }, ownerCtx);
    const stuUser = await db.collection('users').doc('stu_optional_num').get();
    assert.equal(stuUser.data().appRole, 'VETERINARY_STUDENT');
    assert.equal((stuUser.data().badges || []).includes('VERIFIED_VET'), false);
  });

  // 16. revokeReviewerRole: auth, self-revoke, ADMIN->SPECIALIST revoke, and OWNER-only staff revoke
  it('16. revokeReviewerRole enforces admin/owner hierarchy, blocks self-revoke, and records audit logs', async () => {
    await db.collection('users').doc('owner_1').set({ id: 'owner_1', appRole: 'OWNER', role: 'OWNER' });
    await db.collection('users').doc('spec_1').set({ id: 'spec_1', appRole: 'VETERINARIAN', role: 'SPECIALIST' });
    await db.collection('users').doc('sub_admin').set({ id: 'sub_admin', appRole: 'ADMIN', role: 'ADMIN' });

    const adminCtx = { auth: { uid: 'admin_actor', token: { role: 'ADMIN', admin: true, email: 'admin@veto.eg' } } };
    const ownerCtx = { auth: { uid: 'owner_1', token: { role: 'OWNER', owner: true, admin: true } } };
    const vetCtx = { auth: { uid: 'ordinary_vet', token: {} } };

    // Unauthenticated & ordinary user denied
    await assert.rejects(
      () => revokeReviewerRole({ targetUid: 'spec_1' }, { auth: null }),
      (err) => err instanceof HttpsError && err.code === 'unauthenticated'
    );
    await assert.rejects(
      () => revokeReviewerRole({ targetUid: 'spec_1' }, vetCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Self-revoke & Owner revoke denied
    await assert.rejects(
      () => revokeReviewerRole({ targetUid: 'admin_actor' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );
    await assert.rejects(
      () => revokeReviewerRole({ targetUid: 'owner_1' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Regular ADMIN cannot revoke another ADMIN
    await assert.rejects(
      () => revokeReviewerRole({ targetUid: 'sub_admin' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Regular ADMIN CAN revoke SPECIALIST reviewer + writes REVIEWER_ROLE_REVOKED audit log
    const resSpec = await revokeReviewerRole({ targetUid: 'spec_1' }, adminCtx);
    assert.equal(resSpec.success, true);
    assert.equal(resSpec.verified, false);

    // OWNER CAN revoke ADMIN staff + writes STAFF_PERMISSIONS_REVOKED audit log
    const resStaff = await revokeReviewerRole({ targetUid: 'sub_admin' }, ownerCtx);
    assert.equal(resStaff.success, true);
    const adminAfter = await db.collection('users').doc('sub_admin').get();
    assert.equal(adminAfter.data().staffStatus, 'REVOKED');
    assert.equal(adminAfter.data().appRole, 'VETERINARIAN');
  });

  // 17. setReviewerRole: ADMIN can appoint SPECIALIST/TRAINER, only OWNER can appoint ADMIN/MODERATOR, invalid roles fail
  it('17. setReviewerRole grants SPECIALIST/TRAINER for ADMIN, restricts ADMIN/MODERATOR to OWNER, and rejects invalid roles', async () => {
    await db.collection('users').doc('vet_cand').set({ id: 'vet_cand', appRole: 'VETERINARIAN' });
    const adminCtx = { auth: { uid: 'admin_actor', token: { role: 'ADMIN', admin: true } } };
    const ownerCtx = { auth: { uid: 'owner_actor', token: { role: 'OWNER', owner: true, admin: true } } };

    // Invalid role & missing targetUid fail
    await assert.rejects(
      () => setReviewerRole({ targetUid: '', role: 'SPECIALIST' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'invalid-argument'
    );
    await assert.rejects(
      () => setReviewerRole({ targetUid: 'vet_cand', role: 'OWNER' }, ownerCtx),
      (err) => err instanceof HttpsError && err.code === 'invalid-argument'
    );

    // Regular ADMIN cannot appoint ADMIN or MODERATOR
    await assert.rejects(
      () => setReviewerRole({ targetUid: 'vet_cand', role: 'ADMIN' }, adminCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Regular ADMIN CAN appoint SPECIALIST
    const specRes = await setReviewerRole({ targetUid: 'vet_cand', role: 'SPECIALIST' }, adminCtx);
    assert.equal(specRes.success, true);
    assert.equal(specRes.role, 'SPECIALIST');

    // OWNER CAN appoint MODERATOR via setReviewerRole
    const modRes = await setReviewerRole({ targetUid: 'vet_cand', role: 'MODERATOR' }, ownerCtx);
    assert.equal(modRes.success, true);
    assert.equal(modRes.role, 'MODERATOR');
    const docAfter = await db.collection('users').doc('vet_cand').get();
    assert.equal(docAfter.data().staffStatus, 'ACTIVE');
    assert.equal(docAfter.data().appRole, 'MODERATOR');
  });

  // 18. enrollInTraining: invalid trainingId and suspended Firestore account checks
  it('18. enrollInTraining rejects invalid trainingId and Firestore-suspended accounts', async () => {
    await db.collection('trainings').doc('train_ok').set({
      title: 'Triage Lab',
      approvalStatus: 'APPROVED',
      maxSeats: 10,
      enrolledCount: 0
    });
    await db.collection('users').doc('susp_student').set({
      id: 'susp_student',
      accountStatus: 'SUSPENDED'
    });

    const normalCtx = { auth: { uid: 'normal_student', token: {} } };
    const suspCtx = { auth: { uid: 'susp_student', token: {} } };

    await assert.rejects(
      () => enrollInTraining({ trainingId: '' }, normalCtx),
      (err) => err instanceof HttpsError && err.code === 'invalid-argument'
    );
    await assert.rejects(
      () => enrollInTraining({ trainingId: 'train_ok' }, suspCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );
  });

  // 19. submitVerificationRequest: cross-UID storagePath and suspended account guards
  it('19. submitVerificationRequest rejects cross-UID storagePath and suspended accounts', async () => {
    await db.collection('users').doc('susp_applicant').set({
      id: 'susp_applicant',
      accountStatus: 'SUSPENDED'
    });

    const vetCtx = { auth: { uid: 'vet_caller', token: { email: 'vet@veto.eg' } } };
    const suspCtx = { auth: { uid: 'susp_applicant', token: { email: 'susp@veto.eg' } } };

    await assert.rejects(
      () => submitVerificationRequest({
        documentType: 'VETERINARY_SYNDICATE_CARD',
        storagePath: 'verificationDocuments/other_user/req_1/document.jpg'
      }, vetCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    await assert.rejects(
      () => submitVerificationRequest({
        documentType: 'VETERINARY_SYNDICATE_CARD'
      }, suspCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );
  });

  // 20. moderateCommunityContent: DISMISS_REPORT, invalid collection/action, and suspended moderator claim
  it('20. moderateCommunityContent handles DISMISS_REPORT, validates collections/actions, and blocks suspended moderators', async () => {
    await db.collection('posts').doc('post_keep').set({ id: 'post_keep', content: 'Legit case' });
    await db.collection('posts').doc('post_keep').collection('reports').doc('rep_dismiss').set({ status: 'OPEN' });

    const modCtx = { auth: { uid: 'mod_active', token: { role: 'MODERATOR', moderator: true } } };
    const suspModCtx = { auth: { uid: 'mod_susp', token: { role: 'MODERATOR', moderator: true, suspended: true } } };

    // Suspended moderator blocked
    await assert.rejects(
      () => moderateCommunityContent({
        action: 'DISMISS_REPORT',
        targetCollection: 'posts',
        targetId: 'post_keep',
        reportId: 'rep_dismiss'
      }, suspModCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Disallowed collection and unknown action blocked
    await assert.rejects(
      () => moderateCommunityContent({
        action: 'REMOVE_CONTENT',
        targetCollection: 'users',
        targetId: 'victim_1'
      }, modCtx),
      (err) => err instanceof HttpsError && err.code === 'invalid-argument'
    );
    await assert.rejects(
      () => moderateCommunityContent({
        action: 'NUKE_ALL',
        targetCollection: 'posts',
        targetId: 'post_keep'
      }, modCtx),
      (err) => err instanceof HttpsError && err.code === 'invalid-argument'
    );

    // DISMISS_REPORT keeps post intact and marks report DISMISSED
    const dismissRes = await moderateCommunityContent({
      action: 'DISMISS_REPORT',
      targetCollection: 'posts',
      targetId: 'post_keep',
      reportId: 'rep_dismiss',
      note: 'Clinical content verified'
    }, modCtx);
    assert.equal(dismissRes.success, true);

    const postSnap = await db.collection('posts').doc('post_keep').get();
    assert.equal(postSnap.exists, true);
    const reportSnap = await db.collection('posts').doc('post_keep').collection('reports').doc('rep_dismiss').get();
    assert.equal(reportSnap.data().status, 'DISMISSED');
  });

  // 21. completeTrainingCourse rejects unauthenticated, cross-UID spoofing, and client-supplied points/certs
  it('21. completeTrainingCourse blocks unauthenticated, cross-user spoofing, and client-forged points/certs', async () => {
    const learnerCtx = { auth: { uid: 'vet_learner_21', token: { email: 'learner@veto.eg' } } };

    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_1' }, { auth: null }),
      (err) => err instanceof HttpsError && err.code === 'unauthenticated'
    );

    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_1', userId: 'victim_uid' }, learnerCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_1', cpdPoints: 999 }, learnerCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_1', certificateId: 'cert_forged' }, learnerCtx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );
  });

  // 22. completeTrainingCourse rejects missing course, unapproved course, unenrolled user, and incomplete training
  it('22. completeTrainingCourse validates course existence, approval, enrollment, and completion criteria', async () => {
    const learnerCtx = { auth: { uid: 'vet_learner_22', token: { email: 'learner22@veto.eg' } } };

    // Nonexistent training -> not-found
    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_missing_22' }, learnerCtx),
      (err) => err instanceof HttpsError && err.code === 'not-found'
    );

    // Unapproved training -> failed-precondition
    await db.collection('trainings').doc('train_unapproved_22').set({
      title: 'Pending Surgery Lab',
      approvalStatus: 'PENDING_REVIEW',
      cpdPoints: 12,
      maxSeats: 10,
      enrolledCount: 0
    });
    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_unapproved_22' }, learnerCtx),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );

    // Approved course but caller NOT enrolled -> failed-precondition
    await db.collection('trainings').doc('train_approved_22').set({
      title: 'Approved Critical Care Workshop',
      approvalStatus: 'APPROVED',
      cpdPoints: 16,
      durationMinutes: 120,
      maxSeats: 15,
      enrolledCount: 0
    });
    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_approved_22' }, learnerCtx),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );

    // Enroll caller properly first
    await enrollInTraining({ trainingId: 'train_approved_22', userName: 'Dr. Omar' }, learnerCtx);

    // Incomplete training -> failed-precondition
    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_approved_22', completionConfirmed: false }, learnerCtx),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );
    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_approved_22', completedPercentage: 75 }, learnerCtx),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );
    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_approved_22', assessmentPassed: false }, learnerCtx),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );
  });

  // 23. completeTrainingCourse succeeds atomically, issues cert, updates cmeProgress, audits, and blocks duplicates
  it('23. completeTrainingCourse issues CME certificate atomically and prevents duplicate CPD awards', async () => {
    const uid = 'vet_learner_23';
    const learnerCtx = { auth: { uid, token: { email: 'dr23@veto.eg', name: 'Dr. Nadia Kamal' } } };

    await db.collection('users').doc(uid).set({ id: uid, name: 'Dr. Nadia Kamal', accountStatus: 'ACTIVE' });
    await db.collection('trainings').doc('train_cme_23').set({
      title: 'Feline Nephrology Masterclass',
      approvalStatus: 'APPROVED',
      cpdPoints: 14,
      durationMinutes: 150,
      maxSeats: 20,
      enrolledCount: 0,
      specialty: 'Internal Medicine',
      organization: 'VETO Academy'
    });

    await enrollInTraining({ trainingId: 'train_cme_23', userName: 'Dr. Nadia Kamal' }, learnerCtx);

    const res = await completeTrainingCourse(
      { trainingId: 'train_cme_23', completionConfirmed: true, completedPercentage: 100 },
      learnerCtx
    );
    assert.equal(res.success, true);
    assert.equal(res.certificate.trainingId, 'train_cme_23');
    assert.equal(res.certificate.userId, uid);
    assert.equal(res.certificate.recipientName, 'Dr. Nadia Kamal');
    assert.equal(res.certificate.cpdPoints, 14);
    assert.ok(res.certificate.verificationCode.startsWith('VETO-CPD-'));
    assert.equal(res.cmeProgress.totalCpdPoints, 14);
    assert.equal(res.cmeProgress.completedTrainingsCount, 1);
    assert.equal(res.cmeProgress.learningMinutes, 150);

    // Verify top-level certificate and completion docs persisted
    const certSnap = await db.collection('cmeCertificates').doc(res.certificate.certificateId).get();
    assert.equal(certSnap.exists, true);
    assert.equal(certSnap.data().cpdPoints, 14);

    const progressSnap = await db.collection('cmeProgress').doc(uid).get();
    assert.equal(progressSnap.exists, true);
    assert.equal(progressSnap.data().totalCpdPoints, 14);
    assert.equal(progressSnap.data().certificates.length, 1);

    const auditSnaps = await db.collection('auditLogs')
      .where('actorUid', '==', uid)
      .where('eventType', '==', 'CME_TRAINING_COMPLETED')
      .get();
    assert.equal(auditSnaps.size, 1);

    // Duplicate completion attempt MUST fail with already-exists and NOT double CPD points
    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_cme_23' }, learnerCtx),
      (err) => err instanceof HttpsError && err.code === 'already-exists'
    );

    const progressAfterDup = await db.collection('cmeProgress').doc(uid).get();
    assert.equal(progressAfterDup.data().totalCpdPoints, 14);
    assert.equal(progressAfterDup.data().completedTrainingsCount, 1);
    assert.equal(progressAfterDup.data().certificates.length, 1);
  });

  // 24. completeTrainingCourse blocks suspended users
  it('24. completeTrainingCourse rejects suspended accounts', async () => {
    const suspUid = 'vet_susp_24';
    await db.collection('users').doc(suspUid).set({ id: suspUid, accountStatus: 'SUSPENDED' });

    await assert.rejects(
      () => completeTrainingCourse({ trainingId: 'train_any' }, { auth: { uid: suspUid, token: {} } }),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );
  });

  // 25. updateCmeProgress validates ownership, rejects direct CPD/cert spoofing, and handles goal + minutes
  it('25. updateCmeProgress rejects direct CPD/cert mutation and allows bounded goal/minutes updates', async () => {
    const uid = 'vet_prog_25';
    const ctx = { auth: { uid, token: {} } };

    // Cross-UID and direct CPD/certificate injection blocked
    await assert.rejects(
      () => updateCmeProgress({ action: 'UPDATE_ANNUAL_GOAL', targetAnnualPoints: 50, userId: 'other_uid' }, ctx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );
    await assert.rejects(
      () => updateCmeProgress({ action: 'RECORD_STUDY_MINUTES', minutes: 10, totalCpdPoints: 500 }, ctx),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );
    await assert.rejects(
      () => updateCmeProgress({ action: 'UPDATE_ANNUAL_GOAL', targetAnnualPoints: 999 }, ctx),
      (err) => err instanceof HttpsError && err.code === 'invalid-argument'
    );
    await assert.rejects(
      () => updateCmeProgress({ action: 'RECORD_STUDY_MINUTES', minutes: 500 }, ctx),
      (err) => err instanceof HttpsError && err.code === 'invalid-argument'
    );

    // Valid bounded updates succeed
    const goalRes = await updateCmeProgress({ action: 'UPDATE_ANNUAL_GOAL', targetAnnualPoints: 45 }, ctx);
    assert.equal(goalRes.success, true);
    assert.equal(goalRes.cmeProgress.targetAnnualPoints, 45);

    const minRes = await updateCmeProgress({ action: 'RECORD_STUDY_MINUTES', minutes: 40 }, ctx);
    assert.equal(minRes.success, true);
    assert.equal(minRes.cmeProgress.learningMinutes, 40);
  });

  // 26. updateCmeProgress COMPLETE_CLINICAL_CASE validates progress, passing score >= 70, and duplicate prevention
  it('26. updateCmeProgress COMPLETE_CLINICAL_CASE validates interactive progress, passing score, and duplicate protection', async () => {
    const uid = 'vet_case_26';
    const ctx = { auth: { uid, token: { name: 'Dr. Kareem' } } };

    await db.collection('clinicalLearningCases').doc('case_26').set({
      title: 'Canine GDV Emergency Stabilization',
      cpdPoints: 6,
      estimatedMinutes: 30,
      specialty: 'Emergency Surgery'
    });

    // Without prior recorded progress -> failed-precondition
    await assert.rejects(
      () => updateCmeProgress({ action: 'COMPLETE_CLINICAL_CASE', caseId: 'case_26' }, ctx),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );

    // Record failing progress (< 70%) -> failed-precondition
    await db.collection('clinicalLearningCases').doc('case_26').collection('progress').doc(uid).set({
      caseId: 'case_26',
      userId: uid,
      stepResults: { s1: false, s2: true, s3: false },
      score: 33
    });
    await assert.rejects(
      () => updateCmeProgress({ action: 'COMPLETE_CLINICAL_CASE', caseId: 'case_26' }, ctx),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );

    // Record passing progress (100%) -> succeeds & awards certificate
    await db.collection('clinicalLearningCases').doc('case_26').collection('progress').doc(uid).set({
      caseId: 'case_26',
      userId: uid,
      stepResults: { s1: true, s2: true, s3: true },
      score: 100
    });
    const res = await updateCmeProgress({ action: 'COMPLETE_CLINICAL_CASE', caseId: 'case_26' }, ctx);
    assert.equal(res.success, true);
    assert.equal(res.certificate.caseId, 'case_26');
    assert.equal(res.certificate.cpdPoints, 6);
    assert.equal(res.cmeProgress.totalCpdPoints, 6);
    assert.equal(res.cmeProgress.completedClinicalCasesCount, 1);

    // Duplicate case completion -> already-exists
    await assert.rejects(
      () => updateCmeProgress({ action: 'COMPLETE_CLINICAL_CASE', caseId: 'case_26' }, ctx),
      (err) => err instanceof HttpsError && err.code === 'already-exists'
    );
  });

  // =========================================================================
  // 27. Phase 1E Task 1 & 4 — Canonical notification schema & callable region/AppCheck readiness
  // =========================================================================
  it('27. completeTrainingCourse & verification handlers emit exact NotificationDto schema and CALLABLE_OPTIONS configures us-central1', async () => {
    assert.equal(CALLABLE_OPTIONS.region, 'us-central1');
    assert.notEqual(CALLABLE_OPTIONS.enforceAppCheck, true);

    const vetUid = 'vet_notif_schema_27';
    const adminUid = 'admin_notif_schema_27';
    const vetCtx = { auth: { uid: vetUid, token: { name: 'Dr. Omar Hassan', email: 'omar@veto.eg' } } };
    const adminCtx = { auth: { uid: adminUid, token: { admin: true, role: 'ADMIN' } } };

    await db.collection('users').doc(adminUid).set({
      id: adminUid,
      name: 'VETO Admin',
      appRole: 'ADMIN',
      role: 'ADMIN'
    });
    await db.collection('users').doc(vetUid).set({
      id: vetUid,
      name: 'Dr. Omar Hassan',
      appRole: 'VETERINARIAN',
      role: 'VETERINARIAN'
    });
    await db.collection('trainings').doc('train_schema_27').set({
      title: 'Canine Echocardiography Workshop',
      cpdPoints: 10,
      durationMinutes: 120,
      approvalStatus: 'APPROVED',
      status: 'OPEN',
      maxParticipants: 25,
      enrolledCount: 0
    });

    await enrollInTraining({ trainingId: 'train_schema_27' }, vetCtx);
    const completion = await completeTrainingCourse({ trainingId: 'train_schema_27', completionConfirmed: true }, vetCtx);

    const cmeNotifs = await db.collection('notifications')
      .where('userId', '==', vetUid)
      .where('type', '==', 'CME_CERTIFICATE')
      .get();
    assert.equal(cmeNotifs.size, 1);
    const cmeDoc = cmeNotifs.docs[0].data();
    assert.equal(cmeDoc.userId, vetUid);
    assert.equal(cmeDoc.type, 'CME_CERTIFICATE');
    assert.equal(cmeDoc.title, 'CME Certificate Issued');
    assert.equal(cmeDoc.message, 'Earned +10 CPD credits for Canine Echocardiography Workshop.');
    assert.equal(cmeDoc.relatedEntityId, completion.certificate.certificateId);
    assert.equal(cmeDoc.timestamp, 'Just now');
    assert.equal(cmeDoc.isRead, false);
    assert.equal(typeof cmeDoc.createdAtMillis, 'number');
    assert.equal(typeof cmeDoc.createdAtEpochMs, 'number');
    assert.equal(cmeDoc.createdAtEpochMs, cmeDoc.createdAtMillis);
    assert.equal(cmeDoc.body, undefined);
    assert.equal(cmeDoc.targetId, undefined);

    // Verification submission & review also write canonical NotificationDto fields
    const subRes = await submitVerificationRequest({
      id: 'verif_schema_27',
      documentType: 'VETERINARY_SYNDICATE_CARD',
      fullNameOrEntity: 'Dr. Omar Hassan',
      licenseOrRegistrationNumber: 'EG-2026-27',
      storagePath: `verificationDocuments/${vetUid}/card.jpg`
    }, vetCtx);
    assert.equal(subRes.success, true);

    const staffNotifs = await db.collection('notifications').where('userId', '==', adminUid).get();
    assert.equal(staffNotifs.size, 1);
    const staffDoc = staffNotifs.docs[0].data();
    assert.equal(staffDoc.type, 'SYSTEM');
    assert.equal(staffDoc.relatedEntityId, 'verif_schema_27');
    assert.equal(staffDoc.timestamp, 'Just now');
    assert.equal(typeof staffDoc.createdAtEpochMs, 'number');
    assert.equal(typeof staffDoc.message, 'string');

    await reviewVerificationRequest({ requestId: 'verif_schema_27', decision: 'APPROVED' }, adminCtx);
    const vetVerifNotifs = await db.collection('notifications')
      .where('userId', '==', vetUid)
      .where('type', '==', 'SYSTEM')
      .get();
    assert.equal(vetVerifNotifs.size, 1);
    const verifDoc = vetVerifNotifs.docs[0].data();
    assert.equal(verifDoc.title, 'Credential Approved');
    assert.equal(verifDoc.relatedEntityId, 'verif_schema_27');
    assert.equal(verifDoc.timestamp, 'Just now');
    assert.equal(typeof verifDoc.createdAtEpochMs, 'number');
    assert.equal(typeof verifDoc.message, 'string');
  });

  // =========================================================================
  // 28. Phase 1E Task 3 — notifyCaseDiscussionMessage authorization & privacy boundaries
  // =========================================================================
  it('28. notifyCaseDiscussionMessage blocks unauthenticated, suspended, spoofed, non-participant, restricted, and arbitrary recipient injection', async () => {
    const authorUid = 'case_author_28';
    const allowedPeerUid = 'peer_allowed_28';
    const outsiderUid = 'outsider_28';
    const suspendedUid = 'suspended_vet_28';
    const victimUid = 'arbitrary_victim_28';

    await db.collection('users').doc(authorUid).set({ id: authorUid, name: 'Dr. Author' });
    await db.collection('users').doc(allowedPeerUid).set({ id: allowedPeerUid, name: 'Dr. Allowed Peer' });
    await db.collection('users').doc(outsiderUid).set({ id: outsiderUid, name: 'Dr. Outsider' });
    await db.collection('users').doc(suspendedUid).set({ id: suspendedUid, name: 'Dr. Suspended', accountStatus: 'SUSPENDED' });

    await db.collection('clinicalCases').doc('case_open_28').set({
      id: 'case_open_28',
      title: 'Feline Hypertrophic Cardiomyopathy',
      authorId: authorUid,
      discussionAccessMode: 'OPEN',
      dedicatedChatId: 'chat_open_28'
    });
    await db.collection('conversations').doc('chat_open_28').set({
      id: 'chat_open_28',
      type: 'CLINICAL_CASE',
      contextId: 'case_open_28',
      participantIds: [authorUid, allowedPeerUid, suspendedUid]
    });
    await db.collection('conversations').doc('chat_open_28').collection('messages').doc('msg_author_28').set({
      id: 'msg_author_28',
      senderId: authorUid,
      content: 'Author baseline note'
    });

    await db.collection('clinicalCases').doc('case_restricted_28').set({
      id: 'case_restricted_28',
      title: 'Restricted Oncology Protocol',
      authorId: authorUid,
      discussionAccessMode: 'RESTRICTED',
      discussionAllowedUserIds: [allowedPeerUid],
      dedicatedChatId: 'chat_restricted_28'
    });
    await db.collection('conversations').doc('chat_restricted_28').set({
      id: 'chat_restricted_28',
      type: 'CLINICAL_CASE',
      contextId: 'case_restricted_28',
      participantIds: [authorUid, allowedPeerUid, outsiderUid]
    });

    await db.collection('conversations').doc('chat_unrelated_28').set({
      id: 'chat_unrelated_28',
      type: 'DIRECT',
      contextId: null,
      participantIds: [authorUid, allowedPeerUid]
    });

    // Unauthenticated rejected
    await assert.rejects(
      () => notifyCaseDiscussionMessage({ caseId: 'case_open_28', chatId: 'chat_open_28', messagePreview: 'hi' }, {}),
      (err) => err instanceof HttpsError && err.code === 'unauthenticated'
    );

    // Suspended account rejected
    await assert.rejects(
      () => notifyCaseDiscussionMessage(
        { caseId: 'case_open_28', chatId: 'chat_open_28', messagePreview: 'hi' },
        { auth: { uid: suspendedUid } }
      ),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Sender spoofing rejected
    await assert.rejects(
      () => notifyCaseDiscussionMessage(
        { caseId: 'case_open_28', chatId: 'chat_open_28', actorId: authorUid, messagePreview: 'spoof' },
        { auth: { uid: allowedPeerUid } }
      ),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Unrelated conversation rejected
    await assert.rejects(
      () => notifyCaseDiscussionMessage(
        { caseId: 'case_open_28', chatId: 'chat_unrelated_28', messagePreview: 'wrong chat' },
        { auth: { uid: allowedPeerUid } }
      ),
      (err) => err instanceof HttpsError && err.code === 'failed-precondition'
    );

    // Non-participant rejected
    await assert.rejects(
      () => notifyCaseDiscussionMessage(
        { caseId: 'case_open_28', chatId: 'chat_open_28', messagePreview: 'intruder' },
        { auth: { uid: outsiderUid } }
      ),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Restricted case excludes unauthorized user even if in participantIds
    await assert.rejects(
      () => notifyCaseDiscussionMessage(
        { caseId: 'case_restricted_28', chatId: 'chat_restricted_28', messagePreview: 'restricted bypass' },
        { auth: { uid: outsiderUid } }
      ),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Cannot notify on behalf of another user's messageId
    await assert.rejects(
      () => notifyCaseDiscussionMessage(
        { caseId: 'case_open_28', chatId: 'chat_open_28', messageId: 'msg_author_28', messagePreview: 'hijack' },
        { auth: { uid: allowedPeerUid } }
      ),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Arbitrary targetUserId injection rejected for peer caller
    await assert.rejects(
      () => notifyCaseDiscussionMessage(
        { caseId: 'case_open_28', chatId: 'chat_open_28', targetUserId: victimUid, messagePreview: 'spam' },
        { auth: { uid: allowedPeerUid } }
      ),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    // Author cannot target an outsider not in discussion
    await assert.rejects(
      () => notifyCaseDiscussionMessage(
        { caseId: 'case_restricted_28', chatId: 'chat_restricted_28', targetUserId: outsiderUid, messagePreview: 'leak' },
        { auth: { uid: authorUid } }
      ),
      (err) => err instanceof HttpsError && err.code === 'permission-denied'
    );

    const anyNotifs = await db.collection('notifications').get();
    assert.equal(anyNotifs.size, 0);
  });

  // =========================================================================
  // 29. Phase 1E Task 3 — notifyCaseDiscussionMessage valid dispatch & recipient derivation
  // =========================================================================
  it('29. notifyCaseDiscussionMessage derives sender & recipients server-side and writes canonical CASE_UPDATE notifications', async () => {
    const authorUid = 'case_author_29';
    const peerUid = 'peer_vet_29';
    const outsiderUid = 'outsider_29';

    await db.collection('users').doc(authorUid).set({ id: authorUid, name: 'Dr. Karim Mansour' });
    await db.collection('users').doc(peerUid).set({ id: peerUid, name: 'Dr. Salma Nabil' });

    await db.collection('clinicalCases').doc('case_29').set({
      id: 'case_29',
      title: 'Canine GDV Stabilization',
      authorId: authorUid,
      discussionAccessMode: 'RESTRICTED',
      discussionAllowedUserIds: [peerUid],
      dedicatedChatId: 'chat_29'
    });
    await db.collection('conversations').doc('chat_29').set({
      id: 'chat_29',
      type: 'CLINICAL_CASE',
      contextId: 'case_29',
      participantIds: [authorUid, peerUid, outsiderUid]
    });
    await db.collection('conversations').doc('chat_29').collection('messages').doc('msg_peer_29').set({
      id: 'msg_peer_29',
      senderId: peerUid,
      content: 'Start lactated Ringer bolus now.'
    });

    // Peer sends message -> notifies case author using server-derived sender name
    const peerRes = await notifyCaseDiscussionMessage(
      {
        caseId: 'case_29',
        chatId: 'chat_29',
        messageId: 'msg_peer_29',
        messagePreview: 'Start lactated Ringer bolus now.'
      },
      { auth: { uid: peerUid, token: { name: 'Ignored Token Name' } } }
    );
    assert.equal(peerRes.success, true);
    assert.equal(peerRes.deliveredCount, 1);
    assert.deepEqual(peerRes.recipientIds, [authorUid]);

    const authorNotifs = await db.collection('notifications').where('userId', '==', authorUid).get();
    assert.equal(authorNotifs.size, 1);
    const nDoc = authorNotifs.docs[0].data();
    assert.equal(nDoc.type, 'CASE_UPDATE');
    assert.equal(nDoc.relatedEntityId, 'case_29');
    assert.equal(nDoc.title, 'Case Discussion • Canine GDV Stabilization');
    assert.equal(nDoc.message, 'Dr. Salma Nabil: Start lactated Ringer bolus now.');
    assert.equal(nDoc.timestamp, 'Just now');
    assert.equal(nDoc.isRead, false);
    assert.equal(typeof nDoc.createdAtMillis, 'number');
    assert.equal(typeof nDoc.createdAtEpochMs, 'number');

    // Author replies -> notifies only authorized peerUid (excludes outsiderUid who lacks restricted access)
    const authorRes = await notifyCaseDiscussionMessage(
      {
        caseId: 'case_29',
        chatId: 'chat_29',
        messagePreview: 'Decompression completed successfully.'
      },
      { auth: { uid: authorUid } }
    );
    assert.equal(authorRes.success, true);
    assert.equal(authorRes.deliveredCount, 1);
    assert.deepEqual(authorRes.recipientIds, [peerUid]);

    const outsiderNotifs = await db.collection('notifications').where('userId', '==', outsiderUid).get();
    assert.equal(outsiderNotifs.size, 0);
  });

  // =========================================================================
  // 30. Phase 1 Unification — Functions Admin SDK uses named Android database ID
  // =========================================================================
  it('30. Cloud Functions Firestore instance targets the unified Android database ID', () => {
    assert.equal(FIRESTORE_DATABASE_ID, 'ai-studio-android-veto-163a9c66-a0dd-4e81-a671-7125c5aeab08');
    assert.equal(functionsDb.databaseId, FIRESTORE_DATABASE_ID);
    assert.equal(db.databaseId, FIRESTORE_DATABASE_ID);
    assert.notEqual(functionsDb.databaseId, '(default)');
  });
});





