import { getApps, initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore } from 'firebase-admin/firestore';
import { FIREBASE_PROJECT_ID, FIRESTORE_DATABASE_ID } from '../functions/firestore-config.mjs';

export { FIREBASE_PROJECT_ID, FIRESTORE_DATABASE_ID };

/**
 * Initializes Firebase Admin Auth and Firestore strictly bound to VETO's named
 * Firestore database (`FIRESTORE_DATABASE_ID`) so administrative scripts never
 * accidentally read or write the `(default)` database.
 */
export function getVetoAdminServices({
  projectId = FIREBASE_PROJECT_ID,
  databaseId = FIRESTORE_DATABASE_ID
} = {}) {
  const normalizedProjectId = typeof projectId === 'string' ? projectId.trim() : '';
  const normalizedDatabaseId = typeof databaseId === 'string' ? databaseId.trim() : '';

  if (!normalizedProjectId) {
    throw new Error('Firebase projectId is required to initialize VETO Admin services.');
  }
  if (!normalizedDatabaseId || normalizedDatabaseId === '(default)') {
    throw new Error(
      `Refusing to initialize VETO Admin Firestore against '${normalizedDatabaseId || '(empty)'}'; ` +
      `explicit named database '${FIRESTORE_DATABASE_ID}' is required.`
    );
  }

  const app = getApps().length ? getApps()[0] : initializeApp({ projectId: normalizedProjectId });
  const auth = getAuth(app);
  const db = getFirestore(app, normalizedDatabaseId);

  return {
    app,
    auth,
    db,
    projectId: normalizedProjectId,
    databaseId: normalizedDatabaseId
  };
}
