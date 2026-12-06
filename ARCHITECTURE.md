# Travel OS India — how the app is put together

The Android app is the **Travel OS India website, unchanged, running inside a WebView**. Every screen, colour,
animation, word and calculation is the web version's own code — nothing was redrawn natively — so the app looks and
behaves exactly like the website. The Kotlin code only does what a browser tab would do for itself and a bare
WebView does not.

## The picture

```
app/src/main/assets/www/        the website (copy of the deployed build, never edited here)
        │  served by LocalAssets as  https://appassets.androidplatform.net/…
        ▼
   WebView  ◄── native/shim.js  (runs before the page; gives the page the browser features Android WebView lacks)
        │  ▲
        │  │  TravelOSNative message channel (JSON, only for our own origin, only the top frame)
        ▼  │
   NativeBridge ─┬─ SystemBars    status/navigation bar colours follow the page
                 ├─ FileOps       "download" → Downloads folder · share sheet
                 ├─ SpeechBridge  mic buttons  → Android SpeechRecognizer
                 └─ TtsBridge     read-aloud   → Android TextToSpeech
```

## Kotlin files (`app/src/main/java/com/travelos/india/`)

| File | What it does |
|---|---|
| `MainActivity.kt` | Builds the WebView, edge-to-edge window and bar spacers, Back button, permission questions, photo/camera chooser, rebuilds the page if the web engine is killed |
| `web/WebConfig.kt` | The one place for the page address, bridge name and background colour |
| `web/LocalAssets.kt` | Answers requests for the site's own files from `assets/www`, applies the site's `_headers` (CSP etc.) to HTML, keeps the service worker off |
| `web/WebClients.kt` | Link handling, pop-ups (privacy/terms open in an overlay, other sites in their own app), `alert/confirm/prompt` dialogs, location permission, file chooser hook |
| `web/ExternalLinks.kt` | `tel:`, `mailto:`, WhatsApp, UPI, maps, Play Store and other links open in the matching Android app; unknown schemes are ignored |
| `web/NativeBridge.kt` | Receives the page's messages and hands them to the right helper |
| `web/SystemBars.kt` | Paints the area behind the status and navigation bars with the page's own colours |
| `web/FileOps.kt` | Saves downloads (MediaStore on Android 10+, "save as" picker on older phones) and shares files |
| `web/SpeechBridge.kt` · `web/TtsBridge.kt` | Voice input and read-aloud |
| `web/PageReply.kt` | The line back from native code to the page |

`assets/native/shim.js` is the page-side half: it fills in `SpeechRecognition`, `speechSynthesis`, blob downloads,
`navigator.share` and the "installed app" look (`display-mode: standalone`) using the bridge. It runs before the
site's own scripts and is only ever given to our own origin.

## Choices worth knowing

* **Own origin, not `file://`.** Pages are served from `https://appassets.androidplatform.net` (a reserved Android
  address that never reaches the internet). That keeps `localStorage`, `fetch('config.json')`, CSP and relative URLs
  working like on a real site. Cleared storage = same as clearing site data in a browser.
* **Service worker is off in the app** (`sw.js` answers 404). Files already come from inside the APK, so the worker
  has nothing to add, and it cannot go stale.
* **Internet is only used for what the website itself uses**: map tiles (OpenStreetMap), weather (Open-Meteo),
  routing (OSRM), place search (Nominatim) and the Google font. The site's CSP is still enforced.
* **Back button** asks the page first (`window.__tosBack`): it closes sheets, goes up one screen, and only at Home
  leaves the app — the same as the website's own back arrows.
* **Security**: file/content access off, mixed content blocked, the bridge refuses any other origin or frame,
  web debugging is on in debug builds only.

## Not used any more

`backend/`, `.env`, `.env.example` and `BUSINESS_PLAN.md` belong to the earlier native version and are not read by
the build. They are left in place for reference. The earlier Jetpack Compose app is kept, untouched, in
`legacy-native-compose/` (not part of the build).
