// Portions of this code were generated with the help of Claude (Anthropic).
//
// Tests of backfill-created-at.js against the Auth and Firestore emulators: run with `npm test`
// inside `firebase emulators:exec` (see README.md).

const assert = require("node:assert/strict");
const { after, beforeEach, describe, test } = require("node:test");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { Timestamp, getFirestore } = require("firebase-admin/firestore");
const { backfillCreatedAt, parseArgs, setCreatedAtIfMissing } = require("./backfill-created-at");

if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
  throw new Error("Run these tests inside `firebase emulators:exec --only auth,firestore`");
}

const app = initializeApp({ projectId: "demo-spotted-scripts" });
const db = getFirestore(app);
const auth = getAuth(app);
const users = db.collection("users");

// A date long before the tests run, so it can't be mistaken for one the script wrote
const SEEDED_CREATED_AT = Timestamp.fromDate(new Date("2025-01-15T10:00:00Z"));

/** A profile as the app saves it, without createdAt unless `extra` adds one. */
function profile(uid, extra = {}) {
  return { uid, name: `User ${uid}`, username: uid.toLowerCase(), ...extra };
}

// Every seeded account was created on this date, far from "now", so a test can tell the account's
// date apart from the server time
const ACCOUNT_CREATED_AT = Timestamp.fromDate(new Date("2024-03-01T12:00:00Z"));

/** An account in Authentication, created on ACCOUNT_CREATED_AT, and its profile in Firestore. */
async function seed(uid, extra) {
  const creationTime = ACCOUNT_CREATED_AT.toDate().toUTCString();
  const { failureCount, errors } = await auth.importUsers([{ uid, metadata: { creationTime } }]);
  assert.equal(failureCount, 0, errors[0]?.error.message);
  await users.doc(uid).set(profile(uid, extra));
}

async function createdAtOf(uid) {
  return (await users.doc(uid).get()).get("createdAt");
}

beforeEach(async () => {
  await db.recursiveDelete(users);
  const { users: accounts } = await auth.listUsers();
  await auth.deleteUsers(accounts.map((account) => account.uid));
});

after(() => app.delete());

describe("dry run", () => {
  test("lists only the profiles with no createdAt or a null one", async () => {
    await seed("old", undefined);
    await seed("nullDate", { createdAt: null });
    await seed("recent", { createdAt: SEEDED_CREATED_AT });

    const { found } = await backfillCreatedAt(db, auth, { apply: false });

    assert.deepEqual(found.sort(), ["nullDate", "old"]);
  });

  test("writes nothing", async () => {
    await seed("old", undefined);

    const { written } = await backfillCreatedAt(db, auth, { apply: false });

    assert.deepEqual(written, []);
    assert.equal(await createdAtOf("old"), undefined);
  });
});

describe("apply", () => {
  test("sets the account's creation date on a profile with no createdAt", async () => {
    await seed("old", undefined);

    const { written } = await backfillCreatedAt(db, auth, { apply: true });

    assert.deepEqual(written, ["old"]);
    assert.deepEqual(await createdAtOf("old"), ACCOUNT_CREATED_AT);
  });

  test("replaces a null createdAt", async () => {
    await seed("nullDate", { createdAt: null });

    await backfillCreatedAt(db, auth, { apply: true });

    assert.deepEqual(await createdAtOf("nullDate"), ACCOUNT_CREATED_AT);
  });

  test("leaves a profile that has a createdAt unchanged", async () => {
    await seed("recent", { createdAt: SEEDED_CREATED_AT });
    const before = (await users.doc("recent").get()).data();

    const { written } = await backfillCreatedAt(db, auth, { apply: true });

    assert.deepEqual(written, []);
    assert.deepEqual((await users.doc("recent").get()).data(), before);
  });

  test("keeps every other field of the profile", async () => {
    await seed("old", undefined);

    await backfillCreatedAt(db, auth, { apply: true });

    const { createdAt, ...rest } = (await users.doc("old").get()).data();
    assert.deepEqual(rest, profile("old"));
  });

  test("uses the server time for a profile whose account is gone", async () => {
    await users.doc("noAccount").set(profile("noAccount"));
    const start = Timestamp.now().toMillis();

    await backfillCreatedAt(db, auth, { apply: true });

    const end = Timestamp.now().toMillis();
    const createdAt = await createdAtOf("noAccount");
    assert.ok(createdAt instanceof Timestamp);
    // The emulator's clock and this one can differ by a few ms: allow a second
    assert.ok(createdAt.toMillis() >= start - 1000);
    assert.ok(createdAt.toMillis() <= end + 1000);
    assert.notDeepEqual(createdAt, ACCOUNT_CREATED_AT);
  });

  test("a second run finds nothing left to do", async () => {
    await seed("old", undefined);
    await backfillCreatedAt(db, auth, { apply: true });

    const { found, written } = await backfillCreatedAt(db, auth, { apply: true });

    assert.deepEqual(found, []);
    assert.deepEqual(written, []);
  });

  test("handles more profiles than one Authentication lookup takes", async () => {
    const uids = Array.from({ length: 101 }, (_, i) => `user${String(i).padStart(3, "0")}`);
    for (const uid of uids) await seed(uid, undefined);

    const { written } = await backfillCreatedAt(db, auth, { apply: true });

    assert.equal(written.length, 101);
    const last = uids[100];
    assert.deepEqual(await createdAtOf(last), ACCOUNT_CREATED_AT);
  });
});

describe("one write", () => {
  // Unit checks of the transaction only: they don't stage a real save between the list and the write
  test("does not replace an existing createdAt", async () => {
    await seed("savedMeanwhile", { createdAt: SEEDED_CREATED_AT });

    const wrote = await setCreatedAtIfMissing(db, "savedMeanwhile", Timestamp.now());

    assert.equal(wrote, false);
    assert.deepEqual(await createdAtOf("savedMeanwhile"), SEEDED_CREATED_AT);
  });

  test("does not create a profile that does not exist", async () => {
    const wrote = await setCreatedAtIfMissing(db, "deletedMeanwhile", Timestamp.now());

    assert.equal(wrote, false);
    assert.equal((await users.doc("deletedMeanwhile").get()).exists, false);
  });
});

describe("command line", () => {
  test("requires a project and is a dry run unless --apply is given", () => {
    assert.deepEqual(parseArgs(["--project", "p"]), { projectId: "p", apply: false });
    assert.deepEqual(parseArgs(["--apply", "--project", "p"]), { projectId: "p", apply: true });
    assert.throws(() => parseArgs([]), /--project/);
    assert.throws(() => parseArgs(["--project", "--apply"]), /--project/);
  });
});
