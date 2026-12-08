const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-veto-163a9c66-a0dd-4e81-a671-7125c5aeab08";
const VET_UID = "usr_vet_1";
const OTHER_UID = "usr_vet_2";
const ADMIN_UID = "usr_plain_admin_1";
const REVIEWER_UID = "usr_badge_reviewer_1";
const COMMITTEE_UID = "usr_committee_1";
const OWNER_UID = "usr_owner_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function dbFor(uid, claims = {}) {
  if (!uid) {
    return testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  }
  return testEnv.authenticatedContext(uid, claims).firestore(DATABASE_ID);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write badge collections", async () => {
  const unauthDb = dbFor(null);
  await assertFails(unauthDb.collection("publicBadgeProfiles").get());
  await assertFails(unauthDb.collection("badgeApplications").where("applicantUid", "==", VET_UID).get());
  await assertFails(unauthDb.collection("badgeAuditLogs").get());
});

test("Ordinary authenticated user can execute FirestoreBadgeRepository own queries and read publicBadgeProfiles", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore(DATABASE_ID);
    await adminDb.collection("publicBadgeProfiles").doc(OTHER_UID).set({
      uid: OTHER_UID,
      name: "Dr. Other",
      badges: [],
      verifiedSpecialties: [],
    });
    await adminDb.collection("badgeApplications").doc("app_own_1").set({
      id: "app_own_1",
      applicantUid: VET_UID,
      targetUid: VET_UID,
      nominatorUid: null,
      badgeType: "UNIVERSITY_FACULTY",
      status: "PENDING",
    });
    await adminDb.collection("badgeApplications").doc("app_other_1").set({
      id: "app_other_1",
      applicantUid: OTHER_UID,
      targetUid: OTHER_UID,
      nominatorUid: null,
      badgeType: "UNIVERSITY_FACULTY",
      status: "PENDING",
    });
  });

  const vetDb = dbFor(VET_UID);
  await assertSucceeds(vetDb.collection("badgeApplications").where("applicantUid", "==", VET_UID).get());
  await assertSucceeds(vetDb.collection("badgeApplications").where("targetUid", "==", VET_UID).get());
  await assertSucceeds(vetDb.collection("badgeApplications").where("nominatorUid", "==", VET_UID).get());
  await assertSucceeds(vetDb.collection("publicBadgeProfiles").get());

  // Cross-user and unfiltered badgeApplications reads must fail
  await assertFails(vetDb.collection("badgeApplications").doc("app_other_1").get());
  await assertFails(vetDb.collection("badgeApplications").get());
  await assertFails(vetDb.collection("badgeAuditLogs").orderBy("timestampMillis", "desc").limit(100).get());
});

test("Ordinary ADMIN without badge claims can read own badge apps & public profiles, but is denied reviewer queues and badgeAuditLogs", async () => {
  const plainAdminDb = dbFor(ADMIN_UID, { admin: true, role: "ADMIN" });

  await assertSucceeds(plainAdminDb.collection("badgeApplications").where("applicantUid", "==", ADMIN_UID).get());
  await assertSucceeds(plainAdminDb.collection("badgeApplications").where("targetUid", "==", ADMIN_UID).get());
  await assertSucceeds(plainAdminDb.collection("badgeApplications").where("nominatorUid", "==", ADMIN_UID).get());
  await assertSucceeds(plainAdminDb.collection("publicBadgeProfiles").get());

  await assertFails(plainAdminDb.collection("badgeApplications").where("badgeType", "==", "UNIVERSITY_FACULTY").get());
  await assertFails(plainAdminDb.collection("badgeAuditLogs").orderBy("timestampMillis", "desc").limit(100).get());
});

test("Separated badgeReviewer and distinguishedCommittee claims strictly enforce badgeType scope and allow badgeAuditLogs", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore(DATABASE_ID);
    await adminDb.collection("badgeApplications").doc("app_fac").set({
      applicantUid: VET_UID,
      targetUid: VET_UID,
      badgeType: "UNIVERSITY_FACULTY",
      status: "PENDING",
    });
    await adminDb.collection("badgeApplications").doc("app_dist").set({
      applicantUid: OTHER_UID,
      targetUid: VET_UID,
      nominatorUid: OTHER_UID,
      badgeType: "DISTINGUISHED_PROFESSIONAL",
      status: "PENDING",
    });
    await adminDb.collection("badgeAuditLogs").doc("log_1").set({
      id: "log_1",
      badgeType: "UNIVERSITY_FACULTY",
      timestampMillis: 1000,
    });
  });

  const reviewerDb = dbFor(REVIEWER_UID, { badgeReviewer: true });
  await assertSucceeds(reviewerDb.collection("badgeApplications").where("badgeType", "==", "VERIFIED_VETERINARIAN").get());
  await assertSucceeds(reviewerDb.collection("badgeApplications").where("badgeType", "==", "UNIVERSITY_FACULTY").get());
  await assertSucceeds(reviewerDb.collection("badgeApplications").where("badgeType", "==", "VERIFIED_SPECIALIST").get());
  await assertFails(reviewerDb.collection("badgeApplications").where("badgeType", "==", "DISTINGUISHED_PROFESSIONAL").get());
  await assertSucceeds(reviewerDb.collection("badgeAuditLogs").orderBy("timestampMillis", "desc").limit(100).get());

  const committeeDb = dbFor(COMMITTEE_UID, { distinguishedCommittee: true });
  await assertSucceeds(committeeDb.collection("badgeApplications").where("badgeType", "==", "DISTINGUISHED_PROFESSIONAL").get());
  await assertFails(committeeDb.collection("badgeApplications").where("badgeType", "==", "UNIVERSITY_FACULTY").get());
  await assertSucceeds(committeeDb.collection("badgeAuditLogs").orderBy("timestampMillis", "desc").limit(100).get());

  const ownerDb = dbFor(OWNER_UID, { owner: true, admin: true, role: "OWNER" });
  await assertSucceeds(ownerDb.collection("badgeApplications").where("badgeType", "==", "UNIVERSITY_FACULTY").get());
  await assertSucceeds(ownerDb.collection("badgeApplications").where("badgeType", "==", "DISTINGUISHED_PROFESSIONAL").get());
  await assertSucceeds(ownerDb.collection("badgeAuditLogs").orderBy("timestampMillis", "desc").limit(100).get());
});
