// Portions of this code were generated with the help of Claude (Anthropic).
//
// One-off admin script (#672): gives `createdAt` to every profile in `users` that has none.
//
// Profiles saved before #462 have no `createdAt`. The app adds one on their next save (#650,
// #658), but a profile edited on a phone that is offline at that moment can still send a wrong
// one. This script removes the case by filling the field once, on the server.
//
// The value is the account's creation date from Firebase Authentication, so an old account keeps
// its real age for the 7-day vote rule. An account that Authentication no longer knows gets the
// server time instead, like a new profile.
//
// Dry run by default: it only lists the profiles. `--apply` writes. See README.md.

const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { FieldValue, Timestamp, getFirestore } = require("firebase-admin/firestore");

// Most users Authentication.getUsers accepts in one call
const AUTH_BATCH = 100;

/** The ids of the profiles in `users` with no `createdAt`, or a null one. */
async function profilesWithoutCreatedAt(db) {
  // Only the field it needs: the script never loads names, phone numbers or addresses
  const snapshot = await db.collection("users").select("createdAt").get();
  return snapshot.docs.filter((doc) => doc.get("createdAt") == null).map((doc) => doc.id);
}

/** The creation date of each account in `uids` that Authentication knows, by uid. */
async function accountCreationTimes(auth, uids) {
  const times = new Map();
  for (let i = 0; i < uids.length; i += AUTH_BATCH) {
    const batch = uids.slice(i, i + AUTH_BATCH).map((uid) => ({ uid }));
    const { users } = await auth.getUsers(batch);
    for (const user of users) {
      times.set(user.uid, Timestamp.fromDate(new Date(user.metadata.creationTime)));
    }
  }
  return times;
}

/**
 * Sets `createdAt` to `value` on the profile `uid`, only if it still has none. The profile is
 * read again in a transaction, so a `createdAt` the app set since the profiles were listed is never
 * replaced, and a profile deleted since then is not recreated.
 *
 * @returns whether it wrote.
 */
async function setCreatedAtIfMissing(db, uid, value) {
  const ref = db.collection("users").doc(uid);
  return db.runTransaction(async (transaction) => {
    const profile = await transaction.get(ref);
    if (!profile.exists || profile.get("createdAt") != null) return false;
    transaction.update(ref, { createdAt: value });
    return true;
  });
}

/**
 * Lists the profiles with no `createdAt` and, when `apply` is true, sets it (see
 * {@link setCreatedAtIfMissing}).
 *
 * @returns the ids found, and the ids written (empty on a dry run).
 */
async function backfillCreatedAt(db, auth, { apply }) {
  const found = await profilesWithoutCreatedAt(db);
  const written = [];
  if (!apply || found.length === 0) return { found, written };

  const creationTimes = await accountCreationTimes(auth, found);
  for (const uid of found) {
    const value = creationTimes.get(uid) ?? FieldValue.serverTimestamp();
    if (await setCreatedAtIfMissing(db, uid, value)) written.push(uid);
  }
  return { found, written };
}

/** Reads `--project <id>` and `--apply` from the command line. */
function parseArgs(argv) {
  const projectAt = argv.indexOf("--project");
  const projectId = projectAt >= 0 ? argv[projectAt + 1] : undefined;
  if (!projectId || projectId.startsWith("--")) {
    throw new Error("Missing --project <id>, e.g. --project spotted-fd9bf");
  }
  return { projectId, apply: argv.includes("--apply") };
}

async function main() {
  const { projectId, apply } = parseArgs(process.argv.slice(2));
  // With only one of the two set, it would read the accounts of one place and write to the other
  if (!process.env.FIRESTORE_EMULATOR_HOST !== !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    throw new Error("Set both FIRESTORE_EMULATOR_HOST and FIREBASE_AUTH_EMULATOR_HOST, or neither");
  }
  const app = initializeApp({ projectId });
  const target = process.env.FIRESTORE_EMULATOR_HOST
    ? `the emulator at ${process.env.FIRESTORE_EMULATOR_HOST}`
    : `the project ${projectId}`;
  console.log(`${apply ? "Writing to" : "Dry run on"} ${target}`);

  const { found, written } = await backfillCreatedAt(getFirestore(app), getAuth(app), { apply });
  console.log(`${found.length} profile(s) have no createdAt${found.length ? ":" : "."}`);
  for (const uid of found) console.log(`  ${uid}`);
  if (apply) console.log(`${written.length} profile(s) updated.`);
  else if (found.length) console.log("Nothing written. Run again with --apply to set them.");
}

if (require.main === module) {
  main().catch((error) => {
    console.error(error.message);
    process.exitCode = 1;
  });
}

module.exports = { backfillCreatedAt, parseArgs, setCreatedAtIfMissing };
