const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated users cannot read or write probe_logs or blueprints", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("probe_logs").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("probe_logs").doc("log_1").set({
      userId: ALICE_UID,
      url: "https://api.e2b.app/health",
      method: "GET",
      statusCode: 200,
      statusMessage: "OK",
      httpProtocol: "h2",
      latencyMs: 42,
      selfSignedBypass: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("blueprints").get());
});

test("Owner can create, list, and delete probe_logs with Kotlin-mirrored payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("probe_logs").doc("log_1").set({
      userId: ALICE_UID,
      url: "https://8443-demo.e2b.app",
      method: "GET",
      statusCode: 200,
      statusMessage: "OK",
      httpProtocol: "h2",
      latencyMs: 88,
      tlsVersion: "TLSv1.3",
      cipherSuite: "TLS_AES_128_GCM_SHA256",
      certSubject: "CN=localhost",
      certIssuer: "CN=localhost",
      certSha256: "AA:BB:CC",
      selfSignedBypass: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // List matching Kotlin query: collection("users").document(uid).collection("probe_logs").orderBy("createdAt", DESCENDING)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("probe_logs").orderBy("createdAt", "desc").get()
  );

  // Reject ghost `id` key from @DocumentId trap
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("probe_logs").doc("log_2").set({
      id: "log_2",
      userId: ALICE_UID,
      url: "https://e2b.dev",
      method: "HEAD",
      statusCode: 200,
      statusMessage: "OK",
      httpProtocol: "h2",
      latencyMs: 25,
      selfSignedBypass: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("probe_logs").doc("log_3").set({
      userId: ALICE_UID,
      url: "https://e2b.dev",
      method: "GET",
      statusCode: 200,
      statusMessage: "OK",
      httpProtocol: "h2",
      latencyMs: 10,
      selfSignedBypass: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("probe_logs").doc("log_1").delete()
  );
});

test("Owner can create, update, list, and delete blueprints; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1").set({
      userId: ALICE_UID,
      name: "Port 8443 Health",
      port: 8443,
      commonName: "localhost",
      validityDays: 1,
      rsaBits: 2048,
      templateId: "base",
      handlerMode: "JSON_HEALTH",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1").update({
      name: "Updated Health Blueprint",
      rsaBits: 4096,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating createdAt or userId
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid RSA bit size and port bounds
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_2").set({
      userId: ALICE_UID,
      name: "Bad Blueprint",
      port: 70000,
      commonName: "localhost",
      validityDays: 1,
      rsaBits: 1024,
      templateId: "base",
      handlerMode: "SIMPLE_HTTP",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation: Bob cannot read, list, update, or delete Alice's blueprint
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("blueprints").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1").delete()
  );
});
