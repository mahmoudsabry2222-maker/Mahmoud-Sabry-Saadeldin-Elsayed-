#!/usr/bin/env node

/**
 * VETO SECURE INITIAL ADMINISTRATOR BOOTSTRAP SCRIPT
 *
 * SAFETY INVARIANT:
 * Client HTTP endpoints must NEVER allow arbitrary users to claim the first administrator role.
 * An open public bootstrap endpoint exposes a critical race condition.
 *
 * This script MUST be run exclusively from a secure administrative CLI environment
 * with Google Cloud Application Default Credentials or service account credentials.
 *
 * Usage:
 *   node scripts/set-initial-admin.mjs <TARGET_FIREBASE_UID>
 *
 * Example:
 *   GOOGLE_APPLICATION_CREDENTIALS=/path/to/sa.json node scripts/set-initial-admin.mjs usr_veto_head_dean
 */

import { FieldValue } from 'firebase-admin/firestore';
import { getVetoAdminServices } from './admin-firebase.mjs';

const targetUid = process.argv[2];

if (!targetUid || targetUid.trim().length === 0) {
  console.error('ERROR: Missing target UID.');
  console.error('Usage: node scripts/set-initial-admin.mjs <TARGET_FIREBASE_UID>');
  process.exit(1);
}

async function bootstrapInitialAdmin(uid) {
  const { auth, db, projectId, databaseId } = getVetoAdminServices();
  try {
    console.log(`[BOOTSTRAP] Target Firebase project: ${projectId}`);
    console.log(`[BOOTSTRAP] Target Firestore database: ${databaseId}`);
    console.log(`[BOOTSTRAP] Fetching user record for UID: ${uid}...`);
    const userRecord = await auth.getUser(uid);
    console.log(`[BOOTSTRAP] Found user: ${userRecord.email || userRecord.uid}`);

    const existingClaims = userRecord.customClaims || {};
    if (existingClaims.owner === true || existingClaims.role === 'OWNER') {
      console.error('[BOOTSTRAP BLOCKED]: Target user is the permanent OWNER and cannot be overwritten as ADMIN.');
      process.exit(1);
    }

    const previousRole = String(existingClaims.role || 'VETERINARIAN');
    // Assign delegated ADMIN claims only (never OWNER)
    const claims = {
      ...existingClaims,
      role: 'ADMIN',
      verified: true,
      owner: false,
      admin: true,
      moderator: false
    };

    console.log(`[BOOTSTRAP] Minting delegated ADMIN custom claims:`, claims);
    await auth.setCustomUserClaims(uid, claims);

    const now = Date.now();
    await db.collection('users').doc(uid).set({
      id: uid,
      appRole: 'ADMIN',
      role: 'ADMIN',
      appointedByUid: 'CLI_ADMIN_CONSOLE',
      appointedAtMillis: now,
      staffStatus: 'ACTIVE'
    }, { merge: true });

    // Record authoritative bootstrap audit event
    const auditId = `audit_bootstrap_${now}_${uid.slice(0, 6)}`;
    await db.collection('auditLogs').doc(auditId).set({
      id: auditId,
      eventType: 'INITIAL_ADMIN_BOOTSTRAPPED',
      actorId: 'CLI_ADMIN_CONSOLE',
      actorUid: 'CLI_ADMIN_CONSOLE',
      targetEntityId: uid,
      targetUid: uid,
      action: 'BOOTSTRAP_ADMIN',
      previousRole,
      newRole: 'ADMIN',
      result: 'SUCCESS',
      timestamp: FieldValue.serverTimestamp(),
      metadata: {
        bootstrappedUid: uid,
        email: userRecord.email || 'unknown',
        method: 'ADMIN_SDK_CLI'
      }
    });

    console.log(`[BOOTSTRAP] SUCCESS: UID '${uid}' is now configured as VETO Administrator.`);
    console.log(`[NOTE] The client must force token refresh (e.g. user.getIdToken(true)) for claims to take effect.`);
  } catch (err) {
    console.error(`[BOOTSTRAP ERROR]:`, err.message);
    process.exit(1);
  }
}

bootstrapInitialAdmin(targetUid.trim());
