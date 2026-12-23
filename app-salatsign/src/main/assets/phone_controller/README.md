# SalatSign Phone Controller Architecture

The Phone Controller is a server-driven web admin UI served directly from the TV by `SalatSignLocalServer`.

## Server-Driven Controls (Single Source of Truth in `:core`)

Future changes to these items in `:core` / `:app-salatsign` require **no manual edits** to `index.html` or `app.js`:

| Endpoint | Source in `:core` | What it drives |
| :--- | :--- | :--- |
| `GET /api/v1/meta` | `PhoneControllerMetaRegistry` (`AppSettings`, enums, `SilentScreenConfig`, `PrayerSilentConfig`, `ApiConstants`) | All `<select>` option lists, bilingual (`en`/`id`) labels, defaults, validation bounds (`maxlength`/`min`/`max`), schedule duration chips, prayer offset help text/limits, and daily silent duration step options. |
| `GET /api/v1/notices/presets` | `DefaultUrgentNoticePresets` | Quick Urgent Notice preset chips, titles, and messages (bilingual `en`/`id`). |
| `GET /api/v1/location-presets` | `PopularCityPresets` | City location preset selector and default coordinates/timezone/calculation method. |
| `GET /api/v1/slide-templates` | `SlideTemplateRegistry` | Auto-discovered slide template catalog, localized labels/descriptions, field schemas, and default durations. |

Drift between `:core` and the Phone Controller is enforced by `PhoneControllerContractTest`.

## Intentionally Static UI

The following remain static in `index.html` / `app.js` / `crypto.js` by design:
- **Pairing, web password login, and session bootstrap** (`#loginCard`, `crypto.js` ECDH/AES-GCM handshake).
- **Navigation shell and dirty-pane save bar** (tab layout, bottom sheets, sticky Save bar).
- **Image upload and logo crop/upload controls** (multipart/binary endpoints).
- **Dynamic row editors** (Jumu'ah sittings list, custom text slide row builder, multi-TV peer management).
