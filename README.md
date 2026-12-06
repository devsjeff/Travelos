# Travel OS India — Android app

The same Travel OS India you get on the website, as an installable Android app. The app **is** the web build
(`app/src/main/assets/www/`) shown full-screen in Android's WebView, plus a small native layer for the things a phone
app is expected to do (microphone, read-aloud, downloads, share, location, camera, Back button, system bars).
How it fits together: see [ARCHITECTURE.md](ARCHITECTURE.md).

## Run it

Open the folder in Android Studio and press Run, or:

```powershell
.\gradlew.bat assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
.\gradlew.bat assembleRelease      # unsigned; sign it with your own key before publishing
```

Needs a phone or emulator with Android 7.0+ (API 24) and a current *Android System WebView* (it updates through
Google Play). If WebView is missing the app says so instead of crashing.

## Update the web version (the usual job)

1. Build the website as before (`python build.py` → `dist/`, or take the deploy zip).
2. Replace the files in `app/src/main/assets/www/` with the new build. Keep them exactly as built — do not edit
   them here. (`screenshots/` is not needed in the app.)
3. Raise `versionCode` / `versionName` in `app/build.gradle.kts`, then build.

Nothing in Kotlin needs to change for a normal content or design update.

## Things to remember

* **AI / OTP / Supabase endpoints.** `www/config.json` ships with them empty, like the website. If you fill them in,
  allow the origin `https://appassets.androidplatform.net` in the Worker's `ALLOWED_ORIGIN` (CORS), otherwise the
  app will be refused while the website still works.
* **Offline.** The pages, packages and partner data work without internet. Map tiles, weather, routing, place search
  and the Google font need a connection (same as the website's first visit).
* **Service worker** is disabled inside the app on purpose; the files are already in the APK.
* **Phones to check before a store release:** Android 9 or older (downloads open a "save as" picker), and Android
  10 or older (the keyboard resize path). The app was tested on an Android 16 (API 36) emulator only.
* **Location** uses the phone's network/GPS fix. If a phone has no recent fix, the first "Use my location" tap can
  time out; tapping again works once the phone has a position.
* **Debugging the page:** debug builds enable Chrome DevTools (`chrome://inspect`) and print the page's console to
  Logcat under the tag `TravelOSWeb`.

## Folders

| Folder | What |
|---|---|
| `app/` | The Android app (Kotlin, one activity) |
| `app/src/main/assets/www/` | The website, unchanged |
| `app/src/main/assets/native/shim.js` | Page-side half of the native bridge |
| `legacy-native-compose/` | The earlier fully native version, kept for reference (not built) |
| `backend/`, `.env*`, `BUSINESS_PLAN.md` | From the earlier native version; not used by this build |
