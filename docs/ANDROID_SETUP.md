# Android build & setup

Everything needed to open this repo in Android Studio and get both apps onto a
phone. Read this once, in order.

## 1. What you need installed

| Thing | Version | Why |
|---|---|---|
| **Android Studio** | Ladybug or newer | Brings its own JDK; do not install a separate JDK unless you want CLI builds |
| **Android SDK Platform 35** | API 35 | `compileSdk = 35` in both apps |
| **Android SDK Build-Tools 35** | 35.x | Default for API 35 |
| **JDK 17** | 17 | `sourceCompatibility = VERSION_17`. Android Studio bundles one (JBR 17/21) — use it |
| **A device or emulator** | API 26+ | `minSdk = 26` |

Android Studio writes `local.properties` (the SDK path) for you the first time
you open the project. That file is gitignored — it is machine-specific.

## 2. Open the project

1. Android Studio → **Open** → select the `SubTrackBH` folder (the one with
   `settings.gradle.kts`). Do **not** open `app/` or `subscriber-app/` directly.
2. Wait for Gradle sync. The first sync downloads Gradle 8.11.1 and every
   dependency; on a slow connection that is 5–15 minutes.
3. If sync asks to "Use Gradle 9.4.1" or offers to upgrade the wrapper, **decline**.
   The wrapper is pinned to Gradle 8.11.1 on purpose — see §5.

### Toolchain versions (pinned, do not bump casually)

| Component | Version | File |
|---|---|---|
| Gradle | 8.11.1 | `gradle/wrapper/gradle-wrapper.properties` |
| Android Gradle Plugin | 8.7.3 | `build.gradle.kts` |
| Kotlin | 2.1.0 | `build.gradle.kts` |
| KSP | 2.1.0-1.0.29 | `build.gradle.kts` |
| compileSdk / targetSdk | 35 | both app modules |
| minSdk | 26 | both app modules |

## 3. Firebase (optional — the apps build without it)

Both apps declare `com.google.gms.google-services`, but the plugin is applied
**only when `google-services.json` exists**. That file is gitignored because it
carries your Firebase project id and API key.

Without it:

* the project **builds and runs**;
* cloud sync, Firestore and push notifications are disabled;
* every cloud call fails with a readable message instead of crashing.

With it:

* cloud sync and FCM push switch on automatically — no code change.

### To enable Firebase

1. <https://console.firebase.google.com> → create (or open) the SubTrack BH project.
2. **Project settings → Your apps → Add app → Android.**
3. Package name:
   * admin app: `com.leo.subtrackbh`
   * subscriber app: `com.leo.subtrackbh.subscriber`
4. Download `google-services.json` and place it at:
   * `app/google-services.json`
   * `subscriber-app/google-services.json`
5. Sync again. The warning in the Gradle output disappears.

### Google Sign-In (subscriber app)

Google Sign-In needs the **SHA-1** of the debug keystore registered in the
Firebase project, plus the web client ID from `google-services.json`:

```bash
./gradlew :subscriber-app:signingReport   # or:
keytool -keystore ~/.android/debug.keystore -list -v -alias androiddebugkey \
        -storepass android -keypass android
```

Add that SHA-1 under **Project settings → Your apps → Add fingerprint**, then
download a fresh `google-services.json`.

## 4. Build and run

```bash
./gradlew :app:assembleDebug              # admin app
./gradlew :subscriber-app:assembleDebug   # subscriber app
./gradlew :core:testReleaseUnitTest       # billing rule unit tests
```

APKs land in `app/build/outputs/apk/debug/` and
`subscriber-app/build/outputs/apk/debug/`.

To install on a phone over USB: enable Developer options → USB debugging, then
`./gradlew :subscriber-app:installDebug`.

## 5. Why Gradle 8.11.1 and not 9.x

The wrapper originally pointed at Gradle 9.4.1 while the Android Gradle Plugin
is 8.7.3. AGP 8.7 requires Gradle **8.9 or newer** and was never released
against Gradle 9; Gradle 9 removed APIs AGP 8.7 uses, so a 9.x wrapper fails at
configuration time with errors that look nothing like a version problem.

8.11.1 is inside the 8.x line AGP 8.7.3 was tested against. If you ever upgrade
AGP to 8.13+ or 9.x, move the wrapper with it — never the other way round.

## 6. The `backend/` module

`settings.gradle.kts` includes `:backend`, a standalone Ktor service. It is
**not** used by the Android apps or by `web/` (the Next.js app talks to Supabase
directly). If it ever blocks a sync, comment its line out of
`settings.gradle.kts` — nothing in the Android build depends on it.

## 7. Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `File google-services.json is missing` | The plugin was applied without the file | Add the file (§3), or confirm the conditional-apply block is still at the bottom of both `build.gradle.kts` files |
| `Minimum supported Gradle version is 9.x` | Wrapper was upgraded but AGP was not | Put the wrapper back to 8.11.1 (§5) |
| `SDK location not found` | No `local.properties` | Open the project in Android Studio once; it writes the file |
| Sync takes forever / fails on download | First-run dependency download | Let it finish; check the internet connection, not the code |
| `Unsupported class file major version` | JDK too old | Use the JDK bundled with Android Studio (Settings → Build Tools → Gradle → Gradle JDK) |
| App installs but shows no data | Firebase not configured | Expected without `google-services.json` (§3). Local Room data still works |