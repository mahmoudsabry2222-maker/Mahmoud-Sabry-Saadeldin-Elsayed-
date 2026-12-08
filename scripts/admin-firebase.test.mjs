import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import {
  FIREBASE_PROJECT_ID,
  FIRESTORE_DATABASE_ID,
  getVetoAdminServices
} from './admin-firebase.mjs';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const EXPECTED_DATABASE_ID = 'ai-studio-android-veto-163a9c66-a0dd-4e81-a671-7125c5aeab08';

describe('VETO Admin CLI Scripts Firestore Database Unification', () => {
  it('1. getVetoAdminServices initializes Firestore bound to named database ID and never (default)', () => {
    const services = getVetoAdminServices();
    assert.equal(services.projectId, 'veto-c2548');
    assert.equal(services.databaseId, EXPECTED_DATABASE_ID);
    assert.equal(FIREBASE_PROJECT_ID, 'veto-c2548');
    assert.equal(FIRESTORE_DATABASE_ID, EXPECTED_DATABASE_ID);
    assert.equal(services.db.databaseId, EXPECTED_DATABASE_ID);
    assert.equal(services.db._settings?.databaseId, EXPECTED_DATABASE_ID);
    assert.notEqual(services.db.databaseId, '(default)');
  });

  it('2. getVetoAdminServices rejects (default) or blank database IDs', () => {
    assert.throws(
      () => getVetoAdminServices({ databaseId: '(default)' }),
      /Refusing to initialize VETO Admin Firestore against/
    );
    assert.throws(
      () => getVetoAdminServices({ databaseId: '' }),
      /Refusing to initialize VETO Admin Firestore against/
    );
  });

  it('3. All administrative scripts delegate to admin-firebase.mjs without hardcoded DB literals or getFirestore calls', () => {
    const scriptFiles = [
      'provision-owner.mjs',
      'inspect-admin-claims.mjs',
      'set-initial-admin.mjs'
    ];

    for (const file of scriptFiles) {
      const source = fs.readFileSync(path.join(__dirname, file), 'utf8');
      assert.match(
        source,
        /from\s+['"]\.\/admin-firebase\.mjs['"]/,
        `${file} must import shared getVetoAdminServices from ./admin-firebase.mjs`
      );
      assert.match(
        source,
        /\bgetVetoAdminServices\s*\(/,
        `${file} must initialize Firebase Admin via getVetoAdminServices()`
      );
      assert.equal(
        /\bgetFirestore\s*\(/.test(source),
        false,
        `${file} must not invoke getFirestore(...) directly`
      );
      assert.equal(
        source.includes(EXPECTED_DATABASE_ID),
        false,
        `${file} must not duplicate the raw database ID literal`
      );
      assert.equal(
        source.includes('veto-c2548'),
        false,
        `${file} must not duplicate the raw project ID literal`
      );
    }
  });

  it('4. CLI argument guards for provision-owner.mjs and set-initial-admin.mjs remain intact', () => {
    assert.throws(
      () =>
        execFileSync(process.execPath, [path.join(__dirname, 'provision-owner.mjs')], {
          encoding: 'utf8',
          stdio: 'pipe'
        }),
      (err) => {
        assert.equal(err.status, 1);
        assert.match(err.stderr, /--uid <UID> or --email <EMAIL>/);
        return true;
      }
    );

    assert.throws(
      () =>
        execFileSync(process.execPath, [path.join(__dirname, 'set-initial-admin.mjs')], {
          encoding: 'utf8',
          stdio: 'pipe'
        }),
      (err) => {
        assert.equal(err.status, 1);
        assert.match(err.stderr, /Missing target UID/);
        return true;
      }
    );
  });
});
