# Changelog — CLEAVE Launcher

All notable changes to CLEAVE Launcher are documented here.

## [1.0.0] — CLEAVE Launcher debut

- Full rebrand to **CLEAVE Launcher** (short brand: **CL**, tagline: *Minecraft Java, Anywhere.*), made by **JIGNESHGAMING**.
- New identity: black / graphite / electric-blue theme across the launcher (accents, PLAY button, icon background).
- New package: `com.cleave.launcher`. Version `1.0.0` (versionCode `1000000`).
- About page rebuilt around CLEAVE: creator credit, YouTube / Instagram / Discord / GitHub buttons (all open the official JIGNESHGAMING channels), real installed-version display and a working **Check for Updates** button backed by the GitHub Releases API.
- Home dashboard brand cluster updated to CLEAVE Launcher / By JIGNESHGAMING, with YouTube and Discord shortcuts.
- GitHub Actions workflow added: builds Debug + Release APKs on every push and publishes releases on `v*` tags.
- Placeholder `google-services.json` so open-source builds work out of the box (Firebase features need a real file — see README).
- Under the hood: the full launcher core is unchanged — accounts (offline / Microsoft / Ely.by), versions, Fabric/Forge/NeoForge/Quilt/OptiFine, mods, modpacks, Skin Studio, performance center, RAM manager, Java runtimes, controls editor, resource packs, shaders, worlds, servers, downloads, files and tools all carry over.

### Known
- None for branding — the official CL monogram is now included (see below).

## [1.1.0] — Advanced tools & accounts

### Added
- **CLEAVE Tools** screen (Settings → Launcher Settings → CLEAVE Tools) grouping the
  new utilities in one place.
- **Playtime tracker** — total time, per-instance and per-version totals, last
  played and the five most recent sessions. Recorded automatically from the game
  activity; never uploaded.
- **Quick Repair** — scans installed versions and libraries for missing or damaged
  files, lists exactly what it found, and can delete only the provably broken
  files so the downloader re-fetches them. Worlds, screenshots and configs are
  never touched.
- **Instance Clone** — duplicates an instance (mods, configs, resource packs) into
  its own `custom_instances/<name>` folder with its own profile entry.
- **Backups** — create/restore/delete ZIP backups of worlds, configs, profiles,
  instances and resource packs. Account tokens are never included; restores are
  ZipSlip-validated and never delete anything outside the archive.
- **Keybind profiles** — save, switch, rename, duplicate, export and delete control
  layouts, with an automatic safety copy before every switch.
- **Offline changelog** — release history bundled as `assets/changelog.json`.
- **Discord account linking** — real OAuth2 authorization-code + PKCE flow with the
  `identify` scope. Requires a Discord application client ID
  (`discord_client_id`); when unset the UI says so honestly instead of faking a
  login. Never used for Minecraft authentication.
- **Hindi translation** (`values-hi`) and a working language selector covering every
  bundled locale.
- **Minimal Mode** — forces all launcher animations off for very low-end devices.

### Changed
- Version 1.1.0 (`versionCode 1010000`).

### Known limitations
- Hindi coverage is a focused first pass (home/About/common strings); untranslated
  strings fall back to English. The new CLEAVE Tools screens still use inline
  English text and are queued for resource extraction.
- Discord linking is inert until a client ID is configured.

## [1.0.2] — Download security hardening

Fixes for the "harmful app" / Play Protect warning. Every change targets a real
cause; nothing disables Android security. Details in `SECURITY.md`.

### Fixed
- **Public release signing key replaced.** `release.keystore` (password
  `cslauncher2026`) and the world-known `debug.keystore` are deleted from the
  repository. Release builds now use a new dedicated **RSA-4096 / SHA-256**
  key with APK Signature Scheme **v1 + v2 + v3**. CI can take the key from
  repository secrets so it never lives in git.
- **Removed `REQUEST_INSTALL_PACKAGES`** — it was declared but never used by any
  code path, and it is one of the strongest "this app installs other apps"
  signals.
- **`android:allowBackup` → false** so account tokens can no longer be pulled
  off the device via `adb backup`.
- **Cleartext HTTP disabled app-wide** via `network_security_config.xml`
  (HTTPS-only, loopback exceptions only).
- **Re-enabled heap pointer tagging** — `allowNativeHeapPointerTagging="false"`
  was switching off a real exploit mitigation.
- **Bundled client integrity fixed.** The catalog pointed at `cs-client-V1+*.jar`
  while the shipped assets are `V2`, so every bundled install failed its SHA-256
  check. Catalog, `SHA256SUMS.txt` and `manifest.json` now match the real files.
- **Debug APK no longer signed with the AOSP debug key.**

### Changed
- Release artifacts are named `CLEAVE-Launcher-<version>-release.apk` and ship
  with a `SHA256SUMS.txt`.
- CI now **fails** if the release APK is unsigned, is `debuggable`, or declares a
  high-risk permission, and publishes the certificate + checksums.
- Remaining `CS LAUNCHER PLUS` text replaced with `CLEAVE Launcher` (89 strings).
- Version 1.0.2 (`versionCode 1000200`).

### Note
- The signing key changed, so Android cannot *update* an installed v1.0.1 —
  uninstall it once, then install v1.0.2.

## [1.0.1] — Official CL logo

- Added the official black-and-white **CL monogram** (used unaltered, on its black background) as:
  - the launcher icon in every density (`mipmap-mdpi` … `mipmap-xxxhdpi`, including round + adaptive foreground),
  - the splash screen (black stage, centered monogram),
  - the home dashboard brand mark and the About page logo (via `cs_logo` / `cl_logo`).
