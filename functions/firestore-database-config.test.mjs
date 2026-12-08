import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import * as functionsModule from './index.mjs';
import * as firestoreConfig from './firestore-config.mjs';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const REPO_ROOT = path.resolve(__dirname, '..');
const EXPECTED_PROJECT_ID = 'veto-c2548';
const EXPECTED_DATABASE_ID = 'ai-studio-android-veto-163a9c66-a0dd-4e81-a671-7125c5aeab08';

const EXPECTED_CALLABLE_EXPORTS = [
  'enrollInTraining',
  'completeTrainingCourse',
  'updateCmeProgress',
  'setReviewerRole',
  'revokeReviewerRole',
  'submitVerificationRequest',
  'reviewVerificationRequest',
  'manageUserAccount',
  'moderateCommunityContent',
  'updateAdminSettings',
  'notifyCaseDiscussionMessage',
  'submitBadgeApplication',
  'reviewBadgeApplication',
  'manageBadgeGovernanceRole'
];

function collectJsFiles(dir) {
  const results = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (entry.name === 'node_modules') continue;
    const fullPath = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...collectJsFiles(fullPath));
    } else if (
      (entry.name.endsWith('.mjs') || entry.name.endsWith('.js')) &&
      !entry.name.endsWith('.test.mjs') &&
      !entry.name.endsWith('.test.js')
    ) {
      results.push(fullPath);
    }
  }
  return results;
}

describe('VETO Cloud Functions & Repo-Wide Firestore Database Unification', () => {
  it('1. Shared firestore-config.mjs matches Android firebase_applet_config.xml and .firebaserc', () => {
    assert.equal(firestoreConfig.FIREBASE_PROJECT_ID, EXPECTED_PROJECT_ID);
    assert.equal(firestoreConfig.FIRESTORE_DATABASE_ID, EXPECTED_DATABASE_ID);
    assert.equal(functionsModule.FIRESTORE_DATABASE_ID, firestoreConfig.FIRESTORE_DATABASE_ID);

    const xmlPath = path.join(
      REPO_ROOT,
      'app',
      'src',
      'main',
      'res',
      'values',
      'firebase_applet_config.xml'
    );
    const xmlContent = fs.readFileSync(xmlPath, 'utf8');
    const match = xmlContent.match(
      /<string\s+name="firestore_database_id"[^>]*>([^<]+)<\/string>/
    );
    assert(match, 'Android firebase_applet_config.xml must declare firestore_database_id');
    assert.equal(
      firestoreConfig.FIRESTORE_DATABASE_ID,
      match[1].trim(),
      'Shared FIRESTORE_DATABASE_ID must exactly match Android firestore_database_id'
    );

    const firebaserc = JSON.parse(
      fs.readFileSync(path.join(REPO_ROOT, '.firebaserc'), 'utf8')
    );
    assert.equal(firebaserc.projects?.default, firestoreConfig.FIREBASE_PROJECT_ID);
  });

  it('2. Admin SDK Firestore instance targets the named database and never (default)', () => {
    assert.ok(functionsModule.db, 'db export must be defined');
    assert.equal(functionsModule.db.databaseId, EXPECTED_DATABASE_ID);
    assert.equal(functionsModule.db._settings?.databaseId, EXPECTED_DATABASE_ID);
    assert.notEqual(functionsModule.db.databaseId, '(default)');
  });

  it('3. No unintended default-database Firestore initializations remain in functions/ or scripts/', () => {
    const functionsFiles = collectJsFiles(__dirname);
    const scriptsFiles = collectJsFiles(path.join(REPO_ROOT, 'scripts'));
    const allFiles = [...functionsFiles, ...scriptsFiles];
    assert(functionsFiles.length >= 2, 'Expected functions/index.mjs and functions/firestore-config.mjs');
    assert(scriptsFiles.length >= 4, 'Expected admin-firebase.mjs and administrative CLI scripts');

    for (const filePath of allFiles) {
      const source = fs.readFileSync(filePath, 'utf8');
      const relPath = path.relative(REPO_ROOT, filePath);

      assert.equal(
        /\bgetFirestore\s*\(\s*\)/.test(source),
        false,
        `${relPath} must not call parameterless getFirestore()`
      );
      assert.equal(
        /\bgetFirestore\s*\(\s*[A-Za-z_$][\w$]*\s*\)/.test(source),
        false,
        `${relPath} must never call single-argument getFirestore(app) targeting (default)`
      );
      assert.equal(
        /\.firestore\s*\(\s*\)/.test(source),
        false,
        `${relPath} must not call legacy admin.firestore()`
      );
      assert.equal(
        /\binitializeFirestore\s*\(/.test(source),
        false,
        `${relPath} must not initialize a separate Firestore instance`
      );
    }

    const indexSource = fs.readFileSync(path.join(__dirname, 'index.mjs'), 'utf8');
    const getFirestoreMatches = indexSource.match(/\bgetFirestore\s*\(/g) ?? [];
    assert.equal(
      getFirestoreMatches.length,
      1,
      'functions/index.mjs must have exactly one unified getFirestore(app, FIRESTORE_DATABASE_ID) initialization'
    );
    assert.equal(
      indexSource.includes(EXPECTED_DATABASE_ID),
      false,
      'functions/index.mjs should import FIRESTORE_DATABASE_ID from ./firestore-config.mjs without duplicating the literal'
    );
  });

  it('4. Discovers exactly the 11 intended deployable onCall endpoints in us-central1', () => {
    assert.equal(functionsModule.CALLABLE_OPTIONS.region, 'us-central1');

    // Matches firebase-functions runtime loader predicate: deployable triggers are functions with an object __endpoint
    const deployableExports = Object.entries(functionsModule)
      .filter(([, value]) => typeof value === 'function' && value.__endpoint && typeof value.__endpoint === 'object')
      .map(([name]) => name)
      .sort();

    const expectedSorted = [...EXPECTED_CALLABLE_EXPORTS].sort();
    assert.deepEqual(
      deployableExports,
      expectedSorted,
      'Exporting db and FIRESTORE_DATABASE_ID must not create extra or missing deployable endpoints'
    );

    assert.equal(functionsModule.db.__endpoint, undefined);
    assert.equal(functionsModule.FIRESTORE_DATABASE_ID.__endpoint, undefined);

    for (const fnName of EXPECTED_CALLABLE_EXPORTS) {
      const callable = functionsModule[fnName];
      assert.equal(typeof callable, 'function', `${fnName} must remain exported`);
      assert.ok(callable.__endpoint, `${fnName} must expose Firebase Functions v2 __endpoint metadata`);
      assert.deepEqual(callable.__endpoint.region, ['us-central1']);
      assert.ok(callable.__endpoint.callableTrigger, `${fnName} must remain an onCall trigger`);

      const directHandler = functionsModule[`${fnName}Direct`];
      assert.equal(typeof directHandler, 'function', `${fnName}Direct helper must remain exported`);
      assert.equal(directHandler.__endpoint, undefined, `${fnName}Direct must not be a deployable trigger`);
    }
  });
});
