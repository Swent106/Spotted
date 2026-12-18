<!-- Portions of this file were generated with the help of Claude (Anthropic). -->

# Admin scripts

One-off maintenance scripts that use the Firebase Admin SDK. They run on a computer with admin
access to the project, never in the app. The Admin SDK skips the security rules, so read what a
script does before you run it on `spotted-fd9bf`.

They have their own `package.json`, so the rules tests in `firebase/` don't install the Admin SDK.

## `backfill-created-at.js` (#672)

Gives `createdAt` to every profile in `users` that has none, or a null one.

**Why.** Profiles saved before #462 have no `createdAt`. The app adds one on their next save (#650,
#658), but a profile edited on a phone that is offline at that moment can still send a wrong one,
and the server then refuses the whole edit. Once every profile has `createdAt`, that can't happen.

**What it writes.**

| Profile | After the run |
|---|---|
| No `createdAt`, or `null` | The account's creation date from Firebase Authentication, so an old account keeps its real age for the 7-day vote rule |
| Same, but its account no longer exists in Authentication | The server time, like a new profile |
| Already has a `createdAt` | Unchanged |

Only `createdAt` is written: every other field stays as it is. Each profile is read again inside a
transaction just before the write, so a `createdAt` the app set in the meantime is never replaced.
Running the script twice is safe: the second run finds nothing to do.

### Run it

Install once, from the repository root:

```sh
npm ci --ignore-scripts --prefix firebase/scripts
```

**1. On the emulator first.** Start the emulators with some data, then in another terminal:

```sh
FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099 \
  node firebase/scripts/backfill-created-at.js --project spotted-fd9bf
```

**2. Dry run on the project.** Sign in with an account that has admin access to the project
(`gcloud auth application-default login`), make sure the two `*_EMULATOR_HOST` variables are not
set, then:

```sh
node firebase/scripts/backfill-created-at.js --project spotted-fd9bf
```

It prints how many profiles have no `createdAt`, with their ids, and writes nothing.

**3. Apply.** Same command with `--apply`:

```sh
node firebase/scripts/backfill-created-at.js --project spotted-fd9bf --apply
```

It prints the number of profiles updated. Run the dry run again afterwards: it should find 0.

### Test it

The tests run against the Auth and Firestore emulators, on a demo project:

```sh
npm ci --ignore-scripts --prefix firebase/scripts
firebase emulators:exec --project demo-spotted-scripts --only auth,firestore "npm test --prefix firebase/scripts"
```
