# Ares: notes for Claude

Ares is a native Android workout tracker (Kotlin + Jetpack Compose) in `android/`. Workouts are
saved on the phone, or in Firebase (Firestore + Google sign-in) when `google-services.json` is
present. The root `index.html`, `manifest.json`, `sw.js` and `icon.svg` are the old web version.

This repository is **public**: never commit `google-services.json`, `keystore.properties`, `*.jks`
or passwords. They're in `android/.gitignore`.

## After every code change

Do all of these, in order, without being asked:

1. **Test:** in `android/`, run `.\gradlew.bat testDebugUnitTest` (`./gradlew` on Linux/macOS).
   Fix failures before going on. Screen tests save pictures to `app/build/screenshots`; look at
   the ones for screens you changed.
2. **Build:** `.\gradlew.bat assembleRelease`. The APK is `app/build/outputs/apk/release/app-release.apk`.
3. **Install on the phone over USB**, when one is connected (`adb devices` lists a `device`):
   ```powershell
   $adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
   & $adb install -r app\build\outputs\apk\release\app-release.apk
   & $adb shell am start -n com.kartikey.ares/.MainActivity
   ```
   `-r` keeps the app's data. **Never uninstall Ares without asking**: workouts that aren't
   synced live only on the phone. Use `adb exec-out screencap -p` to check the change on the
   phone. With no phone connected (for example in a cloud session), skip this step and say so.
4. **Commit and push to GitHub:** `main` is the only working branch. Commit there with a short
   message that says what changed for the user, then `git push origin main`. Don't create other
   branches or pull requests unless asked, and don't commit build output or the private files
   above.

## Signing and Firebase files (first build on a new computer)

The release build must be signed with the Ares key, or it won't install over the existing app
and Google sign-in fails. Its SHA-1 is `9C:CE:DD:70:48:1F:F2:CB:A3:13:9C:E0:29:52:57:E1:90:9D:EE:8A`;
check with `apksigner verify --print-certs` and stop if it differs.

- `android/app/google-services.json`: copy from the user's Downloads folder.
- `android/keystore.properties`:
  ```properties
  storeFile=<path to ares-release.jks, with forward slashes>
  storePassword=<ARES_KEYSTORE_PASSWORD>
  keyAlias=ares
  keyPassword=<same as storePassword>
  ```
  `ares-release.jks` and `ares-signing-secrets.txt` (which holds the password) are in the user's
  Downloads folder. Never print the password.

GitHub Actions has the same files as secrets (`GOOGLE_SERVICES_JSON`, `ARES_KEYSTORE_*`) and
builds the APK on every push to `main`. Pushes to `main` also redeploy the old web
version on Vercel.

## Project notes

- Build: AGP 9.5.3 with built-in Kotlin, Gradle 9.9.4, compileSdk 37.1, minSdk 26, JDK 17+.
- Each person builds their own weekly plan in the app (empty to start). The plan model and its
  saved format are `data/WorkoutPlan.kt`; the log model and helpers are `data/WorkoutLog.kt`.
  Tests use `SamplePlan` (in `app/src/test`) for a full week.
- Storage: `LocalWorkoutStore` (JSON file on the phone) or `FirestoreWorkoutStore`
  (`users/{uid}/days/{yyyy-MM-dd}`), chosen in `AresViewModel`.
- Tests: Robolectric + Compose UI tests in `app/src/test`.
- `android/install.cmd` installs the newest Ares APK from Downloads over USB (`-Build` builds first).
- Plan builder: the app (`data/PlanBuilder.kt`) posts the person's text with their Firebase ID token
  to `api/plan.ts`, a Vercel function in the `ares-workout-log` project that calls the Gemini API
  (free tier, `DEFAULT_MODEL`; `GEMINI_MODEL` overrides it). Firebase AI Logic isn't used: it
  requires App Check, which sideloaded APKs can't pass. The function's settings (`GEMINI_API_KEY`,
  `FIREBASE_PROJECT_ID`, `ALLOWED_EMAILS`) live only in Vercel; never put them in the repository.
  After changing `api/` or `tests/`, run `npm test` and `npm run typecheck` in the repository root
  as well. After pushing, check the Vercel deploy is ready: a broken function deploy also takes
  down the old web version.
- "Ask Claude" (`data/ClaudeHandoff.kt`) shares the week to the person's Claude app
  (`com.anthropic.claude`) and reads Claude's JSON reply back from the clipboard. Ares must never
  call Claude with the person's Claude subscription; that would break Anthropic's terms.
