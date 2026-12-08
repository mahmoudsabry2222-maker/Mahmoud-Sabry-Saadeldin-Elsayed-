const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const fs = require("fs");
const path = require("path");

let testEnv;

// 1. MOCK DATA FIX: Ensure your User Objects have 'email_verified' and match the rules expectations
const MY_OWNER_ID = "user_owner_123";
const MY_VET_ID = "user_vet_456";

const ownerAuth = {
  uid: MY_OWNER_ID,
  email: "owner@example.com",
  email_verified: true, // CRITICAL: Many rules check this
  // FIX: Ensure the custom claim name matches what's in your firestore.rules (usually 'role' or 'admin')
  firebase: {
    sign_in_provider: "password"
  },
  token: {
    role: "owner", // Must match request.auth.token.role in rules
    admin: true    // If your rules specifically check for 'admin' boolean
  }
};

const vetAuth = {
  uid: MY_VET_ID,
  email: "vet@example.com",
  email_verified: true,
  token: {
    role: "veterinarian", 
    admin: false
  }
};

before(async () => {
  // 2. CONNECTION FIX: Point strictly to the emulator
  testEnv = await initializeTestEnvironment({
    projectId: "demo-vet-project", // MUST match your firestore.rules project ID
    firestore: {
      rules: fs.readFileSync(path.join(__dirname, "firestore.rules"), "utf8"),
      host: "127.0.0.1",
      port: 8080 // Ensure your emulator is actually running on this port
    }
  });
});

// 3. LOGIC FIX: Properly testing role creation/interactions
describe("Veterinary Platform Access Tests", () => {

  it("should allow Owner to create a new Role (Admin)", async () => {
    const ownerDb = testEnv.authenticatedContext(ownerAuth.uid, ownerAuth.token).firestore();
    
    await assertSucceeds(
      ownerDb.collection("roles").add({
        name: "Moderator",
        permissions: ["manage_users"],
        createdAt: firebase.firestore.FieldValue.serverTimestamp()
      })
    );
  });

  it("should deny Veterinarian from creating Roles (Security Check)", async () => {
    const vetDb = testEnv.authenticatedContext(vetAuth.uid, vetAuth.token).firestore();
    
    await assertFails(
      vetDb.collection("roles").add({
        name: "NewRole",
        createdAt: firebase.firestore.FieldValue.serverTimestamp()
      })
    );
  });

  it("should allow authenticated user to read their own Engagement", async () => {
    const vetDb = testEnv.authenticatedContext(vetAuth.uid, vetAuth.token).firestore();
    const testDocRef = vetDb.collection("engagements").doc("engagement_1");

    // Setup data first (simulating a write that happened previously)
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await context.firestore().collection("engagements").doc("engagement_1").set({
        veterinarianId: MY_VET_ID,
        patientId: "patient_1"
      });
    });

    // Now test the READ access
    await assertSucceeds(testDocRef.get());
  });

});

after(async () => {
  await testEnv.cleanup();
});