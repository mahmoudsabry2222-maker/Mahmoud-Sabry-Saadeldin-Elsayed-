#!/usr/bin/env node

/**
 * VETO SECURE OWNER ACCOUNT PROVISIONING SCRIPT
 *
 * SECURITY INVARIANTS:
 * - Never embeds passwords, API keys, or service account secrets.
 * - Never auto-creates credentials or allows client endpoints to claim OWNER.
 * - Operates strictly against an EXISTING Firebase Auth account (--uid or --email).
 * - Assigns server-verified Custom Claims `{ owner: true, admin: true, role: 'OWNER', verified: true }`.
 * - Synchronizes `/users/{uid}` profile (`appRole: 'OWNER'`, `accountStatus: 'ACTIVE'`)
 *   and writes an immutable `OWNER_PROVISIONED` audit record.
 *
 * Usage (with Google Cloud ADC or GOOGLE_APPLICATION_CREDENTIALS):
 *   node scripts/provision-owner.mjs --uid <FIREBASE_UID>
 *   node scripts/provision-owner.mjs --email <OWNER_EMAIL>
 */

import { FieldValue } from 'firebase-admin/firestore';
import { getVetoAdminServices } from './admin-firebase.mjs';

function parseArgs(argv) {
  let uid = '';
  let email = '';
  for (let i = 0; i < argv.length; i++) {
    if (argv[i] === '--uid' && argv[i + 1]) {
      uid = argv[i + 1].trim();
      i++;
    } else if (argv[i] === '--email' && argv[i + 1]) {
      email = argv[i + 1].trim();
      i++;
    }
  }
  return { uid, email };
}

const { uid: argUid, email: argEmail } = parseArgs(process.argv.slice(2));

if (!argUid && !argEmail) {
  console.error('ERROR: You must specify an existing Firebase Auth account via --uid <UID> or --email <EMAIL>.');
  console.error('Usage:');
  console.error('  node scripts/provision-owner.mjs --uid <FIREBASE_UID>');
  console.error('  node scripts/provision-owner.mjs --email <OWNER_EMAIL>');
  process.exit(1);
}

async function provisionOwner() {
  const { auth, db, projectId, databaseId } = getVetoAdminServices();
  try {
    console.log(`[OWNER PROVISION] Target Firebase project: ${projectId}`);
    console.log(`[OWNER PROVISION] Target Firestore database: ${databaseId}`);
    const userRecord = argUid
      ? await auth.getUser(argUid)
      : await auth.getUserByEmail(argEmail);

    const targetUid = userRecord.uid;
    console.log(`[OWNER PROVISION] Located existing Firebase Auth user: uid=${targetUid}, email=${userRecord.email || '(none)'}`);

    const ownerClaims = {
      ...(userRecord.customClaims || {}),
      owner: true,
      admin: true,
      moderator: true,
      role: 'OWNER',
      verified: true,
      suspended: false
    };

    await auth.setCustomUserClaims(targetUid, ownerClaims);
    console.log('[OWNER PROVISION] Assigned Firebase Auth custom claims:', ownerClaims);

    const now = Date.now();
    await db.collection('users').doc(targetUid).set({
      id: targetUid,
      email: userRecord.email || '',
      appRole: 'OWNER',
      role: 'OWNER',
      accountStatus: 'ACTIVE',
      suspensionReason: null,
      appointedByUid: 'PERMANENT_OWNER',
      appointedByEmail: userRecord.email || '',
      appointedAtMillis: now,
      staffStatus: 'ACTIVE',
      verified: true,
      isVerified: true,
      verificationStatus: 'VERIFIED',
      documentVerificationStatus: 'APPROVED'
    }, { merge: true });
    console.log(`[OWNER PROVISION] Synchronized /users/${targetUid} profile with appRole=OWNER.`);

    const previousRole = String(userRecord.customClaims?.role || 'NONE');
    const auditId = `audit_owner_provision_${now}_${targetUid.slice(0, 6)}`;
    await db.collection('auditLogs').doc(auditId).set({
      id: auditId,
      eventType: 'OWNER_PROVISIONED',
      actorId: 'CLI_ADMIN_SDK',
      actorUid: 'CLI_ADMIN_SDK',
      targetEntityId: targetUid,
      targetUid,
      action: 'PROVISION_PERMANENT_OWNER',
      previousRole,
      newRole: 'OWNER',
      result: 'SUCCESS',
      timestamp: FieldValue.serverTimestamp(),
      metadata: {
        email: userRecord.email || '',
        method: argUid ? 'CLI_UID' : 'CLI_EMAIL'
      }
    });

    console.log(`[OWNER PROVISION] SUCCESS: User '${targetUid}' is now provisioned as VETO Owner.`);
    console.log('[NOTE] Ask the Owner user to sign out and sign back in (or call getIdToken(true)) to refresh custom claims.');
  } catch (err) {
    console.error('[OWNER PROVISION ERROR]:', err.message || err);
    process.exit(1);
  }
}

provisionOwner();
