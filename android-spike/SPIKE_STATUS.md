# Android architecture spike: status

29 November 2026 · **TEST ONLY · synthetic data · not the application · Gate A remains OPEN**

This spike validates the risky Android path (Capacitor bridge, one native Room store and outbox, Glance widgets,
persisted five-second Undo). It contains no accounts, no network code, and none of the family features. Do not
describe it as the app, and do not treat emulator results as results from the Asus phone.

## Evidence key

| Label | Meaning |
|---|---|
| **COMPILED** | Built by Gradle on the Windows machine; signature and manifest inspected |
| **JVM TEST** | Automated test on the Windows JVM (Robolectric SQLite). Not a phone or emulator |
| **EMULATOR** | Observed on the Android 14 (API 34) x86_64 emulator. Not the Asus |
| **PHONE** | Observed on the Asus Zenfone 9. **None yet** |
| **UNTESTED** | Not done |

## What was built

| Piece | Location |
|---|---|
| Bundled React/TypeScript test screen (synthetic tasks, one bridge) | `src/` |
| Capacitor Android project, Kotlin native layer | `android/app/src/main/java/com/familytodo/spike/` |
| Room database, DAO, repository (the one store shared by app and widgets) | `data/` |
| Capacitor bridge plugin (one narrow plugin) | `bridge/FamilyTodoBridgePlugin.kt` |
| Glance widget, per-instance Today/Priority, fit calculation, actions, expiry worker | `widget/` |
| JVM tests | `android/app/src/test/` |
| Build and install scripts | `scripts/` |

## Toolchain actually used (pinned together)

| Item | Version |
|---|---|
| Windows | 11 Pro 10.0.26200, x64, i7-10610U, 31.8 GB RAM |
| Android Studio | 2026.2.2.11 (installed by the owner; used for SDK and emulator tooling) |
| JDK used for builds | Eclipse Temurin **21.0.13.1** portable zip at `C:\Dev\jdk-21` (see F-02) |
| Gradle / Android Gradle Plugin | 8.14.3 / 8.13.0 (Capacitor 8 template pins) |
| Kotlin / KSP / Compose compiler plugin | 2.4.21 / 2.3.14 / 2.4.21 |
| Room / Glance / WorkManager / coroutines | 2.8.5 / 1.2.0 / 2.12.0 / 1.11.0 |
| Capacitor | 8.6.3 |
| compileSdk / targetSdk / minSdk | 36 / 36 / 34 (Android 14 minimum, per DECISIONS.md) |
| Build-tools / platform | 36.0.0 / android-36 |
| Web tooling | Node 26.13.1, npm 12.2.3, React 19.3.1, Vite 7.3.8, TypeScript 7.0.2, Rollup replaced by `@rollup/wasm-node` 4.69.0 (see F-01) |
| Emulator | AVD `familytodo_a14`, Android 14 (API 34) x86_64 google_apis, WHPX accelerated, WebView 113.0.5672.136 |

## Build and install commands

From `android-spike` in PowerShell (JDK 21 at `C:\Dev\jdk-21`, Android SDK from Android Studio):

```powershell
.\scripts\build.ps1                              # web build, cap sync, JVM tests, signed v1 and v2 APKs, SHA256SUMS.txt
.\scripts\install-emulator-or-phone.ps1 -Version 1   # adb install -r of the v1 APK on the one connected device
.\scripts\install-emulator-or-phone.ps1 -Version 2   # manual in-place update (-r keeps data; never uninstall)
```

Outputs are in `release/` (git-ignored): `familytodo-spike-TEST-ONLY-v1.apk`, `...-v2.apk`, `SHA256SUMS.txt`.
The build refuses to run if the signing identity is missing. Builds are byte-for-byte reproducible for unchanged source
(verified: two consecutive builds produced identical hashes).

## APKs (TEST ONLY)

Built from the source in this commit. Both are signed with the same release identity
(certificate SHA-256 `27975be9d4afa4af16da4284420c9869cc753daba6860b2c8e2687526480d327`), `minSdk 34`, `targetSdk 36`,
and **declare no INTERNET permission**.

| File | versionCode | SHA-256 |
|---|---|---|
| `familytodo-spike-TEST-ONLY-v1.apk` | 1 | `82ec9f9fdcd0466b3a611a13699c5c259a4e456365f098014420093424b08262` |
| `familytodo-spike-TEST-ONLY-v2.apk` | 2 | `8b774b53cd2eac739e0f385c6e1d372f2e7c42406f9a0448544fe437fc82dc82` |

Only APK Signature Scheme v2 is present (v3 is not), which Android 14 accepts. Record this before planning any future
signing-key rotation.

Signing identity: `%USERPROFILE%\.familytodo\signing\` (PKCS12 keystore plus a properties file), owner-only permissions,
outside the repository and never committed. **It has not been backed up yet.** See "Next owner actions".

## Results

### COMPILED
- Debug and release builds succeed. Signature verified with `apksigner`. Manifest inspected with `aapt2`.

### JVM TEST (21 tests, all pass)
Repository: top-of-Backlog capture; 200-code-point title limit (201 and blank refused); complete writes task, undo
record and outbox in one transaction; Undo at 4,999 ms restores to the original list and position; Undo at exactly
5,000 ms, 5,001 ms and 60 s refused with completion intact; Priority-full restore falls back to Backlog; stale Undo
token refused after a later completion; rapid completion of two tasks never undoes the wrong one and a double tap is
safe; Priority never exceeds five including 20 concurrent moves; a forced failure rolls back the task change and the
Undo record together; seed data idempotent. Durability: tasks, outbox and the stored Undo deadline survive closing and
reopening the database. Widget fit: only-what-fits, open-list button, tiny widgets, larger fonts.

### EMULATOR (Android 14, API 34)
All of these passed on the emulator after the fixes in F-03 and F-04:

| Check | Result |
|---|---|
| Installs and launches; bundled screen renders; native snapshot over the bridge; no network | PASS |
| Seed: 6 Backlog, 10 Today, 5 Priority; 21 queued create operations from native Room | PASS |
| Widget placed from the launcher; per-instance configuration screen opens; Today and Priority instances independent | PASS |
| Only-what-fits overflow: at 3x2, two rows plus "Open Today · +8 more", manual order, no scrolling | PASS |
| Complete from the widget (writes Room, queues outbox, shows an Undo row) | PASS |
| Widget Undo restores the task (`RESTORED_ORIGINAL`) and queues an undo operation | PASS |
| Undo control removed after the deadline (timings below) | PASS |
| Title tap opens that task's details; Add opens Backlog capture with the input focused; Open Today opens Today | PASS (app process alive) |
| Complete from the widget with the app process **killed** (`kill -9`, pid confirmed absent, widget started a new process) | PASS |
| In-place update v1 to v2 (`adb install -r`): version 2, tasks and outbox identical (6/5/5, 28 ops), widgets kept | PASS |
| Reboot: both widgets return with current data | PASS |
| System font 2.0x: text scales, nothing clipped, two rows plus overflow, 48 dp tap areas | PASS with a cosmetic flaw (F-06) |

**Undo timing (emulator, native event log, device clock):**

| Event | Offset from completion |
|---|---|
| Widget re-rendered with the Undo row | +317 ms (second run: +37 ms) |
| Undo tapped in the widget (second run) | +1,854 ms; widget re-rendered 10 ms later |
| Expiry worker started | +5,213 ms |
| Widget re-rendered without the Undo row | +5,250 ms |

So the control was on screen for about 4.9 s and a stale button could exist for roughly 250 ms after the deadline on this
emulator. A tap in that gap is refused by the stored deadline (JVM-tested as `EXPIRED`). The expiry redraw uses an
ordinary WorkManager job, with no exact-alarm permission and no foreground service. Under Doze or battery restriction
the delay could be longer. **That is unmeasured and needs the Asus.**

### UNTESTED (do not read any of these as passed)
- Everything on the Asus Zenfone 9 (the PHONE label has no entries), including real launcher behaviour, battery restrictions, reboot on hardware, and private installation with the owner's confirmations.
- Widget resize across sizes; Priority-full fallback driven from the widget (JVM-tested only); a tap landing exactly in the stale-button gap on a device.
- Free limited-distribution registration and installing outside the Play Store on the family phone.
- Google sign-in, Supabase, backend security and concurrency, sync, manual backup and restore, iPhone, cost accounts.

## Findings made during this milestone

| ID | Finding | Status |
|---|---|---|
| F-01 | Windows **Smart App Control** (on) blocks unsigned native Node modules (`rolldown`, `rollup`). Not bypassed. Vite 7 plus the official `@rollup/wasm-node` override builds; `esbuild.exe` is allowed. | Worked around; any future tool with unsigned native code may hit this |
| F-02 | Android Studio bundles **JDK 25**, which Gradle 8.14.3 cannot run (class file major version 69). The Studio installer also needs administrator approval. A portable Temurin 21 is used for Gradle. | Worked around |
| F-03 | **Glance stale data:** `provideGlance` runs once per render session; while a session is open `update()` only recomposes. The first version showed the old list and **left the Undo control on screen after its deadline**. Fixed with a process-wide refresh signal and content that reloads from Room. Verified on the emulator. | Fixed |
| F-04 | The list chosen on the configuration screen was ignored because the launcher bound the widget before the choice was saved. Fixed by reading it from Glance state inside the composition. Verified. | Fixed |
| F-05 | Undo control lifetime and the roughly 250 ms stale window are measured above. Correctness does not depend on redraw. | Emulator only |
| F-06 | At 2x font in a narrow widget the footer truncates ("Open Priority · +3 m…"). | Open, cosmetic |
| F-07 | The widget picker preview is Glance's default placeholder. | Open, cosmetic |
| F-08 | Each refresh composes twice per widget (duplicate RENDER log lines). | Open, minor efficiency |
| F-09 | The emulator's WebView is 113; the Asus will have a newer one. WebView version on the phone is untested. | Note |

## Five-second Undo requirement

No change to the requirement is proposed. On the emulator the in-widget five-second Undo works and expires by stored
timestamp. The one real risk, redraw delay under battery restriction, can only be assessed on the phone. If the Asus
shows an unacceptable delay, a concrete alternative will be brought to the owner for approval before anything changes.

## Next owner actions

1. **Back up the signing identity** (needed for every future update): copy the whole folder `C:\Users\X13\.familytodo\signing`
   to storage you control and keep offline (for example an encrypted USB drive). Do not email it or put it in chat. Without
   it, an installed app can never be updated in place.
2. **Tell me when the Asus is available.** I will then give exact steps for developer options, installing the v1 APK, placing
   the two widgets and the v2 update test.
3. Nothing else is needed from you for the Android spike right now.
