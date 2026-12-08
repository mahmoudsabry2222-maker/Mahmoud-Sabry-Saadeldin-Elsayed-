import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteObject, getBytes, ref, updateMetadata, uploadBytes } from 'firebase/storage';
import { readFileSync } from 'node:fs';
import { after, before, beforeEach, describe, it } from 'node:test';
import assert from 'node:assert/strict';

let testEnv;

before(async () => {
  const rulesPath = process.env.STORAGE_RULES_PATH || 'storage.rules';
  const rulesText = readFileSync(rulesPath, 'utf8');
  assert.ok(rulesText && rulesText.trim().length > 0, `Storage rules file '${rulesPath}' must not be empty`);
  assert.match(rulesText, /service firebase\.storage/);

  testEnv = await initializeTestEnvironment({
    projectId: 'demo-veto-storage-rules-test',
    storage: {
      rules: rulesText,
      host: '127.0.0.1',
      port: 9199
    }
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearStorage();
  }
});

describe('VETO P0-06 Firebase Storage Security Rules Verification', () => {
  const validJpegBytes = new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10]);

  it('1. Denies unauthenticated uploads and reads to verificationDocuments', async () => {
    const unauthedStorage = testEnv.unauthenticatedContext().storage();
    const targetRef = ref(unauthedStorage, 'verificationDocuments/vet_1/req_1/card.jpg');

    await assertFails(uploadBytes(targetRef, validJpegBytes, { contentType: 'image/jpeg' }));
    await assertFails(getBytes(targetRef));
  });

  it('2. Allows owner create-only upload of valid image <= 8 MB and forbids cross-user writes/reads', async () => {
    const ownerStorage = testEnv.authenticatedContext('vet_1').storage();
    const peerStorage = testEnv.authenticatedContext('vet_2').storage();
    const suspendedStorage = testEnv.authenticatedContext('vet_susp', { suspended: true }).storage();

    const ownerRef = ref(ownerStorage, 'verificationDocuments/vet_1/req_1/card.jpg');
    await assertSucceeds(uploadBytes(ownerRef, validJpegBytes, { contentType: 'image/jpeg' }));
    await assertSucceeds(getBytes(ownerRef));

    // Other ordinary user cannot read or upload under vet_1's folder
    const peerRef = ref(peerStorage, 'verificationDocuments/vet_1/req_1/card.jpg');
    await assertFails(getBytes(peerRef));
    await assertFails(uploadBytes(ref(peerStorage, 'verificationDocuments/vet_1/req_2/fake.jpg'), validJpegBytes, {
      contentType: 'image/jpeg'
    }));

    // Suspended user cannot upload
    await assertFails(uploadBytes(ref(suspendedStorage, 'verificationDocuments/vet_susp/req_s/card.jpg'), validJpegBytes, {
      contentType: 'image/jpeg'
    }));
  });

  it('3. Blocks oversized (> 8 MB), zero-byte, and non-image MIME verification uploads', async () => {
    const ownerStorage = testEnv.authenticatedContext('vet_size').storage();

    await assertFails(uploadBytes(
      ref(ownerStorage, 'verificationDocuments/vet_size/req_empty/empty.jpg'),
      new Uint8Array(0),
      { contentType: 'image/jpeg' }
    ));

    const overLimit = new Uint8Array(8 * 1024 * 1024 + 1);
    await assertFails(uploadBytes(
      ref(ownerStorage, 'verificationDocuments/vet_size/req_big/big.jpg'),
      overLimit,
      { contentType: 'image/jpeg' }
    ));

    await assertFails(uploadBytes(
      ref(ownerStorage, 'verificationDocuments/vet_size/req_pdf/doc.pdf'),
      new Uint8Array([0x25, 0x50, 0x44, 0x46]),
      { contentType: 'application/pdf' }
    ));
  });

  it('4. Enforces immutability after upload (blocks overwrite update and delete) while permitting OWNER/ADMIN reads', async () => {
    const ownerStorage = testEnv.authenticatedContext('vet_immut').storage();
    const adminStorage = testEnv.authenticatedContext('admin_1', { role: 'ADMIN', admin: true }).storage();
    const ownerAdminStorage = testEnv.authenticatedContext('owner_1', { role: 'OWNER', owner: true, admin: true }).storage();

    const path = 'verificationDocuments/vet_immut/req_immut/card.png';
    const ownerRef = ref(ownerStorage, path);

    // Initial create succeeds
    await assertSucceeds(uploadBytes(ownerRef, new Uint8Array([0x89, 0x50, 0x4e, 0x47]), {
      contentType: 'image/png'
    }));

    // Overwrite (update) and metadata mutation and delete are strictly DENIED
    await assertFails(uploadBytes(ownerRef, validJpegBytes, { contentType: 'image/jpeg' }));
    await assertFails(updateMetadata(ownerRef, { customMetadata: { tampered: 'true' } }));
    await assertFails(deleteObject(ownerRef));

    // Privileged reviewers (ADMIN / OWNER) CAN read submitted evidence
    await assertSucceeds(getBytes(ref(adminStorage, path)));
    await assertSucceeds(getBytes(ref(ownerAdminStorage, path)));

    // Unrelated storage paths remain locked down by default
    await assertFails(uploadBytes(
      ref(ownerStorage, 'publicUploads/vet_immut/arbitrary.jpg'),
      validJpegBytes,
      { contentType: 'image/jpeg' }
    ));
  });
});

describe('VETO Profile Photo Firebase Storage Security Rules', () => {
  const validJpegBytes = new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10]);
  const validPngBytes = new Uint8Array([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);

  it('5. Denies unauthenticated users from uploading, reading, or deleting profilePhotos', async () => {
    const ownerStorage = testEnv.authenticatedContext('vet_owner').storage();
    const ownerRef = ref(ownerStorage, 'profilePhotos/vet_owner/profile_abc123.jpg');
    await assertSucceeds(uploadBytes(ownerRef, validJpegBytes, { contentType: 'image/jpeg' }));

    const unauthedStorage = testEnv.unauthenticatedContext().storage();
    await assertFails(getBytes(ref(unauthedStorage, 'profilePhotos/vet_owner/profile_abc123.jpg')));
    await assertFails(uploadBytes(
      ref(unauthedStorage, 'profilePhotos/vet_owner/profile_hack999.jpg'),
      validJpegBytes,
      { contentType: 'image/jpeg' }
    ));
    await assertFails(deleteObject(ref(unauthedStorage, 'profilePhotos/vet_owner/profile_abc123.jpg')));
  });

  it('6. Allows owner upload/delete and authenticated peer read while blocking cross-user upload, overwrite, and delete', async () => {
    const ownerStorage = testEnv.authenticatedContext('vet_a').storage();
    const peerStorage = testEnv.authenticatedContext('vet_b').storage();
    const suspendedStorage = testEnv.authenticatedContext('vet_susp', { suspended: true }).storage();

    const photoPath = 'profilePhotos/vet_a/profile_001.jpg';
    const ownerRef = ref(ownerStorage, photoPath);
    await assertSucceeds(uploadBytes(ownerRef, validJpegBytes, { contentType: 'image/jpeg' }));

    // Authenticated colleagues can read profile avatars
    await assertSucceeds(getBytes(ref(peerStorage, photoPath)));

    // Other user cannot upload, overwrite, or delete vet_a's profile photos
    await assertFails(uploadBytes(
      ref(peerStorage, 'profilePhotos/vet_a/profile_spoof.jpg'),
      validJpegBytes,
      { contentType: 'image/jpeg' }
    ));
    await assertFails(uploadBytes(ref(peerStorage, photoPath), validPngBytes, { contentType: 'image/png' }));
    await assertFails(deleteObject(ref(peerStorage, photoPath)));

    // Overwriting existing file in-place is forbidden even for owner
    await assertFails(uploadBytes(ownerRef, validPngBytes, { contentType: 'image/png' }));

    // Suspended account cannot upload or delete
    await assertFails(uploadBytes(
      ref(suspendedStorage, 'profilePhotos/vet_susp/profile_s1.jpg'),
      validJpegBytes,
      { contentType: 'image/jpeg' }
    ));

    // Owner CAN delete their own previous profile photo
    await assertSucceeds(deleteObject(ownerRef));
  });

  it('7. Rejects invalid MIME types, invalid filenames, zero-byte files, and > 5 MB profile photos', async () => {
    const ownerStorage = testEnv.authenticatedContext('vet_lim').storage();

    // > 5 MB rejected
    const overFiveMb = new Uint8Array(5 * 1024 * 1024 + 1);
    await assertFails(uploadBytes(
      ref(ownerStorage, 'profilePhotos/vet_lim/profile_big1.jpg'),
      overFiveMb,
      { contentType: 'image/jpeg' }
    ));

    // 0 bytes rejected
    await assertFails(uploadBytes(
      ref(ownerStorage, 'profilePhotos/vet_lim/profile_empty.jpg'),
      new Uint8Array(0),
      { contentType: 'image/jpeg' }
    ));

    // Invalid MIME (PDF/script) rejected
    await assertFails(uploadBytes(
      ref(ownerStorage, 'profilePhotos/vet_lim/profile_doc1.jpg'),
      new Uint8Array([0x25, 0x50, 0x44, 0x46]),
      { contentType: 'application/pdf' }
    ));

    // Invalid filename pattern rejected
    await assertFails(uploadBytes(
      ref(ownerStorage, 'profilePhotos/vet_lim/arbitrary_name.jpg'),
      validJpegBytes,
      { contentType: 'image/jpeg' }
    ));
  });

  it('8. Denies MODERATOR and bare verified users from reading verificationDocuments; blocks ADMIN/OWNER writes/deletes', async () => {
    const ownerStorage = testEnv.authenticatedContext('vet_priv').storage();
    const modStorage = testEnv.authenticatedContext('mod_user', { role: 'MODERATOR', moderator: true }).storage();
    const verifiedPeerStorage = testEnv.authenticatedContext('peer_verified', { verified: true, role: 'VETERINARIAN' }).storage();
    const adminStorage = testEnv.authenticatedContext('admin_user', { role: 'ADMIN', admin: true }).storage();
    const ownerAdminStorage = testEnv.authenticatedContext('owner_user', { role: 'OWNER', owner: true, admin: true }).storage();

    const docPath = 'verificationDocuments/vet_priv/req_priv/card.jpg';
    await assertSucceeds(uploadBytes(ref(ownerStorage, docPath), validJpegBytes, { contentType: 'image/jpeg' }));

    // MODERATOR and ordinary verified colleague must NOT read private ID documents
    await assertFails(getBytes(ref(modStorage, docPath)));
    await assertFails(getBytes(ref(verifiedPeerStorage, docPath)));

    // Even ADMIN and OWNER cannot upload under user UID or delete/update private evidence
    await assertFails(uploadBytes(ref(adminStorage, 'verificationDocuments/vet_priv/req_admin/fake.jpg'), validJpegBytes, {
      contentType: 'image/jpeg'
    }));
    await assertFails(deleteObject(ref(adminStorage, docPath)));
    await assertFails(deleteObject(ref(ownerAdminStorage, docPath)));
  });

  it('9. Default catch-all denies community media, marketplace images, and chat attachments (not implemented in rules/clients)', async () => {
    const unauthStorage = testEnv.unauthenticatedContext().storage();
    const userStorage = testEnv.authenticatedContext('vet_media').storage();
    const adminStorage = testEnv.authenticatedContext('admin_media', { role: 'ADMIN', admin: true }).storage();

    const blockedPaths = [
      'communityMedia/vet_media/post_1/photo.jpg',
      'marketplaceImages/vet_media/list_1/xray.jpg',
      'chatAttachments/conv_1/msg_1/radiograph.jpg'
    ];

    for (const p of blockedPaths) {
      await assertFails(uploadBytes(ref(unauthStorage, p), validJpegBytes, { contentType: 'image/jpeg' }));
      await assertFails(uploadBytes(ref(userStorage, p), validJpegBytes, { contentType: 'image/jpeg' }));
      await assertFails(uploadBytes(ref(adminStorage, p), validJpegBytes, { contentType: 'image/jpeg' }));
      await assertFails(getBytes(ref(userStorage, p)));
    }
  });

  it('10. Accepts WebP and exact boundary sizes (5 MB profile, 8 MB verification) while rejecting SVG/text MIME', async () => {
    const userStorage = testEnv.authenticatedContext('vet_bounds').storage();
    const webpBytes = new Uint8Array([0x52, 0x49, 0x46, 0x46, 0x24, 0x00, 0x00, 0x00, 0x57, 0x45, 0x42, 0x50]);

    // WebP accepted for both profilePhotos and verificationDocuments
    await assertSucceeds(uploadBytes(
      ref(userStorage, 'profilePhotos/vet_bounds/profile_webp1.webp'),
      webpBytes,
      { contentType: 'image/webp' }
    ));
    await assertSucceeds(uploadBytes(
      ref(userStorage, 'verificationDocuments/vet_bounds/req_webp/doc.webp'),
      webpBytes,
      { contentType: 'image/webp' }
    ));

    // Exact 5 MB profile photo accepted
    const exactFiveMb = new Uint8Array(5 * 1024 * 1024);
    await assertSucceeds(uploadBytes(
      ref(userStorage, 'profilePhotos/vet_bounds/profile_exact5mb.jpg'),
      exactFiveMb,
      { contentType: 'image/jpeg' }
    ));

    // Exact 8 MB verification doc accepted
    const exactEightMb = new Uint8Array(8 * 1024 * 1024);
    await assertSucceeds(uploadBytes(
      ref(userStorage, 'verificationDocuments/vet_bounds/req_exact8mb/card.jpg'),
      exactEightMb,
      { contentType: 'image/jpeg' }
    ));

    // SVG and text/plain rejected
    await assertFails(uploadBytes(
      ref(userStorage, 'profilePhotos/vet_bounds/profile_svg1.jpg'),
      new Uint8Array([0x3c, 0x73, 0x76, 0x67]),
      { contentType: 'image/svg+xml' }
    ));
    await assertFails(uploadBytes(
      ref(userStorage, 'verificationDocuments/vet_bounds/req_txt/note.jpg'),
      new Uint8Array([0x48, 0x69]),
      { contentType: 'text/plain' }
    ));
  });
});

