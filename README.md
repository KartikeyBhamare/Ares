# Ares

A workout tracker for a home routine built on resistance bands. It's a native Android app
(Kotlin + Jetpack Compose). Until Firebase is set up, workouts are saved on the phone. Once it
is, they're saved under your Google account, so they survive reinstalls and follow you to a new
phone; anything already on the phone is uploaded the first time you sign in.

- Monday Push, Tuesday Pull, Wednesday Legs, Thursday and Friday Full Body (all with core work);
  the weekend is rest days with a 10K-step walk. Exercises are 3 sets of 12, except the plank
  and mountain climbers, which are 3 holds of 30 seconds.
- Tap a set to tick it off. It records the planned reps with the band you used last time, then
  starts a 60-second rest timer (+15 s or Skip). Tapping a timed set starts its countdown
  instead; tap again or press Done to stop early and keep the time you held.
- Long-press a set to change its reps, seconds or band. It shows what you did last time.
- Finishing a day shows a summary with your streak (days in a row you trained).
- Swipe sideways or tap a day to move around; **Today** jumps back. Past days are read-only
  until you press **Edit**, so you can fill in a missed set.
- Two tabs at the bottom: **Workout** (today's plan) and **Progress** (current and best streak,
  workouts and sets logged, this week's chart, a 12-week grid, and every day you trained with
  reps and bands).
- Dark look with a volt-green accent, Barlow type, and a dumbbell "A" app icon that the splash
  screen also shows.

The plan lives in `android/app/src/main/java/com/kartikey/ares/data/WorkoutPlan.kt`.

## Project layout

| Path | What it is |
|---|---|
| `android/` | The Android app (`./gradlew assembleRelease` builds it) |
| `firestore.rules` | Firestore security rules: each person can only reach their own data |
| `.github/workflows/android.yml` | Builds and tests the app, then uploads the APK |
| `export.html` | One-off page that saves the old web version's history to a file |
| `index.html`, `manifest.json`, `sw.js`, `icon.svg` | The old web version; to be removed once history is moved |

## One-time setup

The app needs a Firebase project, and a fixed signing key that GitHub Actions signs every build
with. Without that key, Google sign-in fails and new builds won't install over old ones.

### 1. Create the signing key

On any computer with Java installed:

```bash
keytool -genkeypair -v -keystore ares-release.jks -alias ares -keyalg RSA -keysize 2048 -validity 10000
```

Keep `ares-release.jks` and its password somewhere safe, outside this repository. If it's lost,
future builds can't update the installed app.

Get its SHA-1 fingerprint (Firebase asks for it in step 2):

```bash
keytool -list -v -keystore ares-release.jks -alias ares
```

### 2. Set up Firebase

In the [Firebase console](https://console.firebase.google.com):

1. **Create a project** (any name, for example "Ares"). Analytics isn't needed.
2. **Add an Android app** with package name `com.kartikey.ares` and the SHA-1 from step 1.
   Download the `google-services.json` it gives you. Don't commit it: this repository is public.
3. **Authentication → Get started → Sign-in method → Google → Enable**, then save.
4. **Firestore Database → Create database** in production mode, in a location near you.
   Then open the **Rules** tab, replace everything with the contents of `firestore.rules`, and
   **Publish**.

### 3. Add the GitHub secrets

In this repository on GitHub: **Settings → Secrets and variables → Actions → New repository secret**.

| Secret | Value |
|---|---|
| `GOOGLE_SERVICES_JSON` | The whole contents of `google-services.json` |
| `ARES_KEYSTORE_BASE64` | `ares-release.jks` as base64: `base64 -w0 ares-release.jks` (macOS: `base64 -i ares-release.jks`) |
| `ARES_KEYSTORE_PASSWORD` | The keystore password |
| `ARES_KEY_ALIAS` | `ares` |
| `ARES_KEY_PASSWORD` | The key password (the same as the keystore password unless you chose otherwise) |

### 4. Build and install

Every push to `main` builds the app. To build by hand: **Actions → Build Ares Android → Run
workflow**. When it finishes, download **Ares-apk** from the run's page, unzip it, and open
`app-release.apk` on your phone.

## Installing over USB (Windows)

`android/install.cmd` installs Ares on a phone plugged into your PC. It doesn't need Android
Studio: the first time, it downloads Google's `adb` tool (about 7 MB).

1. On the phone, turn on **Developer options** (Settings → About phone → tap **Build number**
   seven times), then turn on **USB debugging**. Plug it in and allow USB debugging when asked.
2. Download the APK (from the **Ares-apk** artifact of a GitHub Actions run, or a file Claude
   sends) into your Downloads folder.
3. Double-click `android/install.cmd`. It installs the newest Ares APK in Downloads and opens
   the app. You can also drop an `.apk` file onto `install.cmd`.

To build on your own computer instead, install Android Studio, put `google-services.json` in
`android/app`, create `android/keystore.properties` (`storeFile`, `storePassword`, `keyAlias`,
`keyPassword`), and run `.\install.cmd -Build` in the `android` folder. Both files are kept out
of git.

## Moving history from the old web version

The web version kept workouts only in the browser it ran in.

1. In that same browser (or the installed web app), open `export.html` on the site where Ares
   is hosted, for example `https://your-ares-site.vercel.app/export.html`. Tap **Download backup file**.
2. In the Android app, sign in, open **Progress**, scroll to Account, tap **Import old history** and pick the file.

Importing adds to what's already saved and never removes anything, so importing twice is safe.

The export page also reads the older web version's history (`workoutlog.v2`, with the daily walk
and core work), so it has to be opened on the site that version ran on.

If the new app is installed as an update over an old Android build of Ares signed with the same
key, it finds that build's history and imports it automatically after you sign in.

## Building locally

Needs JDK 17 or newer and the Android SDK (set `sdk.dir` in `android/local.properties`, or
`ANDROID_HOME`).

```bash
cd android && ./gradlew testDebugUnitTest assembleDebug
```

Put `google-services.json` in `android/app/` to build a version that can sign in. Without it the
app builds but shows a setup message. The screen tests save pictures of each screen to
`android/app/build/screenshots/`.
