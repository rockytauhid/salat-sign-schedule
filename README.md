# SalatSign & SalatSchedule — Offline Android TV Prayer Times & Mosque Signage

[![Android API](https://img.shields.io/badge/API-26%2B%20(Android%208.0)-emerald.svg)](https://android.com)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-36%20(Android%2016)-blue.svg)](https://developer.android.com)
[![Compose TV](https://img.shields.io/badge/Jetpack%20Compose%20for%20TV-1.0.0-purple.svg)](https://developer.android.com/tv/compose)
[![Offline-First](https://img.shields.io/badge/Prayer%20Engine-100%25%20Offline-success.svg)](https://github.com/batoulapps/adhan-java)

This multi-module monorepo builds **two separate, offline-first Android TV applications** sharing a common astronomical prayer engine (`:core`) and 10-foot Compose TV design system (`:core-tv-ui`):

| App | Package | Audience | Audio & Notifications | Screensaver | Phone Controller |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **SalatSign** (`:app-salatsign`) | `com.salatsign.tv` | Mosques, musallas & Islamic centres | **Strictly silent** (zero audio/notification permissions) | Foreground kiosk (`FLAG_KEEP_SCREEN_ON`) | **Yes** — browser-based LAN controller & Multi-TV sync |
| **SalatSchedule** (`:app-salatschedule`) | `com.salatschedule.tv` | Households & living rooms | Optional 15-min reminders & per-prayer Adhan audio | **Yes** — Android TV `DreamService` (3 silent slides) | No (TV remote only; zero `INTERNET` permission) |

---

## 🕌 SalatSchedule (`com.salatschedule.tv`)

An interactive, 100% offline Android TV prayer timetable and screensaver designed for homes and living rooms.

- **Offline Astronomical Prayer Engine & Dual Calendar:** Computes daily Fajr, Sunrise, Dhuhr, Asr, Maghrib, and Isha offline (`com.batoulapps.adhan`) with full DST handling, simultaneous Gregorian and Hijri dates, Maghrib or midnight rollover, and configurable `-2` to `+2` day Hijri offsets.
- **Schedule Themes & Aligned Header:** Switch between **Classic Emerald** (hero banner above horizontal prayer cards) and **Timetable Board** (vertical prayer timetable beside the live countdown), powered by the same single-file auto-discovered theme system as SalatSign (see [docs/SCHEDULE_THEMES.md](docs/SCHEDULE_THEMES.md)). Shares the unified `LiveClockHeader` layout with SalatSign and lets you exit cleanly by pressing **Back** twice (`Press Back again to exit`).
- **Center Spotlight, Live Countdown & D-Pad Browsing:** Displays the active/next prayer (with optional Arabic name) alongside a large live countdown (`HH:MM:SS`) and `"until <Next Prayer>"` indicator. In both the main timetable row and the screensaver Prayer Schedule slide, the highlighted prayer card is the **current active prayer** with a subtle scale pulse (with no card highlighted between Sunrise and Dhuhr). Browse past and future dates with Left/Right D-pad keys and return instantly with the **Today** shortcut.
- **Prayer-Time Alert Banner (5 min):** Highlights the active prayer for 5 minutes when prayer time arrives with a glowing visual banner featuring Surah An-Nisa' 4:103.
- **Built-In Fajr & Standard Adhan, Beep-Beep, Custom Import & 15-Minute Reminders:** Ships silent by default. Choose the built-in **Fajr Adhan (Special)** / **Standard Adhan**, the **Beep-Beep** alert, or import custom `.mp3`, `.wav`, `.m4a`, or `.ogg` Adhan recordings from USB or local TV storage per prayer, and test them directly in Settings with **Test Adhan Audio** (Play / Pause / Stop). Playback uses `AudioAttributes.USAGE_MEDIA` with `AUDIOFOCUS_GAIN_TRANSIENT` so it pauses other media apps and follows your TV remote's volume (note: if the TV itself is muted, Adhan audio will also be silent). Includes an optional 15-minute pre-prayer wooden knock-knock audio reminder (with in-Settings Test Knock preview) and an optional on-time Prayer Time Notification toggle (both off by default).
- **Android TV Screensaver (`DreamService`):** Strictly silent, dark-mode screensaver that rotates up to three slides while your TV is idle: **Prayer Schedule** (minute-only clock), **Islamic Calendar**, and **Quran Verses** (63 curated offline verses). Shifts content slightly (`≤ 8 px`) every minute to protect panels from burn-in and closes immediately on any key press.
  - **How to enable:** Open **TV Settings → Device Preferences → Screen saver → Screen saver → SalatSchedule** (or use **SalatSchedule → Settings → Screensaver → How to Set as Screensaver**). On newer Google TV devices that hide third-party screensavers, enable once via ADB (`adb shell settings put secure screensaver_components com.salatschedule.tv/com.salatschedule.tv.screensaver.SalatScreensaverService && adb shell settings put secure screensaver_enabled 1`). Stock Amazon Fire TV firmware does not launch third-party `DreamService` screensavers on idle (the in-app **Preview Screensaver** still works). See [docs/SCREENSAVER.md](docs/SCREENSAVER.md) for full details.
- **Islamic Calendar & Curated Offline Quran Verses:** Includes a ±3-year navigable Islamic Calendar (16 major Hijri dates) and 63 curated offline Quran verses (Arabic Uthmani text from [Tanzil.net](https://tanzil.net), English translation by Saheeh International, Indonesian translation by Kementerian Agama RI; see [docs/QURAN_DATA.md](docs/QURAN_DATA.md)).
- **Themes, Refined Settings & Languages:** Choose your layout under **Theme** and Dark, Light, or Auto Day/Night under **Appearance**; streamlined Settings UI with decluttered borders, unified `ON`/`OFF` labels, and refined D-pad focus; English (`en-AU`), Indonesian (`id`), and Arabic (`ar` with Latin digits).

### SalatSchedule Screenshots

| | |
| :---: | :---: |
| <img src="docs/screenshots/salatschedule/dark/main-schedule.png" width="420" alt="SalatSchedule main prayer schedule with live countdown"> | <img src="docs/screenshots/salatschedule/dark/theme-timetable-board.png" width="420" alt="SalatSchedule Timetable Board theme"> |
| *Classic Emerald Schedule & Countdown* | *Timetable Board Theme* |
| <img src="docs/screenshots/salatschedule/dark/islamic-calendar.png" width="420" alt="SalatSchedule Islamic calendar screen"> | <img src="docs/screenshots/salatschedule/dark/settings-main.png" width="420" alt="SalatSchedule main settings screen"> |
| *Islamic Calendar* | *Settings Overview* |
| <img src="docs/screenshots/salatschedule/dark/settings-adhan.png" width="420" alt="SalatSchedule Adhan and reminder settings"> | <img src="docs/screenshots/salatschedule/dark/settings-screensaver.png" width="420" alt="SalatSchedule screensaver settings"> |
| *Adhan & 15-Min Reminder Settings* | *Screensaver Settings* |
| <img src="docs/screenshots/salatschedule/dark/screensaver-schedule.png" width="420" alt="SalatSchedule screensaver prayer schedule slide"> | <img src="docs/screenshots/salatschedule/dark/screensaver-calendar.png" width="420" alt="SalatSchedule screensaver Islamic calendar slide"> |
| *Screensaver: Prayer Schedule* | *Screensaver: Islamic Calendar* |
| <img src="docs/screenshots/salatschedule/dark/screensaver-quran.png" width="420" alt="SalatSchedule screensaver Quran verse slide"> | <img src="docs/screenshots/salatschedule/dark/setup-wizard.png" width="420" alt="SalatSchedule initial setup wizard"> |
| *Screensaver: Offline Quran Verse* | *Initial Setup Wizard (Step 1)* |

---

## 📺 SalatSign (`com.salatsign.tv`)

A **strictly silent**, white-label digital signage kiosk engineered for mosques, musallas, and Islamic centres.

- **Complete White-Label Branding:** Displays only your custom **Mosque Name**, **Subtitle/Tagline**, and **Mosque Logo** (imported from USB/TV storage or uploaded from a phone) with zero app branding on the live display.
- **Jumu'ah Sittings & Iqamah Display:** Configure 1 to 3 Friday Jumu'ah sittings (fixed clock time or minutes after Dhuhr, validated across 53 Fridays including DST transitions) and per-prayer Iqamah offsets.
- **Announcement, QR Code, Template & Built-In Slideshow:** Rotates smoothly between the pinned Main Prayer Schedule (`T_schedule`, default 60s) and your active slides (up to 30 stored announcements plus built-in slides) in any custom order: formatted multi-row text announcements (with per-row alignment, font size, and offline `qrc:` QR code rows), image posters, **single-file customizable Slide Templates** (auto-discovered across TV Settings and the Phone Controller — see [docs/SLIDE_TEMPLATES.md](docs/SLIDE_TEMPLATES.md)), built-in **Islamic Calendar**, and **63 Offline Quran Verses** — with an optional **Return to Prayer Schedule After Each Slide** mode, live loop-duration display (with a gentle warning if the loop exceeds 3 minutes), and a unified Rotation Table in both TV Settings and the Phone Controller.
- **Schedule Themes (Classic Emerald & Timetable Board):** Choose between **Classic Emerald** (hero banner above horizontal prayer cards) and **Timetable Board** (vertical prayer timetable with optional Iqamah column beside the live countdown), selectable in TV Settings and the Phone Controller. Themes sync across Multi-TV groups while keeping per-TV **Appearance** (Dark / Light / Auto) local. See [docs/SCHEDULE_THEMES.md](docs/SCHEDULE_THEMES.md) to add custom single-file themes.
- **Strictly Silent Visual Alerts, Silent Screen & Urgent Notice:**
  - **Prayer-Time Alert Banner:** Pauses slides for 5 minutes when prayer time arrives with a glowing visual banner featuring Surah An-Nisa' 4:103 and **zero sound** (active prayer card/row gently pulses by scale).
  - **Silent Screen:** Calm near-black display (`"Jumu'ah in progress"` / `"Prayer in progress"`) with minute-by-minute burn-in pixel shift during scheduled prayer windows or manual 15/30/45-minute overrides.
  - **Urgent Notice:** Full-screen high-contrast visual alert card (presets or custom text) with mandatory automatic expiry (`Clears in M:SS` countdown in English, Indonesian, and Arabic) that yields to Silent Screen during active prayer.
- **Kiosk Protection, Admin PIN & Auto Boot:**
  - `FLAG_KEEP_SCREEN_ON` keeps the TV awake continuously; remote `Back` shows a `Hold Back for 3 seconds to exit` hint banner to prevent accidental exit.
  - Optional standalone **Auto Boot on TV Start** toggle (under **Security & Remote**, `OFF` by default) auto-launches SalatSign on boot on Android 8–9 independently of the Phone Controller (`RECEIVE_BOOT_COMPLETED`, zero foreground service, notification, or overlay permissions per Decision D18). *Note: Android 10+ / Google TV blocks background `startActivity` on boot; to auto-open SalatSign after power loss on Android 10+, configure your TV's OEM startup/default-app setting or a kiosk launcher.*
  - Hidden Admin Access (`KEYCODE_MENU` or 3-second `DPAD_CENTER` hold, with a concise `Hold OK for 3 seconds to open Settings` hint banner) gated behind a PBKDF2-salted Admin PIN (auto-upgraded to `120,000` iterations, persisted progressive lockout, 2-minute inactivity auto-close).
  - **Streamlined Admin Settings:** Decluttered borders, unified `ON`/`OFF` state labels, separate **Theme** (layout) and **Appearance** (Dark/Light/Auto) pickers, and refined D-pad focus highlights.
  - **Reset App Data & PIN Recovery:** A PIN-gated **Reset App Data** button under **Security & Remote** (with confirmation dialog) wipes settings, slides, logos, paired phones, and Multi-TV sync keys and returns to the Setup Wizard (TV only, not exposed in the Phone Controller). There is deliberately no network backdoor or cloud recovery; if the admin PIN is forgotten, clear app data via `Android TV Settings → Apps → SalatSign → Clear data`, which restores the default PIN (`0000`).

### SalatSign Screenshots

| | |
| :---: | :---: |
| <img src="docs/screenshots/salatsign/dark/main-schedule.png" width="420" alt="SalatSign white-label mosque prayer schedule"> | <img src="docs/screenshots/salatsign/dark/theme-timetable-board.png" width="420" alt="SalatSign Timetable Board theme"> |
| *Classic Emerald Mosque Schedule* | *Timetable Board Theme* |
| <img src="docs/screenshots/salatsign/dark/settings.png" width="420" alt="SalatSign TV Settings screen"> | <img src="docs/screenshots/salatsign/dark/settings-theme.png" width="420" alt="SalatSign Theme and Appearance settings"> |
| *Mosque Admin Settings* | *Theme & Appearance Settings* |
| <img src="docs/screenshots/salatsign/dark/admin-pin-dialog.png" width="420" alt="SalatSign Admin PIN dialog"> | <img src="docs/screenshots/salatsign/dark/islamic-calendar.png" width="420" alt="SalatSign built-in Islamic calendar slide"> |
| *Admin PIN Protection* | *Built-In Islamic Calendar Slide* |
| <img src="docs/screenshots/salatsign/dark/quran-verse.png" width="420" alt="SalatSign offline Quran verse slide"> | <img src="docs/screenshots/salatsign/dark/template-donation-qr.png" width="420" alt="SalatSign Donation QR appeal template slide"> |
| *Offline Quran Verse Slide* | *Donation / QR Appeal Template* |
| <img src="docs/screenshots/salatsign/dark/template-fundraising-progress.png" width="420" alt="SalatSign Fundraising Progress template slide"> | <img src="docs/screenshots/salatsign/dark/template-imam-contact.png" width="420" alt="SalatSign Imam and Committee Contact template slide"> |
| *Fundraising Progress Template* | *Imam & Committee Contact Template* |
| <img src="docs/screenshots/salatsign/dark/urgent-notice.png" width="420" alt="SalatSign full-screen Urgent Notice with Clears in countdown"> | <img src="docs/screenshots/salatsign/dark/phone-controller.png" width="240" alt="SalatSign browser-based Phone Controller"> |
| *Full-Screen Urgent Notice* | *Browser-Based Phone Controller* |
| <img src="docs/screenshots/salatsign/dark/setup-wizard.png" width="420" alt="SalatSign initial setup wizard"> | |
| *Initial Setup Wizard (Step 1)* | |

---

## 📱 Phone Controller (SalatSign)

SalatSign includes a built-in **browser-based LAN Phone Controller** hosted directly on the TV—no companion app to install, works on Android, iPhone, iPad, and laptops on the mosque Wi-Fi:

- **QR / 6-Digit Browser Pairing & Per-Phone Password:** Open **Settings → Security & Remote → Pair Phone** on the TV and scan the QR code (or enter the one-time 6-digit code) in your phone browser. After pairing, each phone sets its own mandatory 8+ character password (PBKDF2-SHA256 hashed on its paired-device record, 7-day password sessions, synced across linked TVs) so admins can sign back in after Sign Out or from another TV's IP without re-scanning the QR code. **Sign Out** clears the browser only; **Revoke** (from TV Settings or any paired phone) permanently removes both the phone and its password across all linked TVs. Forgot your password? On the TV open **Settings → Security & Remote**, revoke this phone, and pair it again.
- **Multi-TV Groups & Wall-Clock Slideshow Sync:** Link additional TVs directly from your primary TV's Phone Controller (**TVs → Link another TV**) using the second TV's **Pair Phone** IP + 6-digit code (or pasted QR link)—no need to pair your phone twice. Pushing config & slides automatically bumps `configVersion` above all linked TVs so the pushed TV always wins, syncing settings, slides, images, and Urgent Notices (to All TVs or specific Room Groups). Multiple TVs transition slides together within ~1 second using pure offline wall-clock scheduling (`epochSeconds % totalCycleSeconds`, Decision D25) with zero LAN heartbeats (requires automatic date & time enabled on every TV; the Phone Controller warns if clock skew exceeds 2 seconds).
- **Security Notes:** The web UI and TV-to-TV group sync run over plain HTTP strictly on your local mosque LAN (`:app-salatsign` declares a cleartext `network_security_config.xml` for private LAN IP/mDNS sync on Android 9+; `:app-salatschedule` has no `INTERNET` permission and no cleartext allowance). The server enforces strict CSP (`script-src 'self'; style-src 'self'`), Host and exact-authority `Origin` header validation, `Content-Type: application/json` (`415`) checks on JSON writes, per-IP progressive lockout on wrong passwords/codes, and single-flight image upload serialization (`503` when busy). Browser tokens are stored SHA-256 hashed and per-phone passwords PBKDF2-SHA256 hashed on the TV with instant revocation; join handshakes use PBKDF2-HMAC code proofs + ephemeral ECDH (P-256) + AES-256-GCM; TV-to-TV sync payloads are AES-256-GCM encrypted and HMAC-SHA256 authenticated; and secret rotation is ECIES-encrypted to each remaining TV's pinned EC public key. Use a unique password for SalatSign only (local LAN HTTP). See [docs/PHONE_CONTROLLER_PLAN.md](docs/PHONE_CONTROLLER_PLAN.md) for the full design.

---

## 🛠️ Tech Stack & Multi-Module Architecture

- **Language:** Kotlin 100% (Coroutines + Flow + `kotlinx.serialization`)
- **Minimum SDK:** API 26 (Android 8.0 Oreo) | **Target SDK:** API 36 (Android 16)
- **UI Framework:** Jetpack Compose for TV (`androidx.tv:tv-foundation`, `androidx.tv:tv-material`)
- **Prayer Engine:** `com.batoulapps.adhan:adhan` | **Hijri Engine:** `java.time.chrono.HijrahDate`
- **Storage & Images:** `androidx.datastore:datastore-preferences`, `io.coil-kt.coil3:coil-compose`, offline `com.google.zxing:core` QR encoding
- **Offline First & Network:** Core prayer calculations, Hijri calendar, Quran verses, Adhan audio, and signage slideshows work 100% offline. `:app-salatschedule` declares **zero** `INTERNET` permission; `:app-salatsign` declares `INTERNET` exclusively for the local LAN Phone Controller and Multi-TV group sync.

```text
salat-sign-schedule/
├── core/                                    # Shared library (com.salatsign.core)
│   └── PrayerCalculationEngine, HijriCalendarEngine, JumuahCalculator,
│       WallClockSlideshowScheduler, PinHasher, PairingManager, PeerHmacAuth,
│       PeerJoinCrypto, PhoneControllerApiModels, SettingsRepository, ContentRepository
├── core-tv-ui/                              # Shared Compose TV UI (com.salatsign.core.tv)
│   └── SalatSignTheme, TvTypography, LiveClockHeader, PrayerCardsRow,
│       SharedQuranVerseSlide, SharedIslamicCalendarSlide, TvEditableTextField,
│       bundled Amiri Quran font & 63-verse JSON assets, shared strings (EN/ID/AR)
├── app-salatsign/                           # SalatSign TV app (com.salatsign.tv)
│   └── Strictly silent mosque signage (MosqueSignageScreen, UrgentNoticeScreen,
│       SilentScreen, SalatSignLocalServer, PeerSyncClient, SalatSignNsdHelper,
│       SalatSignBootReceiver, PairPhoneDialog, assets/phone_controller/)
├── app-salatschedule/                       # SalatSchedule TV app (com.salatschedule.tv)
│   └── Home prayer times & screensaver (HomeScreen, SalatScreensaverService,
│       ScreensaverContent, AdhanPlaybackService, PrayerAlarmScheduler,
│       BootAndTimeReceiver, DailyScheduleWorker)
└── docs/
    ├── DECISIONS.md                         # Confirmed architectural decisions (D1–D25)
    ├── PHONE_CONTROLLER_PLAN.md             # Web Phone Controller & Multi-TV Sync plan
    ├── SCREENSAVER.md                       # SalatSchedule Android TV screensaver guide
    ├── SCHEDULE_THEMES.md                   # Single-file schedule theme guide
    ├── QURAN_DATA.md                        # Offline 63-verse Quran data & attribution
    ├── SLIDE_TEMPLATES.md                   # Single-file slide template guide & AI prompt
    ├── salatsign/STORE_LISTING.md           # SalatSign Google Play TV listing
    └── salatschedule/STORE_LISTING.md       # SalatSchedule Google Play TV listing
```

---

## 🧪 Running Unit Tests & Building

```powershell
# Run all unit tests
./gradlew testDebugUnitTest

# Build debug APKs
./gradlew :app-salatsign:assembleDebug :app-salatschedule:assembleDebug

# Build release Android App Bundles (.aab)
./gradlew :app-salatsign:bundleRelease :app-salatschedule:bundleRelease
```

For Google Play release builds, bump `versionCode` (strictly increasing) and `versionName` in `version.properties`, provide per-app release keystores via environment variables or Gradle properties (`SALATSIGN_STORE_FILE`, `SALATSIGN_STORE_PASSWORD`, `SALATSIGN_KEY_ALIAS`, `SALATSIGN_KEY_PASSWORD`, and matching `SALATSCHEDULE_*` variables), and **re-check the Adhan audio permission reply (`docs/AUDIO_SOURCES.md`) before Play Store submission** (if still unanswered, owner decides whether to ship, replace, or remove). Both apps ship English (`en-AU`) and Bahasa Indonesia (`id`/`in`) UI.

---

## License

SalatSign and SalatSchedule are free software: you can redistribute them and/or modify them under the terms of the GNU General Public License, version 3 or (at your option) any later version. See [LICENSE](LICENSE).

Copyright (C) 2026 Rocky Adam Tauhid and SalatSign contributors.

The names "SalatSign" and "SalatSchedule" and their logos are not covered by this license; see [TRADEMARKS.md](TRADEMARKS.md). Bundled audio recordings, Quran texts, and font assets are not GPL-licensed and remain under their respective terms; see [docs/THIRD_PARTY.md](docs/THIRD_PARTY.md) and [docs/AUDIO_SOURCES.md](docs/AUDIO_SOURCES.md).
