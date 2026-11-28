# CLEAVE Launcher — Security & Download Verification

This document explains what CLEAVE Launcher does on your device, why Android may
warn about a sideloaded APK, and how to verify that the file you downloaded is
the one this project actually built.

---

## 1. Why Android shows a warning at all

CLEAVE Launcher is **not distributed through Google Play**. Any APK that you
install from a browser or a chat app goes through two independent checks:

| Check | Who shows it | Can we remove it? |
|---|---|---|
| **"Install unknown apps"** prompt | Android, for every sideloaded APK | **No.** It is a system protection. Keep it enabled. |
| **Play Protect / Safe Browsing scan** | Google Play services, on-device | **No.** Never disable Play Protect to install an app. |

Play Protect raises the severity of its warning when an APK is *unverifiable*
(missing or weak signature), requests permissions that are unusual for the app's
category, or performs behaviours that look like malware. Those are the causes we
can and did fix.

CLEAVE Launcher remains a sideloaded app, so Android will always show the plain
"install from unknown source" confirmation. That is expected and correct.

---

## 2. What was fixed in v1.0.2

Every item below was an actual, verifiable problem — not cosmetic.

### 2.1 The release key was public and used a hardcoded password

**Before:** `app_pojavlauncher/release.keystore` was committed to this public
repository with the password `cslauncher2026` written in `build.gradle`. Anyone
could create a malicious APK signed with the same certificate, and scanners
treat a publicly-known signing identity as untrustworthy. The debug build also
used the well-known AOSP `androiddebugkey` (`android`/`android`).

**Now:**
- Both keystores are deleted from the repository and covered by `.gitignore`.
- Release builds use a **new dedicated 4096-bit RSA key**
  (`signing/cleave-release.p12`, alias `cleave`, ~30-year validity, SHA-256),
  signed with **APK Signature Scheme v1 + v2 + v3**.
- The debug build no longer uses a committed key; Gradle generates a
  per-machine `~/.android/debug.keystore` instead.
- CI prefers a keystore supplied through repository secrets
  (`CLEAVE_KEYSTORE_BASE64`, `CLEAVE_STORE_PASSWORD`, `CLEAVE_KEY_ALIAS`,
  `CLEAVE_KEY_PASSWORD`). **The maintainer should switch to secrets** — the
  community key in `signing/` is public by definition (`signing/keystore.properties`
  holds its password), which is fine for reproducible community builds but
  cannot protect against impersonation on third-party sites.

### 2.2 Dead high-risk permissions

| Permission | Status |
|---|---|
| `REQUEST_INSTALL_PACKAGES` | **Removed.** Declared but never referenced anywhere in the code — it only told Android "this app can install other apps". |
| `RECORD_AUDIO` | **Kept, but strictly opt-in.** It exists only so voice-chat mods (Simple Voice Chat) running inside Minecraft can capture audio through the bundled OpenAL after the JRE is installed. It is a runtime permission that is *never* requested at launch — only if you turn on *Settings → Launcher → Microphone*. The launcher itself has no `AudioRecord`/`MediaRecorder` code and never records on its own. |
| `SYSTEM_ALERT_WINDOW`, `MANAGE_EXTERNAL_STORAGE`, accessibility, `QUERY_ALL_PACKAGES` | Never present; CI now **fails the build** if any of these reappear. |

Storage permissions stay declared with `maxSdkVersion="28"` so Android 10+
never asks for broad storage access.

### 2.3 Account tokens could be extracted via backup

`android:allowBackup` was `true`, so `adb backup` / cloud backup could pull the
internal app data (Microsoft refresh tokens, account entries) off the device.
It is now **`false`**.

### 2.4 Cleartext HTTP was implicitly allowed

Added `res/xml/network_security_config.xml`: **cleartext traffic disabled
app-wide**, system trust anchors only, with narrow loopback exceptions for a
local mod server. All launcher traffic (Microsoft/Mojang auth, version
manifests, Modrinth/CurseForge, GitHub update checks and APK downloads) is
HTTPS.

### 2.5 A memory-safety mitigation was switched off

`android:allowNativeHeapPointerTagging="false"` disabled Android's heap pointer
tagging (a real exploit mitigation) for the whole process. Removed — it is back
to the platform default.

### 2.6 Broken bundle integrity check

`CsClientCatalog` pointed at `cs-client-V1+*.jar`, but the shipped assets are
`cs-client-V2+*.jar`. Every bundled install failed its SHA-256 verification.
The catalog, `SHA256SUMS.txt` and `manifest.json` now carry the real file names
and hashes, verified against the committed jars.

### 2.7 CI now proves the build instead of assuming it

The workflow fails if the release APK is unsigned, is `debuggable`, or declares
a high-risk permission, and it publishes SHA-256 checksums with every release.

---

## 3. Verify your download

### 3.1 Checksum

```bash
sha256sum -c SHA256SUMS.txt
# CLEAVE-Launcher-1.0.2-release.apk: OK
```

### 3.2 Signature certificate

```bash
apksigner verify --print-certs CLEAVE-Launcher-1.0.2-release.apk
```

Compare the reported **SHA-256 digest** with the fingerprint of the CLEAVE
release certificate:

```
Certificate DN : CN=CLEAVE Launcher, OU=CLEAVE Launcher Release,
                 O=JIGNESHGAMING, L=Rajkot, ST=Gujarat, C=IN
Valid until    : ~2056
Key            : RSA 4096-bit, SHA-256
```

The exact SHA-256 fingerprint is printed by the CI **"Verify APK signature"**
step of the release run and should be quoted in the release notes. If the
fingerprint of your file differs, **do not install it** — it was not built by
this project.

> v1.0.1 was signed with the old public key. Because the key changed, Android
> will refuse to *update* an installed v1.0.1 — uninstall it once, then install
> v1.0.2. This is a one-time step caused by retiring a compromised key.

---

## 4. What the app actually does with its permissions

| Permission | Why it is needed |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Download game files, mods, and talk to Microsoft/Mojang authentication. |
| `POST_NOTIFICATIONS` | Show download/install progress in the notification shade (Android 13+, optional). |
| `RECORD_AUDIO` | Optional, opt-in only: lets voice-chat mods inside Minecraft use the microphone. Never requested unless you enable it in Settings. |
| `FOREGROUND_SERVICE` (+ `dataSync`, `specialUse`) | Keep a long game download or a running Minecraft session alive when you switch apps. `specialUse` is declared with a human-readable subtype description, as Android requires. |
| `VIBRATE` | Haptic feedback on controls. |
| `WRITE/READ_EXTERNAL_STORAGE` (`maxSdkVersion=28`) | Legacy storage on Android 9 and below only. |
| `INSTALL_SHORTCUT` (`maxSdkVersion=28`) | Legacy home-screen shortcut pinning on Android 9 and below. |

No analytics, no advertising SDK, no telemetry, no background location, no
contacts/SMS/call-log access, no accessibility service, no notification access,
no usage-stats access, no package-visibility sweep (`QUERY_ALL_PACKAGES`).

---

## 5. Things we deliberately did **not** do

- We did **not** disable Play Protect, Safe Browsing, or any Android security
  setting.
- We did **not** instruct users to enable "install from unknown sources" at the
  system level — the per-app prompt stays.
- We did **not** obfuscate the APK to dodge scanners, add a "trusted publisher"
  spoof, or bundle a certificate-pinning bypass.
- We did **not** claim the warning disappears for everyone. Play Protect's
  reputation signals for a new, sideloaded, non-Play app are outside our
  control; what we removed are the concrete, legitimate triggers.

---

## 6. Reporting a vulnerability

Open a private security advisory on
`https://github.com/blazemc125/CL-LAUNCHER/security/advisories/new`, or message
the maintainer on Discord (`https://discord.gg/nyn75Un9MR`). Please do not file
public issues for exploitable problems.
