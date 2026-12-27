# Jimi HSK 1

Native Android, Kotlin and Jetpack Compose. The existing application ID and visual identity are retained. The bundled curriculum and stroke data work without sign-in.

## Build locally

Install JDK 21 and Android SDK 36.1 (including Android SDK Build Tools 36) as specified by the project's Gradle configuration. Use the Gradle wrapper.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

If AI Studio supplies the root `debug.keystore`, the original debug signing configuration is used. Otherwise Gradle uses its ordinary local debug keystore. Do not commit signing keys or App Check debug tokens. Supply release signing credentials through the existing environment variables.

For Google Sign-In, Firestore and the Tutor, configure your Firebase project with the existing Android application ID. Register the certificate fingerprints for the exact signing keys being used; enable Google authentication and AI Logic, obtain an updated `app/google-services.json` containing OAuth client information, and configure App Check and the named Firestore database. The app remains available in guest mode without this configuration. Keep AI Studio's generated config and signing integration if working there.

**Deploy the updated Firestore rules to the configured named database before testing account sync on this branch.** Do not deploy to production blindly: run emulator tests, review the rules, then use a staging Firebase project. The older client does not understand reset markers or operation receipts; upgrade all participating clients before production rollout.

## Sync behavior and migration

Guest and legacy pre-account learning data remains in the original device-local preferences. Account profiles are isolated by Firebase UID. Sign in from Profile; after the first successful sync, an empty account can explicitly import guest progress. Do not import another person's guest data. Guest data remains available after signing out.

A per-account durable journal tracks the acknowledged snapshot and pending operation. Transactions apply a delta relative to that baseline and store a per-installation receipt to make retries idempotent. Concurrent bookmark removals propagate; explicit reset changes the reset generation, so stale clients cannot restore the old learning progress. An explicit reset on another device can discard unsynced edits from the previous generation. Reminders and theme are device-specific. Account journals and scoped preferences are excluded from Android's existing backup allow-lists; guest preferences can be backed up by Android.

Study time measures foreground learning-screen activity with a two-minute interaction timeout, not an estimate based on completed quizzes. Older version history has no exact duration and cannot be retroactively converted into time. Lesson completion requires 60% correct; existing completed lessons remain intact.

## Verification

```sh
npm install
npm test
```

The test command uses a demo emulator project and never deploys rules. Before merging, test sign-in/out, two accounts on a shared device, two devices with concurrent changes, offline learning and reconnection, interrupted sync, reset, account deletion, API 24/25, rotation, TTS errors and AI Tutor connectivity on real hardware. Complete the Google Play external account-deletion link and Data safety information before release.

## Data and attribution

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). The project does not grant a new license to existing app code or assets.
