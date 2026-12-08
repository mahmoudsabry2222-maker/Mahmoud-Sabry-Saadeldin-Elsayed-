import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

const PROJECT_ID = process.env.GCLOUD_PROJECT || process.env.GOOGLE_CLOUD_PROJECT || 'demo-no-project';
const BASE_URL = `http://127.0.0.1:5001/${PROJECT_ID}/us-central1`;

const ALL_CALLABLE_ENDPOINTS = [
  { name: 'enrollInTraining', data: { trainingId: 'train_test_live' } },
  { name: 'completeTrainingCourse', data: { trainingId: 'train_test_live' } },
  { name: 'updateCmeProgress', data: { action: 'UPDATE_ANNUAL_GOAL', targetAnnualPoints: 30 } },
  { name: 'setReviewerRole', data: { targetUid: 'student_attacker_1', role: 'ADMIN' } },
  { name: 'revokeReviewerRole', data: { targetUid: 'reviewer_1' } },
  { name: 'submitVerificationRequest', data: { documentType: 'VETERINARY_SYNDICATE_CARD' } },
  { name: 'reviewVerificationRequest', data: { requestId: 'req_1', decision: 'APPROVED' } },
  { name: 'manageUserAccount', data: { targetUid: 'vet_1', action: 'SUSPEND', reason: 'test' } },
  { name: 'moderateCommunityContent', data: { action: 'REMOVE_CONTENT', targetCollection: 'posts', targetId: 'p1' } },
  { name: 'updateAdminSettings', data: { verificationRequiredForPublishing: true } },
  { name: 'notifyCaseDiscussionMessage', data: { caseId: 'case_1', chatId: 'chat_1', messagePreview: 'test' } }
];

describe('VETO Phase 5B.5.6 Live Cloud Functions Emulator Callable Endpoint Verification', () => {

  it('1. All 11 exported callable endpoints are online and reject unauthenticated HTTP POST with 401 UNAUTHENTICATED', async () => {
    for (const endpoint of ALL_CALLABLE_ENDPOINTS) {
      const response = await fetch(`${BASE_URL}/${endpoint.name}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ data: endpoint.data })
      });

      assert.equal(response.status, 401, `${endpoint.name} must return HTTP 401 for unauthenticated POST`);
      const json = await response.json();
      assert(json.error != null, `${endpoint.name} response must include error payload`);
      assert.equal(json.error.status, 'UNAUTHENTICATED', `${endpoint.name} status must be UNAUTHENTICATED`);
    }
  });

  it('2. Callable endpoints reject malformed or invalid Bearer tokens with 401 UNAUTHENTICATED', async () => {
    for (const endpoint of ALL_CALLABLE_ENDPOINTS) {
      const response = await fetch(`${BASE_URL}/${endpoint.name}`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': 'Bearer invalid_malformed_or_expired_token'
        },
        body: JSON.stringify({ data: endpoint.data })
      });

      assert.equal(response.status, 401, `${endpoint.name} must reject invalid Bearer token with HTTP 401`);
      const json = await response.json();
      assert(json.error != null);
      assert.equal(json.error.status, 'UNAUTHENTICATED');
    }
  });
});

