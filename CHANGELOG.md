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
- The official black-and-white CL monogram logo still needs to be added to the repository (see README → Known issues). Until then the previous placeholder artwork is used for the icon/splash.
