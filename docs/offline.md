<!-- Portions of this document were generated with the help of Claude (Anthropic). -->

# Offline mode

Pets get lost where the signal is bad, so the app keeps working offline. Every action either works
offline and syncs later, or is greyed out with a short reason. Tracked in #620.

Some rows below depend on PRs that are still open. They say so: "(once #624 is merged)" or
"(once #659 is merged)". Remove the note when the PR is merged.

## How it works

- **Firestore keeps every write on the phone** and sends it when the network is back, in order,
  even after the app is closed. Screens that observe the data update at once.
- **Repositories don't wait for the server.** They write with `startWrite` in
  [`data/sync/FirestoreWrites.kt`](../app/src/main/java/com/android/spotted/data/sync/FirestoreWrites.kt),
  which returns as soon as the phone has the write, so a save never hangs on "Saving…". Two
  writes use `writeAndWaitBriefly` instead, because the user must see a refusal: creating the
  profile at sign-up, and sending a sighting online. It waits at most 10 seconds, then leaves the
  write to Firestore like `startWrite`.
- **If the server refuses a write later**, Firestore undoes it on the phone and the refusal goes
  to `WriteRejectionReporter`. The app-wide banner says what was refused (once #659 is merged;
  until then the refusal is only logged).
- **Sightings have their own queue on the phone** (`PendingSightingRepository`, a file), sent by
  `PendingSightingSendWorker` (WorkManager, only with a network connection). A sighting carries a
  photo the phone has to check and compress first, which is why it doesn't go through Firestore's
  queue directly.
- **Photos are Firestore documents** (`photos/{id}`, written by `PhotoRepositoryFirestore` with
  `startWrite`), so they sync like the rest: a pet added offline with 2 photos keeps both, in
  order, once back online.
- **Lists read the cache offline.** Home and the Map tab show the alerts last loaded
  (`getCachedOpenAlertsNear`), and the banner says the phone is offline.
- **The app-wide banner counts what is waiting** (`SyncStatusRepository`): your pets, alerts and
  profile not on the server yet, plus queued sightings (once #659 is merged; until then it only
  says "You're offline").
- **Actions the server must decide are greyed out offline**, with a short reason under the button.
  Their ViewModel observes `NetworkMonitor.observeOnline`, so the button turns back on when the
  network is back, without leaving the screen.

## Every screen offline

| Action | Offline |
|---|---|
| Add or edit a pet, with photos | Works, syncs later |
| Edit your profile, change or remove your profile photo | Works, syncs later |
| Report a pet missing | Works, syncs later (once #624 is merged; until then it needs a connection) |
| Mark a pet as found | Works, syncs later (once #624 is merged; until then it needs a connection) |
| Report a sighting | Works, queued and sent later |
| Dismiss a sighting in My alert | Works, syncs later |
| Send thanks, vote on a sighting, link an NFC tag, delete a pet | Greyed out with a reason |
| Confirm ("It's my pet") or restore a sighting in My alert | Greyed out with a reason: it changes the helper's trust score on the server |
| Nearby alerts on Home, Map tab | Shows the last saved data |

## Conflict rules

The Firestore rules ([`firebase/firestore.rules`](../firebase/firestore.rules)) decide when a
change reaches the server:

| Conflict | Rule |
|---|---|
| Two alerts for the same pet | The first to reach the server wins (the `openPetAlerts/{petId}` lock), the second is refused |
| Alert closed on one phone, last seen moved on another | Closed wins: changes to a closed alert are refused |
| Two last seen updates | Only a newer time is kept: an older sighting can't move the pet back |
| Pet edited on two phones | Field by field (only the changed fields are sent), the last save wins |

## Manual test (airplane mode)

Use two phones, A and B, signed in to two accounts. Before each test, check that the app is synced
(no banner while online).

1. **Add a pet offline.** On A, airplane mode on. Add a pet with 2 photos. The pet shows at once,
   and the banner says "You're offline · 1 change will be sent later" (once #659 is merged; until
   then "You're offline"). Airplane mode off: the banner says "Sending…", then disappears. Close
   and reopen the app: the pet and both photos are still there.
2. **Edit offline.** On A, offline, rename a pet and change your profile. The banner counts 2
   changes (once #659 is merged). Back online, both are saved.
3. **Report missing offline** (once #624 is merged). On A, offline, report a pet missing. The
   alert shows on A at once. Back online, B sees the alert on the map.
4. **Mark as found offline** (once #624 is merged). On A, offline, mark that pet as found. Back
   online, the alert is gone from B's map.
5. **Sighting offline.** On B, offline, report a sighting of A's pet. Back online, A gets the
   sighting.
6. **Greyed out.** Offline, open Thanks, a vote, Link a tag, Delete pet, and "It's my pet" in My
   alert: each is greyed out with a reason, and turns back on when the network is back, without
   leaving the screen.
7. **Conflict** (once #624 and #659 are merged). Use one account on A and B. Both offline, report
   the same pet missing on each. Put A online, then B. Only one alert exists, and B's banner says
   the change to an alert was refused.
8. **Never stuck.** Offline, open every screen: no spinner that never ends.

## Adding an offline action

1. Write with `startWrite` (or a batch inside it). Use `writeAndWaitBriefly` only when the user
   must see a refusal (see above). A write that has to wait for the server can't work offline:
   grey the action out (step 3) and add the function to `ALLOWED` in
   [`NoAwaitedWritesTest`](../app/src/test/java/com/android/spotted/data/sync/NoAwaitedWritesTest.kt)
   with the reason. That test fails on any other write that waits.
2. If the server must decide (counts, ownership), put the check in `firebase/firestore.rules`, with
   a rules test in `firebase/firestore.rules.test.js`.
3. If the action can't work offline, grey it out with a reason, as `ThanksViewModel` does
   (`isOffline` in the state, `offlineReason` shown under the button).
4. Test it offline against the Firebase emulators with the helpers of
   [`utils/OfflineFirestore.kt`](../app/src/androidTest/java/com/android/spotted/utils/OfflineFirestore.kt)
   (`whileOffline`, `returnsWithoutWaitingForServer`).
5. Add a row to the table above.
