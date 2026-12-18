<p align="center">
  <img src="app/src/main/res/drawable/spotted_logo.png" width="140" alt="Spotted logo">
</p>

<h1 align="center">Spotted</h1>

<p align="center">Find a lost pet with the people around you.</p>
<p align="center">
  <a href="https://github.com/Swent106/Spotted/actions/workflows/ci.yml">
    <img src="https://github.com/Swent106/Spotted/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI">
  </a>
  <a href="https://sonarcloud.io/summary/new_code?id=Swent106_Spotted">
    <img src="https://sonarcloud.io/api/project_badges/measure?project=Swent106_Spotted&metric=coverage" alt="Coverage">
  </a>
</p>
---

## About

When a pet goes missing, its owner usually searches alone: walking around the block, asking neighbours, taping posters to lampposts. Yet most lost pets do not go far, and someone nearby has often already seen them without knowing anyone was looking.

Spotted turns the people around you into a search network. The owner posts an alert, users nearby are notified, and anyone who sees the animal reports it with a photo and the place they saw it. As sightings come in, the app shows where the pet is most likely to be.

## What you can do

**If your pet is missing**
- Post an alert with its photo, description and the place you last saw it
- Follow sightings as they come in on a map, and confirm or dismiss each one
- See the area where your pet most likely is, based on where it has been seen
- Close the alert when it comes home

**Before your pet gets lost**
- Give it a profile: photos, details, allergies and how to approach it
- Link an NFC tag on its collar, and choose which of your contacts it shows

**If you want to help**
- Get notified when a pet goes missing close to you, within the radius you choose
- Report a sighting by taking a photo, the place and time are filled in for you
- Report an animal that looks lost even when no alert matches it
- Scan the tag of a pet you found: see how to care for it, call its owner, and report where it is
  if it is lost
- Flag sightings that look false, and see what became of each sighting you sent

## Status

| Feature | Status |
|---|---|
| Google sign-in and onboarding (profile, home area, pets) | ✅ Done |
| Pets with several photos, details, edit and delete | ✅ Done |
| Home: your pets and lost pets near you; Map tab | ✅ Done |
| Report your pet missing, share the alert as a link | ✅ Done |
| Report a sighting: GPS or a place on the map, compass direction, photo checked by ML Kit, what the animal was doing | ✅ Done |
| My alert: sightings on a map, confirm or dismiss, likely area | ✅ Done |
| "Pet is home": celebration, close the alert, "How was it found?" | ✅ Done |
| Trust score and votes on false sightings | ✅ Done |
| My sightings: what became of each sighting the user sent | ✅ Done |
| NFC tags: link a tag, scan it to see the pet and reach its owner | ✅ Done |
| Offline: cached alerts, sightings sent once back online, saves that don't wait for the server, offline banner | ✅ Done |
| Notifications in the app and on the phone while the app runs, with preferences | ✅ Done |
| Settings: theme, notifications, sign out, delete account | ✅ Done |
| Thank your helpers (the helpers are picked; the screen is in review) | 🚧 In progress |
| Block and report users (rules and repositories done; screens in progress) | 🚧 In progress |
| Offline: actions that need the server say why they are disabled | 🚧 In progress |
| Smart location estimate (the Gemini prompt is built; the call is in progress) | 🚧 In progress |
| Badges on the helper profile | 🚧 Shown, not counted yet |
| Push notifications with the app closed | 📋 Planned (needs Cloud Functions) |

## Getting started

**Requirements:** Android Studio, JDK 21, Node.js (for the Firebase emulators), Firebase CLI.

1. Clone the repo and open it in Android Studio.
2. Get `google-services.json` from the team (never commit it) and put it in `app/`.
3. Make sure Gradle uses JDK 21 (Settings → Build Tools → Gradle → Gradle JDK).

```bash
./gradlew assembleDebug                      # build a debug APK
./gradlew installDebug                       # install it on the running emulator or phone
./gradlew ktfmtFormat                        # format the code before committing
```

The tests are described in [Testing](#testing).

### Shared alert links (Firebase Hosting)

A shared alert is a link like `https://spotted-fd9bf.web.app/alert/<alertId>`. On a phone with
the app, Android opens it in the app. Otherwise the browser shows a static page from
`firebase/hosting/` that reads no data.

- **Deploy the page** after changing anything in `firebase/hosting/`:
  `firebase deploy --only hosting --project spotted-fd9bf`.
- **Update the fingerprint** if the app is signed with another key. Android only opens links in
  apps whose key is listed in `firebase/hosting/.well-known/assetlinks.json`. Get the key's
  SHA-256 with `keytool -list -v -keystore app/debug.keystore -alias androiddebugkey -storepass android`,
  add it to `sha256_cert_fingerprints`, then deploy.
- **Check it on a phone:** install the app, then run
  `adb shell pm get-app-links com.android.spotted`. The domain should be `verified`. If it isn't,
  run `adb shell pm verify-app-links --re-verify com.android.spotted`.

## Tech stack

| Area | Technologies                                                                                          |
|---|-------------------------------------------------------------------------------------------------------|
| Language | Kotlin 2.4                                                                                            |
| UI | Jetpack Compose, Material 3, Navigation Compose, Coil (images), osmdroid (OpenStreetMap maps)         |
| Architecture | MVVM: Composable views, ViewModels exposing `StateFlow`, repositories behind interfaces               |
| Concurrency | Kotlin Coroutines, `viewModelScope`                                                                   |
| Authentication | Firebase Authentication with Google Sign-In (Credential Manager)                                      |
| Backend | Cloud Firestore (data and photos, offline cache), Firestore security rules, Firebase Hosting (shared links) |
| Testing | JUnit 4, kotlinx-coroutines-test, Compose UI tests, Kaspresso, Robolectric, Mockito (+ mockito-kotlin) |
| Firebase testing | Firebase Emulator Suite (Auth, Firestore), `@firebase/rules-unit-testing` for security rules          |
| CI / quality | GitHub Actions, JaCoCo (coverage), SonarCloud, ktfmt (formatting)                                     |
| Build | Gradle 9.8, Android Gradle Plugin 9.4, JDK 21                                                         |
| Android | minSdk 28, targetSdk 34                                                                               |
| Design & process | Figma, GitHub Projects (Scrum board), Discord                                                         |

## Architecture

Spotted follows **MVVM**, and dependencies point one way:

```
View (Compose) → ViewModel → repository interface (model/) → implementation (data/) → Firebase / Android
```

| Package | What it holds |
|---|---|
| `model/<domain>/` | Plain Kotlin data classes, repository **interfaces** and pure business rules (e.g. `LikelyAreaEstimation.kt`, `TrustScore.kt`, `VoteRules.kt`). No Android or Firebase types. |
| `data/<domain>/` | The implementations: Firestore, DataStore, WorkManager, NFC, GPS, ML Kit, Overpass. The only place that imports Firebase. |
| `ui/<feature>/` | One folder per screen: `<Feature>Screen.kt` (View), `<Feature>ViewModel.kt` and `<Feature>UiState.kt`. Shared composables live in `ui/components/`, colours and fonts in `ui/theme/`. |
| `MainActivity.kt` | The navigation graph. `MainViewModel` picks the first screen (sign-in, onboarding or Home). |

How the pieces fit:

- **No dependency injection framework.** Each ViewModel takes its repositories as constructor
  parameters (interfaces) and builds the real ones in its `companion object { val Factory }`.
  Tests call the constructor with the fakes from `app/src/test/.../model/fakes/`.
- **One state per screen.** A ViewModel exposes a single `StateFlow<<Feature>UiState>`. The View
  is split into `<Feature>Screen(vm)`, which collects the state and navigates, and a stateless
  `<Feature>Content(state, on…)`, which the UI tests target.
- **Repositories never throw.** They return `Result<T>`, run their I/O on `Dispatchers.IO` and
  generate the IDs (`getNewId()`). Dates are epoch millis, never Firebase `Timestamp`s.
- **Firestore holds everything, photos included.** Photos are shrunk and stored as base64 in
  `photos/{id}` documents (under 1 MiB each), not in Firebase Storage. The security rules in
  [`firebase/firestore.rules`](firebase/firestore.rules) mirror the business rules of `model/`
  (e.g. one open alert per pet, vote limits), so a modified client can't bypass them.

The full diagram is in [`docs/architecture/Full Diagram.svg`](docs/architecture/Full%20Diagram.svg).
It shows `main`, the open PRs (dashed boxes, with their number) and the tasks planned on the
board (pink), so it also shows what comes next. Its editable source is
[`architecture.excalidraw`](docs/architecture/architecture.excalidraw): open it in
https://excalidraw.com, update it when a PR changes a screen, a ViewModel or a repository (the PR
template asks), then export the SVG again. The rules every contribution follows are in
[`AGENTS.md`](AGENTS.md).

How the app works offline (what syncs later, what is greyed out, the conflict rules, how to test
it and how to add an offline action) is in [`docs/offline.md`](docs/offline.md).

## Key components

| Component | What it does | Where |
|---|---|---|
| Sign-in and profile | Google sign-in with Credential Manager, onboarding (profile, home area, alert radius, pets) | `auth`, `user`, `ui/authentification`, `ui/personalinfo` |
| Pets | Pet profiles with several photos, details (age, sex, size, allergies, behaviour), edit and delete. An edit sends only the changed fields. | `Pet`, `ui/addpets`, `ui/editpet`, `ui/petprofile` |
| Alerts | Report a pet missing, share the alert as a link, close it when the pet is home. `openPetAlerts/{petId}` guarantees one open alert per pet. Alert detail shows the last seen place and the sightings, which other users can flag as false (map first with the likely area in review, #609). | `Alert`, `ui/report`, `ui/alertdetail` |
| Pet is home | When the owner marks the pet as found: a celebration screen, then the optional "How was it found?" form, saved on the alert | `Alert`, `ui/myalert` (`FoundForm…`, `PetHomeCelebration.kt`) |
| Sightings | Report a sighting with GPS (or a place picked on the map), time, compass direction, what the animal was doing, and a photo checked on the phone by ML Kit (animal detected, species pre-filled). Impossible sightings are refused. | `sighting`, `photo`, `ui/sighting` |
| My sightings | Each sighting the user sent, and what became of it (waiting, confirmed, not the owner's pet, hidden by votes, pet home…) | `sighting`, `ui/mysightings` |
| My alert and likely area | The owner sees the sightings on a map and in a list, confirms or dismisses them, and sees the area where the pet most likely is (`LikelyAreaEstimation`, from the confirmed sightings and the time since). Nearby places from OpenStreetMap (Overpass) are ready for the smart location estimate, which isn't wired yet. | `sighting`, `places`, `smartlocation`, `ui/myalert` |
| Trust and votes | Each helper has a trust score from confirmed and false sightings. Other users can flag a false sighting; enough votes hide it, and the owner can restore it. | `trust`, `vote`, `ui/vote`, `ui/profile` |
| Moderation | Blocked users' alerts are hidden from Home; blocking and reporting are enforced by the rules (screens in progress, #415) | `moderation` |
| Thanks | After the pet is home, the owner picks which helpers to thank, among those with a confirmed sighting (screen in review, #468) | `thanks`, `ui/thanks` |
| NFC tags | Link an NFC tag to a pet; anyone who scans it sees how to care for the pet and how to reach the owner | `tag`, `ui/linktag`, `ui/scantag` |
| Notifications | A pet lost near the user's home, a new sighting on the user's alert, a thanks received. Shown in the app and as Android notifications while the app runs, filtered by the user's preferences (push with the app closed is planned). | `notification`, `ui/notifications` |
| Offline | Recent alerts stay readable from the Firestore cache. A sighting reported offline is saved on the phone and sent by WorkManager once back online. Saves return as soon as the phone has them, and Firestore sends them later; a write the server refuses is reported afterwards (`WriteRejectionReporter`). A banner shows when the phone is offline. | `network`, `sync`, `sighting` (`PendingSighting…`), `ui/components/OfflineBanner.kt` |
| Settings | Theme (light, dark, system), notification preferences, sign out, delete the account | `settings`, `ui/settings` |

`model/` and `data/` share the same domain folder names (e.g. `model/tag/` and `data/tag/`).

## Testing

| Suite | Where | What it covers | Command |
|---|---|---|---|
| Unit | `app/src/test/` | ViewModels, pure rules and fakes, on the JVM (Robolectric for a few Compose tests) | `./gradlew testDebugUnitTest` |
| Instrumented | `app/src/androidTest/` | Compose screens (`…Content`), Firestore repositories against the emulator | see below |
| End-to-end | `app/src/androidTest/.../e2e/` | Whole user flows through the real app, several accounts, Firebase emulators | see below |
| Security rules | `firebase/firestore.rules.test.js` | Every Firestore rule, including the attacks it must refuse | see below |
| Admin scripts | `firebase/scripts/*.test.js` | The one-off maintenance scripts ([`firebase/scripts/README.md`](firebase/scripts/README.md)), against the emulators | see below |

Instrumented and end-to-end tests need an emulator or a phone (`adb devices`) **and** the
Firebase emulators. CI runs them the same way:

```bash
firebase emulators:exec --project spotted-fd9bf --only auth,firestore \
  "./gradlew testDebugUnitTest connectedDebugAndroidTest jacocoTestReport"

# Only the end-to-end tests
firebase emulators:exec --project spotted-fd9bf --only auth,firestore \
  "./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.package=com.android.spotted.e2e"

# Security rules tests
npm ci --prefix firebase
firebase emulators:exec --project demo-spotted-rules --only firestore "npm test --prefix firebase"

# Admin scripts tests
npm ci --prefix firebase/scripts
firebase emulators:exec --project demo-spotted-scripts --only auth,firestore "npm test --prefix firebase/scripts"

# Before opening a PR
./gradlew check ktfmtCheck
```

`jacocoTestReport` writes the coverage report to `app/build/reports/jacoco/jacocoTestReport/`. SonarCloud reads it
on every push. We aim for 95 % line coverage or more; neither CI nor a coverage rule enforces it.

**End-to-end tests**

| Test | Flow | Epic |
|---|---|---|
| `MainUserFlowTest` | Sign in → create the profile → add pets and see them on Home → report one missing → report a sighting → sign out | Find my lost pet, Account & pets |
| `OwnerFlowTest` | Two users: the owner reports a pet missing → a passer-by sees the alert on Home and reports a sighting → the owner confirms it in My alert and marks the pet as home ("Milo is home!" shows, then the owner tells how it was found) → the passer-by no longer sees the alert | Find my lost pet, Trust & community |
| `CommunityFlowTest` | Two users: a passer-by reports two sightings on an owner's alert → the owner finds them in Notifications from the bell → confirms one and dismisses the other → the passer-by's trust counts only the confirmed one | Trust & community |
| `TagScanFlowTest` | Two users: the owner links an NFC tag to their pet from its profile → a passer-by scans an unknown tag (not found), then the pet's tag (pet shown, not lost) → the owner reports the pet missing → the passer-by scans again and is offered "Report a sighting" | Pet identity (NFC tags) |

Emulators have no Google account chooser, GPS or NFC: [`EndToEndTest`](app/src/androidTest/java/com/android/spotted/utils/EndToEndTest.kt)
replaces them through test seams (`CredentialManagerProvider`, `LocationRepositoryProvider`,
`NfcTagProvider` with `FakeNfc`). Everything else goes through the real screens, ViewModels and
Firebase emulators.

## Releases

The APK to install on a phone is on the [Releases](https://github.com/Swent106/Spotted/releases)
page. It is built by GitHub Actions, never on a laptop. Every push to `main` also builds a debug
APK, available as an artifact of the
[Build APK](https://github.com/Swent106/Spotted/actions/workflows/apk.yml) workflow.

To publish a release, tag `main` and push the tag; the same workflow attaches the APK it builds
(`spotted-<tag>.apk`) to a new release:

```
git tag v1.0-m3
git push origin v1.0-m3
```

## Contributing

Read [`AGENTS.md`](AGENTS.md) first: it holds the coding standards, the architecture rules and
the workflow, for humans and AI agents alike.

1. **Take an issue** from the [Scrum board](https://github.com/orgs/Swent106/projects/1) and
   assign it to yourself.
2. **Branch** from an up-to-date `main`: `<type>/<issue>-<short-description>`, e.g.
   `fix/57-map-marker-offset` ([Branch naming](https://github.com/Swent106/Spotted/wiki/Branch-Naming-Conventions)).
3. **Commit** with [Conventional Commits](https://github.com/Swent106/Spotted/wiki/Commit-Conventions):
   `feat(map): add the Map tab`, 50 characters at most. Credit the AI agent with a
   `Co-authored-by:` trailer, and put the AI acknowledgment comment at the top of every source
   file it helped write.
4. **Open a PR** with the [template](.github/pull_request_template.md): what, why, how to test,
   results of the tests. Keep it small and about one issue.
5. **Get it reviewed.** A reviewer claims the PR with `TAKEN`
   ([Team workflow](https://github.com/Swent106/Spotted/wiki/Team-Workflow#claiming-a-pr-review),
   [Code review](https://github.com/Swent106/Spotted/wiki/Code-Review)). AI agents review with
   the [`review-checklist`](.github/skill/review-checklist/SKILL.md) skill.
6. **Done** means the [Definition of done](AGENTS.md#definition-of-done) is met: CI green,
   coverage kept, `./gradlew check ktfmtCheck` passing, and the PR merged into `main`.

## Links

- Figma mockups, page **M3**: https://www.figma.com/design/Bb3hpy0YXe1jnjbBdt3Puk/Spotted-%E2%80%94-App-Screens?node-id=0-1
- Architecture diagram: [`docs/architecture/Full Diagram.svg`](docs/architecture/Full%20Diagram.svg)
- Offline guide: [`docs/offline.md`](docs/offline.md)
- Wiki: https://github.com/Swent106/Spotted/wiki
- Scrum board: https://github.com/orgs/Swent106/projects/1


---

Coursework for CS-311 Software Enterprise (SwEnt), EPFL.