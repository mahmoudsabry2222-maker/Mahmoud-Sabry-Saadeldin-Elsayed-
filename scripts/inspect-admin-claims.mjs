#!/usr/bin/env node

/**
 * VETO READ-ONLY USER & CUSTOM CLAIMS AUDIT SCRIPT (MIGRATION HELPER)
 *
 * Inspects existing Firebase Authentication custom claims and Firestore `/users` documents
 * prior to Owner provisioning or staff claim migration.
 *
 * SAFETY INVARIANTS:
 * - Strictly READ-ONLY: NEVER mutates custom claims, NEVER promotes anyone to OWNER/ADMIN/MODERATOR,
 *   and NEVER deletes users or credentials.
 * - Flags any mismatches between Firestore `appRole`/`role` and Auth Custom Claims so the
 *   permanent OWNER can manually review and decide which accounts receive delegated roles.
 *
 * Usage (with Google Cloud ADC or GOOGLE_APPLICATION_CREDENTIALS):
 *   node scripts/inspect-admin-claims.mjs
 */

import { getVetoAdminServices } from './admin-firebase.mjs';

async function inspectExistingUsersAndClaims() {
  const { auth, db, projectId, databaseId } = getVetoAdminServices();
  console.log(`Target Firebase project: ${projectId}`);
  console.log(`Target Firestore database: ${databaseId}`);

  const authUsers = [];
  let nextPageToken;
  do {
    const page = await auth.listUsers(1000, nextPageToken);
    authUsers.push(...page.users);
    nextPageToken = page.pageToken;
  } while (nextPageToken);

  const firestoreUsersSnap = await db.collection('users').get();
  const firestoreMap = new Map();
  firestoreUsersSnap.docs.forEach((d) => firestoreMap.set(d.id, d.data()));

  console.log(`\n=== VETO Existing Auth & Firestore Claims Audit ===`);
  console.log(`Total Firebase Auth users: ${authUsers.length}`);
  console.log(`Total Firestore /users docs: ${firestoreMap.size}\n`);

  const report = [];
  for (const u of authUsers) {
    const claims = u.customClaims || {};
    const fsData = firestoreMap.get(u.uid) || {};
    const fsRole = fsData.appRole || fsData.role || 'UNSET';
    const hasPrivilegedClaim = Boolean(
      claims.owner || claims.admin || claims.moderator ||
      ['OWNER', 'ADMIN', 'MODERATOR', 'SPECIALIST', 'TRAINER'].includes(claims.role)
    );
    const hasPrivilegedDoc = ['OWNER', 'ADMIN', 'MODERATOR', 'SPECIALIST', 'TRAINER'].includes(fsRole);

    if (hasPrivilegedClaim || hasPrivilegedDoc) {
      report.push({
        uid: u.uid,
        email: u.email || '(no-email)',
        disabled: u.disabled,
        authClaims: claims,
        firestoreAppRole: fsRole,
        verifiedClaim: Boolean(claims.verified),
        mismatch: (claims.role || null) !== fsRole
      });
    }
  }

  if (report.length === 0) {
    console.log('No privileged custom claims or elevated Firestore roles currently exist.');
  } else {
    console.log(`Found ${report.length} account(s) with elevated claims or Firestore roles:`);
    for (const entry of report) {
      console.log(JSON.stringify(entry));
    }
  }
  console.log('\nAudit complete. No records were modified.\n');
}

inspectExistingUsersAndClaims().catch((err) => {
  console.error('[AUDIT ERROR]:', err.message || err);
  process.exit(1);
});
