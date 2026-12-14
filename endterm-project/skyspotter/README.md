# Sky Spotter — live aircraft over your city

**Purpose.** A plane-spotting companion. It shows every aircraft currently flying within a radius of your
city (live ADS-B data from the OpenSky Network), lets you keep a personal **logbook** of sightings that
works offline, maintain a **watchlist** of callsigns / airlines / countries, and get a **notification** when a
watched or unusual aircraft (heavy jets, helicopters, UAVs, emergency squawks) enters your airspace — checked
in the background every 15 minutes.

End-term project for Mobile Development (Kotlin · Jetpack Compose · MVVM · Room · Retrofit · Firebase ·
WorkManager). Extends the midterm/HW projects' architecture; the theme is new on purpose.

## Screens

| Radar (live) | Radar offline (cached) | Radar error + retry | Aircraft detail (user) |
|---|---|---|---|
| ![](screenshots/radar.png) | ![](screenshots/radar_offline.png) | ![](screenshots/radar_error.png) | ![](screenshots/detail.png) |

| Aircraft detail (guest) | Logbook (user) | Logbook (guest) | Watchlist |
|---|---|---|---|
| ![](screenshots/detail_guest.png) | ![](screenshots/logbook.png) | ![](screenshots/logbook_guest.png) | ![](screenshots/watchlist.png) |

| Profile (Firestore) | Sign up with validation | Settings | Alert notification |
|---|---|---|---|
| ![](screenshots/profile.png) | ![](screenshots/auth.png) | ![](screenshots/settings.png) | ![](screenshots/notification.png) |

## Features

| Feature | Guest | User |
|---|---|---|
| Live radar: aircraft within N km of a chosen city, distance / altitude / speed / heading, category badge, emergency squawk highlight | ✔ | ✔ |
| Search, filters (airborne / ground / notable), sort (nearest / highest / fastest) | ✔ | ✔ |
| Aircraft detail with full flight data | ✔ | ✔ |
| Offline: last radar scan cached in Room, shown with an "offline" banner + age | ✔ | ✔ |
| Radar settings: city presets or custom coordinates, radius 10–300 km, alert toggles | ✔ | ✔ |
| Automatic refresh on visiting the radar if the cache is older than 60 s; manual refresh | ✔ | ✔ |
| **Logbook** — log a sighting from an aircraft (note up to 200 chars), edit, delete with confirmation, stats | — | ✔ |
| **Watchlist** — callsign prefix / ICAO24 / country, label, per-item notification toggle, "live now" highlight | — | ✔ |
| **Alerts** — background notification for watchlist matches, heavy/unusual aircraft, emergency squawks | — | ✔ (watchlist) / ✔ (notable, both) |
| **Cloud sync** — logbook uploaded to Firestore in the background with retry; sync stats on profile | — | ✔ |
| **Profile** — display name, home city, member since, sync stats (all read live from Firestore), edit, sign out | — | ✔ |
| Sign up / sign in (email + password), session persists across restarts | sign-in prompt | ✔ |

Restricted screens (Logbook, Watchlist, Profile) show a *GuestGate* with a sign-in call to action; the
aircraft detail shows a sign-in card instead of the "Log sighting / Watch" buttons. Auth errors (wrong
password, existing account, weak password, no network) are mapped to readable messages and shown inline.

## Architecture (MVVM + Repository)

```
ui/            Compose screens + one ViewModel per screen (StateFlow<UiState>, collectAsStateWithLifecycle)
  radar/ detail/ logbook/ watchlist/ profile/ auth/ settings/   navigation/AppNavigation.kt   components/
  SessionViewModel.kt      exposes Firebase auth state (Guest / SignedIn) to the whole nav graph
data/
  repository/RadarRepository.kt      OpenSky → Room cache, freshness check, error mapping (429, 5xx, offline, timeout)
  repository/LogbookRepository.kt    sightings CRUD, unsynced queue
  repository/WatchlistRepository.kt  watch items CRUD
  auth/AuthRepository.kt             Firebase Auth + Firestore users/{uid} (profile, sync stats, sightings upload)
  prefs/SettingsRepository.kt        DataStore: city, coordinates, radius, alert toggles
  remote/  OpenSkyApi (Retrofit, suspend) · OpenSkyDtos (state vectors are heterogeneous JSON arrays → parsed from JsonArray) · RetrofitClient
  local/   AppDatabase (v2 + MIGRATION_1_2) · Entities (aircraft, sightings, watchlist, radar_meta) · DAOs (Flow) · Mappers (entity ↔ domain)
model/Models.kt   domain: Aircraft, AircraftCategory, Sighting, WatchItem, UserProfile, RadarSettings, geo helpers
work/   RadarPollWorker (periodic) · LogbookSyncWorker (one-time, backoff) · AlertEvaluator (pure logic, unit-tested)
notifications/NotificationHelper.kt   channels, permission check, alert + sync notifications
SkySpotterApp.kt   creates DB / repositories, notification channels, schedules the periodic worker
```

DTOs (`data/remote`), entities (`data/local`) and domain models (`model`) are separate; UI only sees
domain models. Nothing under `ui/` imports Retrofit, Room or Firebase.

## Network integration

- **OpenSky Network** `GET /api/states/all?lamin&lomin&lamax&lomax&extended=1` — free, no key. The bounding
  box is computed from the chosen city + radius; results are filtered to the exact radius with the haversine
  distance. Each refresh replaces the `aircraft` table in one transaction and writes `radar_meta`
  (time, ok/error, area, count), so the UI can show "updated 3 min ago" / "offline since …".
- **Avoiding unnecessary requests**: `RadarRepository.refresh(force=false)` returns the cache if the last
  successful fetch for the same area is < 60 s old. Opening the Radar screen uses that; the toolbar button and
  settings changes force a fetch. OpenSky anonymous access is rate-limited; HTTP 429 is mapped to a specific
  message and marked retryable.
- **Errors**: `UnknownHostException` → "No internet connection. Showing the last cached radar.",
  timeouts, 5xx (retryable), other 4xx (not retryable), unexpected. The error is shown as a full-screen state
  with *Retry* when there is no cache, or as an inline banner above the cached list when there is.
- **Firebase**: Auth (email/password, persisted by the SDK across restarts) and Firestore for the profile
  document and the uploaded sightings. The profile screen uses a snapshot listener, so edits appear live.

## Room, offline and synchronisation

- Entities: `aircraft` (cache), `sightings`, `watchlist`, `radar_meta`; relation `AircraftWithSightings`
  (`@Relation` on `icao24`); indices on `icao24`, `owner_uid`, `spotted_at`.
- All reads are `Flow`s; every screen updates automatically (e.g. logging a sighting on the detail screen
  updates the Logbook tab and the Profile counters without a refresh).
- **Migration**: the DB is at version 2 with a real `MIGRATION_1_2` (adds `sightings.updated_at` and
  `watchlist.last_matched_at`). No destructive fallback.
- **Offline feature**: the Logbook is fully usable offline — log, edit and delete sightings while there is no
  connection; they are stored locally with `synced = 0` and uploaded by `LogbookSyncWorker` when a network
  becomes available (constraint `NetworkType.CONNECTED`, exponential backoff, up to 4 attempts, then a
  failure notification). The last radar scan is also available offline with an age banner.
- Settings live in DataStore and survive restarts; the auth session is restored by Firebase on launch.

## Notifications and background tasks

- Channels: **Radar alerts** (high importance) and **Logbook sync** (low). `POST_NOTIFICATIONS` is requested
  at runtime on Android 13+ from the Radar screen; nothing is posted without the permission.
- `RadarPollWorker` — `PeriodicWorkRequest` every 15 min, constraints: network connected + battery not low;
  unique work (KEEP). It refreshes the cache and runs `AlertEvaluator`: for aircraft that were *not* in the
  previous scan it raises an alert if (1) emergency squawk 7500/7600/7700, (2) a watchlist item with notify
  enabled matches, (3) the category is notable (heavy, high-vortex, rotorcraft, UAV, …) and "notify on
  unusual aircraft" is on. Max 3 notifications per run; tapping one opens the aircraft detail
  (`EXTRA_ICAO24` → `MainActivity` → navigation). Can be switched off in settings (cancels the unique work).
- `LogbookSyncWorker` — one-time unique work enqueued from the Logbook / Profile "Sync" buttons; see above.

## Setup

1. **Firebase** (required for sign-in and the profile):
   1. Create a project at console.firebase.google.com → *Add app* → Android, package name `kz.khasen.skyspotter`.
   2. Download `google-services.json` into `app/` (it is git-ignored; `app/google-services.json.example` shows the shape). Gradle sync works without it, but the build fails at `processDebugGoogleServices` until the file is in place.
   3. Authentication → Sign-in method → enable **Email/Password**.
   4. Firestore Database → create (production mode) → Rules → paste `firestore.rules` from the repo root (users can only read/write their own document and sightings).
2. Open the folder in Android Studio (Ladybug or newer), let Gradle sync (AGP 8.7.3, Kotlin 2.0.21,
   KSP, Room 2.6.1, Retrofit 2.11, Firebase BOM 33.7, WorkManager 2.10, DataStore 1.1), run `app` on API 26+
   with internet. No API key is needed for OpenSky.
3. To test alerts quickly: add a watchlist item with a common prefix for your area (Almaty: `KZR`, `DVR`;
   Istanbul: `THY`), then trigger the worker from Android Studio → App Inspection → Background Task Inspector
   (or wait ≤ 15 min). To test offline: log a sighting in airplane mode, then disable it and press *Sync*.

No demo users or credentials are included; create your own account through the Sign up screen.
