# SalatSign Phone Controller Plan (Web-Only)

**Status:** Approved (25 November 2026)  
**Supersedes:** App-based "SalatSign Phone Companion Plan" (no native companion app will be built).

The TV-hosted web Phone Controller in `:app-salatsign` is the primary remote administration interface and is extended to support browser pairing, always-on operation, multi-TV control, urgent notices, and room-level slide synchronization.

---

## Confirmed Architectural Decisions

1. **Boot & Always-On (D18 preserved):** When "Keep Phone Controller always on" is enabled, a `RECEIVE_BOOT_COMPLETED` receiver attempts to auto-launch `SalatSign` (`MainActivity`) on TV boot and starts the HTTP server inside the app process. Zero `FOREGROUND_SERVICE`, `POST_NOTIFICATIONS`, or `SYSTEM_ALERT_WINDOW` permissions are added to `:app-salatsign`. On Android 10+ (API 29+), OS background activity-start restrictions block boot `startActivity` unless the TV's OEM startup/default-app setting or a kiosk launcher is configured.
2. **Group-Synced Pairing, Per-Phone Passwords & Revocation:** Paired device records (`deviceId`, `tokenHash`, `passwordSaltHex`, `passwordHashHex`, `createdAt`, `revokedAt`, `lastSeenAt`) sync across the TV group inside mandatory HKDF-SHA256 + AES-256-GCM encrypted peer sync payloads (`PEER_SYNC_VERSION = 2`; all TVs in a group must be updated together) with revocation-wins tombstones. Each paired phone sets its own mandatory 8+ character password (PBKDF2-SHA256, 7-day password sessions) so admins can sign back in after Sign Out or on another TV's IP without re-scanning the QR code. **Sign Out** clears the browser locally only; **Revoke** permanently removes the phone, wipes its password hash, kills its sessions, and propagates revocation to all linked TVs. Forgot your password? On the TV open **Settings → PIN & Remote**, revoke this phone, and pair it again.
3. **Browser Token Lifetime:** Paired tokens in `localStorage` remain valid until revoked, with an optional TV-side inactivity auto-expiry setting (`Never` default, optional `30` / `90` days).
4. **Group vs. Local Config Split:**
   - **Synced across the TV group (`GroupSyncConfig`, versioned by `configVersion`):** Mosque branding, location & prayer calculation settings, offsets, Iqamah, Jumu'ah, announcement slides, built-in slide settings, Silent Screen settings, Urgent Notices, and paired-device records/revocations.
   - **Local per TV (`LocalDeviceConfig`, never overwritten by peers):** `deviceId`, `deviceName`, `roomGroup`, Theme, and Always-On Phone Controller toggle.
5. **Display Precedence Hierarchy:**
   `Critical Emergency (Phase 5, deferred) > Silent Screen > Urgent Notice > Prayer Schedule & Slideshow`
   - **Urgent Notice (Phase 3c):** Full-screen high-contrast alert card (title, bold message, remaining minutes) that overrides Prayer Schedule & Slideshow, but yields to Silent Screen during active Jumu'ah/prayer so it never interrupts prayer.
6. **Transport & LAN Security Trade-offs:** Plain HTTP on the local LAN (no self-signed HTTPS browser warnings). `:app-salatsign` declares `res/xml/network_security_config.xml` with `cleartextTrafficPermitted="true"` so TV-to-TV `HttpURLConnection` calls to private LAN IPs / mDNS hosts work on Android 9+ (Android's `domain-config` cannot express RFC 1918 CIDR ranges); all peer traffic is HMAC-SHA256 authenticated, peer sync payloads are AES-256-GCM encrypted using a key derived from the group secret, and join/rotation secrets use ephemeral ECDH (P-256) + AES-256-GCM. Damage of a captured token is minimized via `Authorization` header only (never URLs), hashed token & per-phone PBKDF2 password storage, instant revocation, TV pairing notice, optional inactivity expiry, and mandatory Urgent Notice expiry. Per-IP lockout isolates brute-force attempts from other LAN admins and paired devices; `Content-Type: application/json` (`415`) and exact-authority `Origin` (`403`) checks mitigate cross-site simple POSTs; image uploads are serialized (`Semaphore(1)`, returning `503` when busy). Accepted LAN-only trade-offs: browser-to-TV password login runs over local LAN HTTP (UI instructs users to use a unique SalatSign-only password), `Host` allows `*.local`, unauthenticated `GET /api/v1/status` exposes device metadata/paired count/`webPasswordConfigured` for discovery, and browser tokens live in `localStorage`.

---

## Phase 0: Foundations *(Complete)*

- [x] Fix CI release keystore verification (R3-1) and auto-upgrade legacy 10k PBKDF2 PIN hashes on successful login (R3-2).
- [x] Move API request/response DTOs and JSON serialization into `:core` using `kotlinx.serialization`, replacing hand-rolled `SimpleJson`.
- [x] Add persistent TV identity (`deviceId` stable UUID, `deviceName`, `roomGroup`) and return them from `/api/v1/status` and mDNS TXT records.
- [x] Add monotonic `configVersion`, `GET`/`PUT /api/v1/config`, `ETag` + `If-Match` (`412 Precondition Failed`) on writes, and client-supplied UUID / idempotent slide writes.
- [x] Serve the Phone Controller web UI from `app-salatsign/src/main/assets/phone_controller/index.html` instead of a Kotlin string, preserving CSP, Host validation, and security headers.
- [x] Amend `AGENTS.md` Rule 6 so the web Phone Controller is explicitly the primary remote UI.

**Done when:** Web UI and tests call the same typed `:core` API contract, every write is retry-safe with `If-Match`, and CI passes with debug + release builds.

---

## Phase 1: Browser Pairing & Auth *(Complete)*

- [x] PIN-gated TV screen (**Settings → PIN & Remote → Pair Phone**) showing a short-lived single-use 6-digit pairing code + offline ZXing QR code (`/#pair=<code>`).
- [x] Browser exchanges code via `POST /api/v1/pair` for a 256-bit random bearer token stored in `localStorage`; TV stores only SHA-256 hash + metadata (`deviceId`, `deviceName`, `role`, `createdAt`, `lastSeenAt`, `revokedAt`).
- [x] Paired devices list on the TV with instant revoke + brief 6-second on-TV notice when a new device pairs.
- [x] Single admin role (`MANAGE`) for all paired phones, with mandatory per-phone 8+ character password set immediately after QR/code pairing (`POST /api/v1/auth/password`) and 7-day password sessions (`POST /api/v1/auth`). Revoking a phone wipes its password hash and invalidates its sessions across all linked TVs.
- [x] Per-client IP rate limiting & progressive lockout on wrong pairing codes; once ≥ 1 device is paired, "Allow PIN login over LAN" defaults to OFF.
- [x] Optional TV-side inactivity token expiry (`Never` default, `30` / `90` days).

---

## Phase 2: Always-On Controller *(Complete)*

- [x] Persisted "Keep Phone Controller always on" toggle (`phoneControllerAlwaysOn`).
- [x] `RECEIVE_BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` receiver (`SalatSignBootReceiver`, `exported="false"` with action allowlist) auto-launches `MainActivity` on boot when enabled and starts the local server in-process with cold-boot IP retry (zero foreground service / notification permissions, preserving D18).
- [x] TV Settings displays server status, paired device count, `deviceId`, `deviceName`, `roomGroup`, live URL, and compact offline URL QR code.

---

## Phase 3: Multi-TV Group Control & Urgent Notice *(Complete)*

- [x] **3a. TV Group Setup:** Link additional TVs directly from the primary TV's Phone Controller using the second TV's **Pair Phone** 6-digit code (or pasted QR link) (`POST /api/v1/peers/join` → `POST /api/v1/peer/join`), redeeming the 6-digit code via PBKDF2-HMAC proof + ephemeral ECDH (P-256) + AES-256-GCM to exchange a 256-bit group secret + peer list, then immediately pushing the primary TV's config & slides with an authoritative `max + 1` version bump. TV-to-TV requests signed with HMAC-SHA256 + timestamp (`±120s`) + replay-checked nonce (`PeerHmacAuth`); mDNS (`_salatsign._tcp`) discovery refreshes peer IPs automatically.
- [x] **3b. Multi-TV Control:** Browser loads linked peer list (`GET /api/v1/peers`), targets All TVs or Room Groups, pushes config/slides with per-TV delivery status (`POST /api/v1/peers/push`), pulls missing slide/logo images once from origin TV (`GET /api/v1/peer/asset/{kind}/{file}`), and runs offline catch-up on startup (`pullNewerConfigFromPeers`) with highest-version + `deviceId` tiebreaker and revocation-wins paired-device merging while preserving local TV identity/theme/always-on.
- [x] **3c. Urgent Notice:** Custom text + neutral presets, 5/10/15-min expiry or manual clear (`NOTIFY` or `MANAGE` role). Enforced locally from receive time; renders full-screen (`UrgentNoticeScreen`) above schedule/slides and yields to Silent Screen during active Jumu'ah/prayer.

---

## Phase 4: Wall-Clock Multi-TV Slide Sync *(Complete — Decision D25)*

- [x] Replaced Leader/Follower network heartbeats with pure offline wall-clock slot resolution (`WallClockSlideshowScheduler`: `epochSeconds % totalCycleSeconds`) in `MosqueSlideshowViewModel`. All TVs with synced config transition Prayer Schedule, announcements, and built-in slides within ~1 second via Android NTP clocks with zero LAN chatter, zero leader-election failure modes, and immediate re-alignment after Silent Screen or prayer-strike windows.
- [x] Quran verse selection remains intentionally local per TV (`QuranShuffleBag`) using a fixed wall-clock slot width (`25s` when Auto is selected, or configured `10–90s`), so per-TV verse differences or overflow skips never drift slide transitions across TVs.

---

## Phase 5: Critical Emergency *(Deferred)*

- Full-screen red emergency override sitting above Silent Screen, 1-tap presets with confirm step, and `CRITICAL` role once Phases 1–3 are field-tested.
