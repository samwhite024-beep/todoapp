# Android architecture spike: status

29 November 2026, updated 7 December 2026 · **TEST ONLY · synthetic data · not the application · Gate A remains OPEN**

This spike validates the risky Android path (Capacitor bridge, one native Room store and outbox, Glance widgets,
persisted five-second Undo). It contains no accounts, no network code, and none of the family features. Do not
describe it as the app, and do not treat emulator results as results from the Asus phone.

## Evidence key

| Label | Meaning |
|---|---|
| **COMPILED** | Built by Gradle on the Windows machine; signature and manifest inspected |
| **JVM TEST** | Automated test on the Windows JVM (Robolectric SQLite). Not a phone or emulator |
| **EMULATOR** | Observed on the Android 14 (API 34) x86_64 emulator. Not the Asus |
| **PHONE** | Observed on the Asus Zenfone 9 (first session 7 December 2026) |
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
| `familytodo-spike-TEST-ONLY-v1.apk` | 1 | `897c019f5e25c69f2c2f60b57e0c6f6f11d9bc47cda4d438af6e130059f335d5` |
| `familytodo-spike-TEST-ONLY-v2.apk` | 2 | `b04eb1b720dc2708f7f26b34243d3b8e773b2a0e8c60d10d6c57d06aeda15e99` |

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

### PHONE (Asus Zenfone 9, 7 December 2026)

APK installed: the 29 November v1 build (SHA-256 `82ec9f9f...08262`), copied by cable and installed by the owner.
Developer options could not be enabled, so there was no adb access: evidence is the owner's reports, photos (not
committed, as they show personal content) and the in-app native event log. Exact Android build, launcher version and
WebView version were not recorded.

| Check | Evidence | Result |
|---|---|---|
| Private manual install; app opens; native store answers; seed works | Owner photos | PASS |
| Today widget placed and configured; two rows plus "Open Today · +8 more"; dark theme | Owner photo | PASS |
| Widget Undo restores the task to its original place | Event log: Undo at +1,500 ms, `RESTORED_ORIGINAL` | PASS |
| Undo row appears after completion | Event log: +252 ms and +8 ms | PASS |
| Undo row removed after the deadline (cable attached, phone in active use) | Event log: expiry job +5,163 ms, redraw without Undo +5,173 ms | PASS |
| Unplugged, app swiped away, Undo behaviour | Owner report only; no log; idle time short (the 30-minute wait was skipped) | REPORTED WORKING |
| Title, Add and Open Today shortcuts | Owner report | PASS, but title tap was unreliable (F-10, fix not yet verified on a phone) |

The app was uninstalled afterwards because the phone had to be returned.

### UNTESTED (do not read any of these as passed)
- On the Asus: the F-10 tap fix; Priority widget and two instances together; in-place v1 to v2 update; reboot; Undo timing after long idle or under battery saver; Priority-full fallback; large text.
- Widget resize across sizes; Priority-full fallback driven from the widget (JVM-tested only); a tap landing exactly in the stale-button gap on a device.
- Free limited-distribution registration (a manual install worked on 7 December; longer-term requirements are not verified).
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
| F-10 | **Phone:** tapping a task name in the widget often failed, because only the height of the letters was tappable. Title and header now use full-height tap areas. Built and JVM tests pass. | Fixed in source; **not yet verified on a device** |
| F-11 | **Phone, dark theme:** the selected tab's label was nearly unreadable. Now uses fixed high-contrast colours. | Fixed in source; not yet verified on a device |

## Five-second Undo requirement

No change to the requirement is proposed. On the emulator the in-widget five-second Undo works and expires by stored
timestamp. The one real risk, redraw delay under battery restriction, can only be assessed on the phone. If the Asus
shows an unacceptable delay, a concrete alternative will be brought to the owner for approval before anything changes.

## Next owner actions

1. **Back up the signing identity** (needed for every future update): copy the whole folder `C:\Users\X13\.familytodo\signing`
   to storage you control and keep offline (for example an encrypted USB drive). Do not email it or put it in chat. Without
   it, an installed app can never be updated in place.
2. **Next Asus session:** install the new v1 APK, check the task-name tap, add both widgets, install v2 over it, then restart
   the phone. Developer mode is not needed.
