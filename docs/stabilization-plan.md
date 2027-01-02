# Cadence stabilization plan

Branch: `fix/stabilization` (based on `921438c7`). Keep `main` unchanged; no release or version bump in this branch.

## Scope and acceptance criteria

1. **Release and CI:** Fastlane must target `ksisodiya90/cadence-podcasts` and `com.cadence.podcasts`; the signing workflow must pass the actual keystore path. Run debug build, focused unit tests, and lint in CI without release credentials. Keep ARM64 release packaging and enable x86_64 debug testing. Remove stale direct APK version claims.
2. **Playback and search:** removing an absent queue item cannot index past the end; late MediaController futures cannot attach after an activity stops; only the latest discovery search may update the UI.
3. **Downloads:** accept a complete, successful HTTP response only; write to a temporary file beside the destination, validate length when available, close handles and promote on success. Preserve any prior completed file and propagate cancellation. Coordinate per-episode downloads and avoid duplicate records.
4. **Transcription:** serialize local recognition and model install/delete; make status updates atomic; use a safe atomic transcript write; ensure a failed or interrupted model download has no ready marker; avoid silently ignoring foreground-service failures. Test queued work/cancellation on device later.
5. **Privacy:** encrypt existing and new sync passwords/tokens with Android Keystore AES-GCM; exclude settings from OS backup/transfer (re-login may be required after restore). Keep HTTP RSS compatibility for existing users; review opt-in HTTP policy and media-session controller trust in a later security pass.
6. **Backup restore:** validate archive entries, duplicate names, size and SQLite integrity; stage restore before swapping the database on the next process start; preserve and roll back the current database if application fails. Do not overwrite an open Room database.

## Validation

- Run static checks, focused regression tests, `assembleDebug` and `lintDebug` if an Android SDK and dependencies are available.
- Check real playback (rapid start/stop, empty/missing queue item), downloads (HTTP error, partial file, cancellation), concurrent model requests, sync migration/re-login and restore on Android 8 and Android 16.
- Follow up on persisted playback queue, Media3 playback resumption, full backup snapshot consistency, WorkManager process-death recovery and broader UI regression testing. Those are dedicated follow-up efforts, not assumed fixed by this branch.
- Review all changes and CI outcome before merging. Do not publish to Google Play or GitHub Releases during stabilization.

## Validation performed in the development workspace

- Passed all 16 focused JUnit regression tests (4 queue, 5 backup archive, 6 Ktor downloads, 1 concurrent transcription registry). They were compiled directly with Kotlin 2.2.21 and the project's Ktor 3.4.0 JVM artifacts, not through the Android Gradle plugin.
- Parsed GitHub Actions YAML and Android backup XML; `git diff --check` passed.
- Full Android build, Room/Keystore integration and device tests remain unverified: the workspace has no Android SDK and the Gradle wrapper could not download its distribution. Run `./gradlew assembleDebug testDebugUnitTest --tests '*StabilizationTest' lintDebug` in an Android development environment, then exercise restore/re-login and foreground playback/transcription on device.
- Credential migration keeps settings but removes legacy plaintext. If encryption cannot be initialized it clears the affected credentials and disables sync rather than retaining plaintext; users will need to sign in again. OS backups no longer carry the settings DataStore (including appearance settings). Existing HTTP RSS feeds remain supported.
