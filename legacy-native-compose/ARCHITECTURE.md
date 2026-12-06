# Travel OS India — how the app is put together

## The picture

```
Compose screens  →  AppViewModel (one UiState)  →  TravelApi
                                                    ├─ DemoApi   : everything saved on the phone (API_BASE_URL empty)
                                                    └─ CloudApi  : Cloudflare Worker (backend/)
                                                                     ├─ D1 : users, listings, bookings, places, settings, change log
                                                                     └─ R2 : photos
```

The same rules (prices, validation, who may change what) live in `core/Rules.kt` and
`backend/src/worker.js`. Change both together.

## App folders (`app/src/main/java/com/travelos/india/`)

| Folder | What is in it |
|---|---|
| `core/` | price, date, booking and input rules |
| `data/` | models, `TravelApi` and its two versions, demo samples, phone storage, photos, offline Saathi, weather |
| `ui/` | `App.kt` (navigation and bottom bar), `AppViewModel.kt`, `theme/`, `components/`, `screens/` |

Assets: `places_seed.json` (built-in places), `public_config.json` (company name and contact numbers),
`photos/` (illustrated sample pictures), `earth_mask.png` (the globe).

## Settings

`.env` in the project root is read at build time. It holds **public values only** because anything in it
ends up inside the APK. `.env.example` lists the keys. Server secrets live in Cloudflare (live) or
`backend/.dev.vars` (your computer).

## Who can do what

| Role | Can |
|---|---|
| Visitor | browse places and listings, plan, chat with Saathi |
| Traveller | the above, plus book and cancel |
| Partner | add, edit, pause, delete own listings and photos; confirm or decline requests |
| Owner | approve or reject listings, edit places and settings, see all bookings and the change log |

A booking is a **request**: `requested → confirmed → completed`, or `declined` / `cancelled`.
No money moves inside the app.

## Checks

```
.\gradlew testDebugUnitTest assembleDebug     # app rules and demo mode, then the debug APK
cd backend; npm test                          # server rules
```

`CloudModeTest` is skipped unless `TOS_API` and `TOS_OWNER_CODE` are set. Run it only against `npm run local`
or a test server, because it creates accounts and listings.

A release build (`.\gradlew assembleRelease`) is unsigned until you add your own signing key.
Cloudflare setup is in `backend/README.md`; the business plan is in `BUSINESS_PLAN.md`.
