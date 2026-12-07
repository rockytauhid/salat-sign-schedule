# SalatSchedule — Audio Sources & Licensing Provenance

This document tracks the provenance, licensing, checksums, and attribution for all bundled audio assets in `app-salatschedule/src/main/res/raw/` (SalatSign `app-salatsign` is strictly silent per Decision D18 and bundles no audio).

Every audio asset bundled with the application **must** be listed here with verified licensing evidence before release (Decision D15 / Task H1).

---

## Bundled Audio Registry

### 1. `adhan_standard.ogg`
- **File Name:** `adhan_standard.ogg`
- **Path:** `app-salatschedule/src/main/res/raw/adhan_standard.ogg`
- **SHA-256 Checksum:** `a3cbf83f35d70c8147e52eb5cdc6cc7257637fc42b8f9e181d31dcecb19499f7`
- **Format:** OGG Vorbis, 44.1 kHz, stereo, ~75 kb/s VBR (`-q:a 4`), 2,441,828 bytes (04:17.17)
- **Performer / Artist:** Sheikh Mishary Rashid Alafasy (Kuwait)
- **Status:** **SHIPPED BUILT-IN STANDARD ADHAN** (`AdhanAudioType.DEFAULT_STANDARD`, opted-in per prayer; fresh installs default to `SILENT`)
- **Source / Origin:** `Mishary_Rashid_Alafasy_2_-_Kuwait_(مشاري_راشد_العفاسي_-_الكويت).mp3` from https://github.com/Kiwifu/adhan-mp3
- **License:** Unspecified upstream. Permission requested from the reciter's side at `ai@alafasy.co` (date to be confirmed by owner); reply pending; bundled at the owner's decision. Not licensed under GPL-3.0.
- **Date Added:** 2026-12-06
- **Modifications:** Stripped metadata (`-map_metadata -1`), two-pass EBU R128 loudness normalized (`-16 LUFS`, `-1.5 dBTP`), transcoded to 44.1 kHz OGG Vorbis (`libvorbis -q:a 4`)
- **Attribution Line:** Mishary Rashid Alafasy — Kuwait Adhan

---

### 2. `adhan_fajr.ogg`
- **File Name:** `adhan_fajr.ogg`
- **Path:** `app-salatschedule/src/main/res/raw/adhan_fajr.ogg`
- **SHA-256 Checksum:** `3ec80f4004f3c4fdacaa219c2f68bfe9c4ee945db2e32d0ebdb30b37de5b9ef8`
- **Format:** OGG Vorbis, 44.1 kHz, stereo, ~76 kb/s VBR (`-q:a 4`), 2,756,005 bytes (04:48.50)
- **Performer / Artist:** Sheikh Mishary Rashid Alafasy (Fajr Kuwait — includes *As-salatu khayrum minan-nawm*)
- **Status:** **SHIPPED BUILT-IN FAJR ADHAN** (`AdhanAudioType.DEFAULT_SUBUH`, opted-in for Fajr; fresh installs default to `SILENT`)
- **Source / Origin:** `Mishary_Rashid_Alafasy_4_-_Fajr_Kuwait_(مشاري_راشد_العفاسي_-_فجر_الكويت).mp3` from https://github.com/Kiwifu/adhan-mp3
- **License:** Unspecified upstream. Permission requested from the reciter's side at `ai@alafasy.co` (date to be confirmed by owner); reply pending; bundled at the owner's decision. Not licensed under GPL-3.0.
- **Date Added:** 2026-12-06
- **Modifications:** Stripped metadata (`-map_metadata -1`), two-pass EBU R128 loudness normalized (`-16 LUFS`, `-1.5 dBTP`), transcoded to 44.1 kHz OGG Vorbis (`libvorbis -q:a 4`)
- **Attribution Line:** Mishary Rashid Alafasy — Fajr Kuwait Adhan

---

### 3. `adhan_beep.wav`
- **File Name:** `adhan_beep.wav`
- **Path:** `app-salatschedule/src/main/res/raw/adhan_beep.wav`
- **SHA-256 Checksum:** `efc5168e4c8b77ca296aa4bbe166d9c4235db7ef3a64c5c486dacf6fa15f096f`
- **Format:** RIFF PCM WAV, 44.1 kHz, 16-bit mono, 145,574 bytes (~1.65s)
- **Performer / Artist:** Locally synthesized dual-tone prayer alert chime
- **Status:** **SHIPPED BUILT-IN ALERT** (Beep-Beep notification tone)
- **Source / Origin:** Synthetically generated mathematical sine-wave chime (880 Hz / 1046.5 Hz with soft envelope) created directly in this repository
- **License:** CC0 1.0 Universal (Public Domain Dedication)
- **License URL:** https://creativecommons.org/publicdomain/zero/1.0/
- **Date Added:** 2026-11-24
- **Modifications:** None
- **Attribution Line:** Synthesized Beep-Beep prayer alert tone (CC0)

---

### 4. `reminder_knock.ogg`
- **File Name:** `reminder_knock.ogg`
- **Path:** `app-salatschedule/src/main/res/raw/reminder_knock.ogg`
- **SHA-256 Checksum:** `94b1556a459c5ad7e222eef4b59fad8aea64c9ee22f3422f6d29fe1eed9f4d18`
- **Format:** OGG Vorbis, 44.1 kHz, mono, ~47 kb/s VBR (`-q:a 5`), 10,822 bytes (00:01.85)
- **Performer / Artist:** Locally synthesized warm hollow wooden door knock-knock reminder
- **Status:** **SHIPPED BUILT-IN 15-MINUTE REMINDER** (played when `prePrayerReminderEnabled` is ON; fresh installs default to OFF)
- **Source / Origin:** Synthetically generated damped wooden modal resonance + filtered knuckle transient (double-knock repeated once) created directly in this repository
- **License:** CC0 1.0 Universal (Public Domain Dedication)
- **License URL:** https://creativecommons.org/publicdomain/zero/1.0/
- **Date Added:** 2026-12-06
- **Modifications:** Stripped metadata (`-map_metadata -1`), peak-normalized to `-1.5 dBFS`, transcoded to 44.1 kHz mono OGG Vorbis (`libvorbis -q:a 5`)
- **Attribution Line:** Synthesized wooden knock-knock prayer reminder sound (CC0)

---

## Licensing Requirements & Acceptance Criteria (Decision D15)

All bundled adhan audio files must satisfy the following licensing policy — accepted licenses are CC0, public domain, CC BY, or a signed release from the performer; NonCommercial/NoDerivatives and site-specific licenses are not accepted:

### Accepted Licenses:
1. **CC0 1.0 Universal / Public Domain**
2. **Creative Commons Attribution (CC BY 4.0 / CC BY 3.0)** — requires attribution in the app's About screen and `docs/THIRD_PARTY.md`.
3. **Direct Written Release / Commission Agreement** signed by the recording artist / muezzin granting irrevocable, royalty-free, worldwide redistribution under GPL-3.0-or-later or CC BY.

### Prohibited Sources (STRICT):
- **NonCommercial (NC)** or **NoDerivatives (ND)** licenses (e.g., CC BY-NC, CC BY-ND) — incompatible with open distribution and repository integrity.
- **"Free for personal use"** licenses — does not grant application redistribution rights.
- **Stock audio libraries with restrictive site-specific terms** (Pixabay, Mixkit, Zapsplat, Artlist, Freesound non-commercial) — their terms forbid redistributing raw sound files in public code repositories.
- **YouTube or web rips without explicit written copyright license** (e.g. `Kiwifu/adhan-mp3` repository on GitHub) — prohibited from inclusion in this repository.

### Release Checklist (Play Store Gate):
- **Re-check the audio reply before Play Store submission; if still unanswered, owner decides whether to ship, replace or remove.**

### Fallback Strategy (Release Guarantee):
If properly licensed recordings are not delivered by human task H1 prior to Google Play submission, SalatSign will ship **quiet by default**:
- Per-prayer default adhan audio will be set to `SILENT`.
- Users may freely import their own preferred adhan recordings from a USB flash drive or TV local storage via the in-app file browser (Phase 2.3).
