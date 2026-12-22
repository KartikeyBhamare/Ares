# Ares

A workout tracker for your own routine, with band training in mind. It's a native Android app
(Kotlin + Jetpack Compose). Until Firebase is set up, workouts are saved on the phone. Once it
is, they're saved under your Google account, so they survive reinstalls and follow you to a new
phone; anything already on the phone is uploaded the first time you sign in.

- You build your own weekly plan: tap **Add exercise** on any day and give it a name, sets, and
  reps or a time (for holds like a plank). Each weekday's plan repeats every week. The pencil
  on an exercise edits or removes it; the pencil by the day's title names the day ("Push day").
  A day with nothing on it is a rest day. New installs start with an empty plan.
- Or write the whole week at once: paste the routine you follow ("Mon: push-ups 3x12, plank
  3x30s ...") or describe what you want ("bands only, 3 days a week"), and Gemini turns it into
  the plan. You check it day by day before it replaces yours. Open it from an empty Workout tab
  or from **Settings > Your data**. It needs Google sign-in and the server set up (below).
- Or tap **Ask Claude** to use your own Claude app and plan: Ares hands your week to the Claude
  app with instructions, you send it and tap **Copy** under Claude's reply, and Ares picks the plan
  up from the clipboard when you come back (or tap **Paste Claude's reply**). Ares never talks to
  Claude itself, so nothing is billed beyond your Claude plan.
- Tap a set to tick it off. It records the planned reps with the band you used last time, then
  starts a 60-second rest timer (+15 s or Skip). Tapping a timed set starts its countdown
  instead; tap again or press Done to stop early and keep the time you held.
- Long-press a set to change its reps, seconds or band. It shows what you did last time.
- Finishing a day shows a summary with your streak (days in a row you trained).
- Swipe sideways or tap a day to move around; **Today** jumps back. Past days are read-only
  until you press **Edit**, so you can fill in a missed set.
- Three tabs at the bottom: **Workout** (today's plan), **Progress** (current and best streak,
  workouts and sets logged, this week's chart, a 12-week grid, and every day you trained with
  reps and bands) and **Settings** (your account and sign-out, a summary of what's saved, and
  **Delete history**, which wipes every logged set and keeps the plan).
- Each weekday has its own card colour: brick, cobalt, emerald, violet, amber, ocean and rose.
- Dark look with a volt-green accent, Barlow type, and a dumbbell "A" app icon that the splash
  screen also shows.

The plan model is in `android/app/src/main/java/com/kartikey/ares/data/WorkoutPlan.kt`. Each
person's plan is saved with their workouts: in `plan.json` on the phone, or at
`users/{uid}/plan/weekly` in Firestore.

## Project layout

| Path | What it is |
|---|---|
| `android/` | The Android app (`./gradlew assembleRelease` builds it) |
| `firestore.rules` | Firestore security rules: each person can only reach their own data |
| `api/plan.ts` | Server function on Vercel that builds a plan from text with Gemini |
| `tests/`, `package.json` | Tests and packages for that function (`npm test`, `npm run typecheck`) |
| `.github/workflows/android.yml` | Builds and tests the app, then uploads the APK |
| `index.html`, `manifest.json`, `sw.js`, `icon.svg` | The old web version, no longer used |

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

## Plan builder (Gemini)

The app sends the person's text, with their Firebase sign-in, to `api/plan.ts`. That's a server
function on Vercel (the `ares-workout-log` project, redeployed on every push to `main`) at
`https://ares-workout-log.vercel.app/api/plan`. The function checks the sign-in, asks Gemini
(`gemini-3.6-flash` on the Gemini API's free tier, falling back to other free Gemini models when it's busy) for the plan in a fixed JSON shape, and returns
it in the app's format. The app checks every value again before showing it. The Gemini key stays
on the server; it is never in the app or this repository.

Set these in Vercel: **ares-workout-log > Settings > Environment Variables**, then redeploy.

| Name | Value |
|---|---|
| `GEMINI_API_KEY` | A free Gemini API key from Google AI Studio: https://aistudio.google.com/apikey |
| `FIREBASE_PROJECT_ID` | The Firebase project ID (Firebase console > Project settings > General) |
| `ALLOWED_EMAILS` | Optional but recommended: the Google accounts allowed to use it, comma-separated |
| `GEMINI_MODEL` | Optional: another Gemini model ID, if the default is ever retired |

On the free tier, Google may use what's sent to improve its products, and there are daily limits.
Without `ALLOWED_EMAILS`, anyone who can sign in to the app can use it.

To work on the function: `npm install`, then `npm test` and `npm run typecheck`.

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

## Building locally

Needs JDK 17 or newer and the Android SDK (set `sdk.dir` in `android/local.properties`, or
`ANDROID_HOME`).

```bash
cd android && ./gradlew testDebugUnitTest assembleDebug
```

Put `google-services.json` in `android/app/` to build a version that can sign in. Without it the
app builds but shows a setup message. The screen tests save pictures of each screen to
`android/app/build/screenshots/`.
