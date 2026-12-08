import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import * as badgeGov from './badge-governance.mjs';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const REPO_ROOT = path.resolve(__dirname, '..');

describe('VETO Phase 5 Extension — Professional Badge Governance & Security Rules', () => {
  it('1. Enforces strict separation between ordinary ADMIN, Badge Reviewer, Distinguished Committee, and OWNER', () => {
    const plainAdmin = { admin: true, role: 'ADMIN' };
    const badgeReviewer = { badgeReviewer: true };
    const distinguishedCommittee = { distinguishedCommittee: true };
    const owner = { owner: true, role: 'OWNER' };
    const suspendedReviewer = { badgeReviewer: true, suspended: true };

    assert.equal(badgeGov.hasSeparatedBadgeAuthority(plainAdmin, 'VERIFIED_VETERINARIAN'), false);
    assert.equal(badgeGov.hasSeparatedBadgeAuthority(plainAdmin, 'UNIVERSITY_FACULTY'), false);
    assert.equal(badgeGov.hasSeparatedBadgeAuthority(plainAdmin, 'VERIFIED_SPECIALIST'), false);
    assert.equal(badgeGov.hasSeparatedBadgeAuthority(plainAdmin, 'DISTINGUISHED_PROFESSIONAL'), false);

    assert.equal(badgeGov.hasSeparatedBadgeAuthority(badgeReviewer, 'UNIVERSITY_FACULTY'), true);
    assert.equal(badgeGov.hasSeparatedBadgeAuthority(badgeReviewer, 'VERIFIED_SPECIALIST'), true);
    assert.equal(badgeGov.hasSeparatedBadgeAuthority(badgeReviewer, 'DISTINGUISHED_PROFESSIONAL'), false);

    assert.equal(badgeGov.hasSeparatedBadgeAuthority(distinguishedCommittee, 'DISTINGUISHED_PROFESSIONAL'), true);
    assert.equal(badgeGov.hasSeparatedBadgeAuthority(distinguishedCommittee, 'UNIVERSITY_FACULTY'), false);
    assert.equal(badgeGov.hasSeparatedBadgeAuthority(distinguishedCommittee, 'VERIFIED_SPECIALIST'), false);

    assert.equal(badgeGov.hasSeparatedBadgeAuthority(owner, 'UNIVERSITY_FACULTY'), true);
    assert.equal(badgeGov.hasSeparatedBadgeAuthority(owner, 'DISTINGUISHED_PROFESSIONAL'), true);
    assert.equal(badgeGov.hasSeparatedBadgeAuthority(suspendedReviewer, 'UNIVERSITY_FACULTY'), false);
  });

  it('2. Blocks client self-approval, fabricated uploads, overbroad specialties, and invalid storage paths', () => {
    // Submission always forces status = PENDING even if client supplies anything else
    const submitted = badgeGov.validateBadgeSubmission(
      {
        badgeType: 'UNIVERSITY_FACULTY',
        declaredInstitution: 'Cairo University',
        declaredFaculty: 'Faculty of Veterinary Medicine',
        privateStoragePath: 'badgeEvidence/usr_1/app_1/staff_card.jpg',
        aiPreCheckStatus: 'APPROVED'
      },
      'usr_1'
    );
    assert.equal(submitted.status, 'PENDING');
    // AI hallucinated APPROVED must be clamped strictly to NEEDS_RESUBMISSION or PENDING (never APPROVED)
    assert.notEqual(submitted.aiPreCheckStatus, 'APPROVED');

    // Tampered image fails screening
    assert.throws(
      () =>
        badgeGov.validateBadgeSubmission(
          {
            badgeType: 'UNIVERSITY_FACULTY',
            declaredInstitution: 'Cairo University',
            isSuspectedFabricated: true
          },
          'usr_1'
        ),
      /anti-tamper/i
    );

    // Overbroad specialty blocked
    assert.throws(
      () =>
        badgeGov.validateBadgeSubmission(
          {
            badgeType: 'VERIFIED_SPECIALIST',
            declaredSpecialty: 'all veterinary medicine'
          },
          'usr_1'
        ),
      /Overbroad/i
    );

    // Cross-user private storage path blocked
    assert.throws(
      () =>
        badgeGov.validateBadgeSubmission(
          {
            badgeType: 'UNIVERSITY_FACULTY',
            declaredInstitution: 'Giza University',
            privateStoragePath: 'badgeEvidence/other_user/app_1/card.jpg'
          },
          'usr_1'
        ),
      /authenticated submitting user/i
    );
  });

  it('3. Enforces anti-self-approval, mandatory reasons, optimistic concurrency, and field overrides on lifecycle transitions', () => {
    const app = {
      id: 'app_fac_1',
      targetUid: 'usr_target',
      applicantUid: 'usr_target',
      nominatorUid: null,
      badgeType: 'UNIVERSITY_FACULTY',
      status: 'PENDING',
      declaredInstitution: 'Alexandria University',
      aiExtractedDepartment: 'Surgery',
      reviewVersion: 1
    };

    // Self-approval attempt blocked & flagged for audit
    assert.throws(
      () =>
        badgeGov.validateBadgeLifecycleTransition({
          actorUid: 'usr_target',
          actorClaims: { badgeReviewer: true, owner: true },
          application: app,
          operation: 'APPROVE'
        }),
      (err) => err.code === 'failed-precondition' && err.auditBlocked === true
    );

    // Peer nominator cannot approve their own Distinguished nomination
    const nominationApp = {
      id: 'app_dist_1',
      targetUid: 'usr_target',
      applicantUid: 'usr_nom',
      nominatorUid: 'usr_nom',
      badgeType: 'DISTINGUISHED_PROFESSIONAL',
      status: 'PENDING',
      nominationRationale: 'Outstanding scientific leadership',
      reviewVersion: 1
    };
    assert.throws(
      () =>
        badgeGov.validateBadgeLifecycleTransition({
          actorUid: 'usr_nom',
          actorClaims: { distinguishedCommittee: true },
          application: nominationApp,
          operation: 'APPROVE'
        }),
      (err) => err.code === 'failed-precondition' && err.auditBlocked === true
    );

    // Mandatory reason required for REJECT / REVOKE / SUSPEND / REQUEST_MORE_EVIDENCE
    for (const op of ['REJECT', 'REQUEST_MORE_EVIDENCE', 'SUSPEND', 'EXPIRE', 'REVOKE', 'REQUEST_REVERIFICATION']) {
      assert.throws(
        () =>
          badgeGov.validateBadgeLifecycleTransition({
            actorUid: 'usr_reviewer',
            actorClaims: { badgeReviewer: true },
            application: app,
            operation: op,
            reason: '   '
          }),
        /mandatory/i
      );
    }

    // Stale expectedReviewVersion throws concurrent conflict
    assert.throws(
      () =>
        badgeGov.validateBadgeLifecycleTransition({
          actorUid: 'usr_reviewer',
          actorClaims: { badgeReviewer: true },
          application: { ...app, reviewVersion: 2 },
          operation: 'APPROVE',
          expectedReviewVersion: 1
        }),
      /Concurrent review conflict/i
    );

    // Valid approval with overrides populates bilingual titles and metadata cleanly
    const res = badgeGov.validateBadgeLifecycleTransition({
      actorUid: 'usr_reviewer',
      actorClaims: { badgeReviewer: true },
      application: app,
      operation: 'APPROVE',
      overrides: {
        faculty: 'Faculty of Veterinary Medicine',
        academicPosition: 'Professor'
      },
      expectedReviewVersion: 1,
      nowMillis: 1750000000000
    });
    assert.equal(res.nextStatus, 'ACTIVE');
    assert.equal(res.updatedBadge.publicTitleEn, 'University Faculty');
    assert.equal(res.updatedBadge.publicTitleAr, 'هيئة تدريس جامعية');
    assert.equal(res.updatedBadge.faculty, 'Faculty of Veterinary Medicine');
    assert.equal(res.updatedBadge.academicPosition, 'Professor');
    assert.equal(res.updatedBadge.reviewerUid, 'usr_reviewer');
  });

  it('4. Strips private evidence fields and hides expired/suspended badges in public projections', () => {
    const now = 2_000_000_000;
    const rawBadges = [
      {
        badgeId: 'b_spec',
        type: 'VERIFIED_SPECIALIST',
        status: 'ACTIVE',
        issuingAuthorityOrInstitution: 'ECVS',
        verifiedSpecialty: 'Small Animal Surgery',
        reviewerUid: 'usr_rev',
        privateStoragePath: 'badgeEvidence/secret.jpg',
        internalReviewerNotes: 'Confident match'
      },
      {
        badgeId: 'b_expired',
        type: 'UNIVERSITY_FACULTY',
        status: 'ACTIVE',
        expiresAtMillis: now - 1000
      },
      {
        badgeId: 'b_revoked',
        type: 'VERIFIED_VETERINARIAN',
        status: 'REVOKED'
      }
    ];

    const profile = badgeGov.buildPublicBadgeProfile({
      uid: 'usr_1',
      userData: { name: 'Dr. Ali', verificationStatus: 'VERIFIED' },
      badges: rawBadges,
      nowMillis: now
    });

    assert.equal(profile.badges.length, 1);
    assert.equal(profile.badges[0].badgeId, 'b_spec');
    assert.deepEqual(profile.verifiedSpecialties, ['Small Animal Surgery']);
    assert.equal(badgeGov.containsForbiddenPublicKeys(profile), false);
    assert.equal(
      badgeGov.containsForbiddenPublicKeys({ nested: { evidenceSha256: 'abc' } }),
      true
    );
  });

  it('5. Verifies firestore.rules and storage.rules enforce badge governance isolation', () => {
    const firestoreRules = fs.readFileSync(path.join(REPO_ROOT, 'firestore.rules'), 'utf8');
    const storageRules = fs.readFileSync(path.join(REPO_ROOT, 'storage.rules'), 'utf8');

    assert.match(firestoreRules, /function isBadgeReviewer\s*\(/);
    assert.match(firestoreRules, /function isDistinguishedCommittee\s*\(/);
    assert.match(firestoreRules, /match \/publicBadgeProfiles\/\{userId\}[\s\S]*allow write:\s*if false;/);
    assert.match(firestoreRules, /match \/badgeApplications\/\{appId\}[\s\S]*allow update, delete:\s*if false;/);
    assert.match(firestoreRules, /match \/privateBadgeEvidence\/\{evidenceId\}[\s\S]*allow write:\s*if false;/);
    assert.match(firestoreRules, /match \/badgeAuditLogs\/\{logId\}[\s\S]*allow write:\s*if false;/);

    assert.match(storageRules, /function isBadgeAuthority\s*\(/);
    assert.match(storageRules, /match \/badgeEvidence\/\{userId\}\/\{applicationId\}\/\{fileName\}/);
  });
});
