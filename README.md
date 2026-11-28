<div align="center">

# CLEAVE Launcher

**Minecraft: Java Edition on Android — landscape-first, low-end friendly.**

<sub>Made by JIGNESHGAMING · Minecraft Java, Anywhere.</sub>

<br>

<a href="https://github.com/blazemc125/CL-LAUNCHER/releases/latest"><img src="https://img.shields.io/badge/Download%20APK-Latest%20Release-00B0FF?style=for-the-badge&logo=github&logoColor=white" alt="Download APK"></a>
&nbsp;
<a href="https://discord.gg/nyn75Un9MR"><img src="https://img.shields.io/badge/Discord-Join%20the%20community-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Discord"></a>
&nbsp;
<a href="https://www.youtube.com/@JIGNESH_GAMING-k7j"><img src="https://img.shields.io/badge/YouTube-JIGNESHGAMING-FF0000?style=for-the-badge&logo=youtube&logoColor=white" alt="YouTube"></a>
&nbsp;
<a href="https://www.instagram.com/_jignesh_734"><img src="https://img.shields.io/badge/Instagram-@_jignesh_734-E4405F?style=for-the-badge&logo=instagram&logoColor=white" alt="Instagram"></a>

<br><br>

</div>

---

## What is CLEAVE Launcher?

CLEAVE Launcher lets you play **Minecraft: Java Edition** on your Android phone — every version from the earliest alphas to the newest releases and snapshots, with Fabric, Forge, NeoForge, Quilt, OptiFine, shaders, resource packs and modpacks.

The whole launcher is **forced landscape (horizontal)** — a PC-style interface adapted for mobile, with a left navigation sidebar, main content area and status panel. Portrait mode is never used.

> You need your own Minecraft: Java Edition account to play online. CLEAVE Launcher is not affiliated with Mojang Studios or Microsoft and ships none of their code or assets. Offline accounts are clearly marked as unofficial and are never presented as Microsoft-authenticated accounts.

---

## Features

### Launcher core
- **Landscape-only UI** — sidebar navigation (Home, Versions, Mods, Modpacks, Accounts, Skins, Worlds, Servers, Downloads, Files, Tools, Settings), premium dark graphite theme with electric-blue accents, AMOLED / compact / minimal modes, UI scaling, custom backgrounds.
- **Home dashboard** — player profile with skin preview, selected version/loader, RAM allocation, performance preset, big PLAY button, recently played, news and download status.
- **Profiles** — multiple launcher profiles with separate versions, mods, settings, controls, RAM and game directories.

### Accounts
- **Offline accounts** — custom usernames, multiple profiles, guest profile, Steve/Alex presets, custom skins, per-profile settings and game directories, quick offline launch. Always labelled as unofficial.
- **Microsoft accounts** — official OAuth login, Minecraft Java profile + entitlement verification, multiple accounts, token refresh/reauthentication, secure token storage, skin preview.
- **Ely.by accounts** — supported as an alternative login method.

### Versions, loaders & Java
- **Version manager** — releases, snapshots, historical versions; install / remove / repair / duplicate; favorites and recently played.
- **Mod loaders** — Vanilla, Fabric, Forge, NeoForge, Quilt, OptiFine (where compatible), each as separate profiles.
- **Java runtime manager** — Java 8 / 17 / 21+ runtime downloader with automatic per-version selection, manual override, repair and reinstall.

### Content
- **Mod manager** — import, install, enable/disable, conflict detection, Fabric/Forge/NeoForge identification, backups, search and sorting.
- **Modpack manager** — import/export ZIP and Modrinth/CurseForge formats, separate game directories, installation progress.
- **Skin Studio** — 3D character preview, Steve/Alex models, import/export PNG skins, library, favorites, history, validation.
- **Resource packs & shaders** — install, enable/disable, profiles, compatibility checks, low-end warnings.
- **World manager** — list, rename, duplicate, delete, backup/restore, import/export, playtime tracking.
- **Server manager** — add/edit/remove servers, favorites, quick join, copy IP, real status checks (servers are never shown as online unless actually checked).

### Performance (low-end first)
- **Performance Center** — Potato / Ultra Low / Low / Balanced / Smooth FPS / Custom profiles controlling render distance, simulation distance, graphics, smooth lighting, clouds, particles, mipmap levels, VSync, FPS limiter, resolution scaling, battery saver and more. Every option is a real game setting — no fake FPS promises.
- **RAM Manager** — auto/manual allocation with a slider, device memory detection, safe limits (never allocates all device RAM), per-version and per-profile settings.
- **Device dashboard** — FPS, RAM usage, device RAM, storage info, thermal/battery warnings.

### Controls
- **Controls Editor** — fully customizable touchscreen controls: move/resize buttons, opacity, size, keymapping, presets, import/export layouts, mouse/scroll sensitivity, gamepad support, hide touch controls when a keyboard is connected.

### Downloads, files & tools
- **Download Manager** — real download queue with pause/resume/cancel/retry, speed, progress, file sizes and storage warnings.
- **File Manager** — browse the Minecraft directory (versions, mods, config, saves, screenshots, resource packs, shaders, logs, libraries, assets) using Android's supported file access.
- **Tools Center** — crash log viewer, log copying, integrity checker, repair, storage analyzer, FPS monitor, playtime tracker, session history, JVM/launch argument editors, config backup/restore.

### About & updates
- **About CLEAVE page** (Settings → About) — logo, version, Minecraft compatibility, creator credit, YouTube / Instagram / Discord / GitHub buttons and a **Check for Updates** button that compares the installed version against the latest GitHub release.

---

## Requirements

- Android **9+** (the app also runs on older Android versions, but 9+ is the supported target)
- 64-bit ARM device recommended (arm64-v8a); 32-bit ARM (armeabi-v7a) also supported
- 2 GB RAM minimum — performance profiles adapt to low-end devices
- ~1 GB free storage for the launcher + game files (more for modpacks)
- A Minecraft: Java Edition account for online play (offline mode works without one)

---

## Install

1. Download the latest APK from [Releases](https://github.com/blazemc125/CL-LAUNCHER/releases).
2. Install it on your phone (allow installs from unknown sources if prompted).
3. Open **CLEAVE Launcher** — it opens in landscape. On first launch it downloads the Java runtime it needs.
4. Add an account (offline or Microsoft), pick a version, tap **PLAY**.

---

## Security & safe downloading

Read **[SECURITY.md](SECURITY.md)** for the full picture. Short version:

- The APK is signed with a dedicated **RSA-4096** release certificate using APK
  Signature Scheme **v1 + v2 + v3** — no debug key, no key committed with a
  hardcoded password.
- Every release ships a **`SHA256SUMS.txt`**. Verify before installing:
  ```bash
  sha256sum -c SHA256SUMS.txt
  apksigner verify --print-certs CLEAVE-Launcher-*-release.apk
  ```
- Permissions the app asks for: internet, network state, optional notifications,
  front-service (long downloads / running game), vibrate, legacy storage on
  Android 9 and below, and **opt-in** microphone for voice-chat mods.
- **Not** requested: install-packages, overlay, accessibility, all-files access,
  query-all-packages, contacts/SMS/call-log, location, usage stats.
- Cleartext HTTP is **disabled**; backups are **disabled** so account tokens
  cannot be extracted from the device.
- No analytics, ads, or telemetry.

> **Android will still show an "install from unknown apps" confirmation** — that
> is the system protecting you and it is correct. **Never** disable Play Protect
> to install any app, including this one. Play Protect warnings for new
> sideloaded apps can only be fully resolved by distributing through Google
> Play, which this project does not do.

## Build from source

Requirements: JDK 17, Android SDK platform 34, build-tools 34.0.0, NDK 27.3.13750724.

```bash
./gradlew :app_pojavlauncher:assembleDebug     # debug APK
./gradlew :app_pojavlauncher:assembleRelease   # release APK (signed with the bundled keystore)
```

GitHub Actions (`.github/workflows/android.yml`) builds both APKs on every push to `main` and publishes a GitHub Release on `v*` tags.

> **Firebase:** `app_pojavlauncher/google-services.json` is a placeholder so open-source builds work. Push notifications / remote sync need a real file from your own Firebase project — replace it to enable those features.

---

## Known issues & honest limitations

- **Official CL logo:** the official black-and-white CL monogram is included in the repository (`app_pojavlauncher/src/main/res/drawable-nodpi/cl_logo.png`) and is used for the app icon (all densities), the splash screen, the home brand mark and the About page — unaltered, on its black background.
- **Xbox profile details** (gamertag/avatar) are shown where the Microsoft identity provides them; not every account exposes them.
- **OptiFine** support depends on the version being compatible with the selected Minecraft version.
- **Shaders** on very low-end devices may still be heavy — the launcher warns before enabling them and never forces them.
- **FPS gains are never guaranteed** — performance profiles change real game settings; results depend on your device.

---

## Credits

- **Creator:** JIGNESHGAMING — YouTube: https://www.youtube.com/@JIGNESH_GAMING-k7j · Instagram: https://www.instagram.com/_jignesh_734 · Discord: https://discord.gg/nyn75Un9MR
- **PojavLauncher** (PojavLauncherTeam/PojavLauncher) — the legendary open-source engine this project builds on, based on the original Boardwalk concept by zhuowei.
- **Amethyst** (AngelAuraMC/Amethyst-Android) — the upstream fork providing the launch pipeline and multi-renderer engine (GL4ES, Zink, MobileGlues and more).
- Third-party components (LWJGL, OpenJDK, SDL, ANGLE, Mesa, etc.) remain under their own licenses. See `NOTICE` and `LICENSE`.

## License

GNU General Public License v3.0 — see [LICENSE](LICENSE).

Minecraft is a trademark of Mojang Synergies AB / Microsoft Corporation. CLEAVE Launcher is an independent community project and is NOT affiliated with, endorsed by, or sponsored by Mojang or Microsoft.
