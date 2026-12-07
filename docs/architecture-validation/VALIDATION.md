# Family ToDo architecture validation evidence

28 November 2026 (macOS browser checks) · updated 29 November 2026 (Windows Android spike) and 7 December 2026 (first Asus session) · Gate A remains open

## Update 7 December 2026: first session on the Asus Zenfone 9

Manual install, Today widget, widget Undo and its removal at about +5.17 s (cable attached, phone in use) passed, from the
in-app event log and owner observation. Widget shortcuts worked but the title tap was unreliable (F-10, since changed,
not yet re-tested). An unplugged, app-closed check was reported working without a log or a long idle period. In-place
update, reboot, Priority widget and battery-restricted timing remain untested on the phone. Detail:
`android-spike/SPIKE_STATUS.md`.

## Update 29 November 2026: Android spike on Windows

Source and full detail: `android-spike/SPIKE_STATUS.md`. Screenshots: `evidence/android-emulator/`.
Evidence labels: COMPILED (Windows build), JVM TEST (Windows JVM, not a phone), EMULATOR (Android 14 API 34 emulator,
not the Asus), PHONE (none yet).

| ID | Check | Evidence | Result |
|---|---|---|---|
| W-01 | Windows toolchain audit and setup (x64, Android Studio, SDK 36, JDK 21, Gradle 8.14.3) | COMPILED | PASS. Android Studio's bundled JDK 25 is unsuitable (F-02) |
| W-02 | Capacitor + Room + Glance + WorkManager project compiles; signed release APKs v1 and v2; same signing certificate; no INTERNET permission | COMPILED | PASS |
| W-03 | 21 repository, Undo, Priority-cap, concurrency, rollback, durability and widget-fit tests | JVM TEST | PASS |
| W-04 | Bundled screen loads, native bridge returns Room snapshot, outbox count shown | EMULATOR | PASS |
| W-05 | Today and Priority widget instances configured independently; manual order; only-what-fits overflow with open-list button | EMULATOR | PASS (after F-04 fix) |
| W-06 | Widget completion writes Room and outbox with the app process killed (`kill -9`, pid confirmed absent) | EMULATOR | PASS |
| W-07 | In-widget Undo within five seconds; control removed after the deadline (about +5.25 s on emulator); expired taps refused by stored deadline | EMULATOR (timing) / JVM TEST (refusal) | PASS on emulator (after F-03 fix); phone timing UNTESTED |
| W-08 | Title tap opens details; Add opens Backlog capture; Open Today opens Today | EMULATOR | PASS (app process alive); cold-start route UNTESTED |
| W-09 | Signed in-place update v1 to v2 keeps tasks, outbox and widgets | EMULATOR | PASS |
| W-10 | Reboot: widgets return with current data | EMULATOR | PASS |
| W-11 | 2x system font: no clipping, tap areas kept | EMULATOR | PASS with cosmetic truncation (F-06) |

**Not tested and not claimed:** everything on the Asus Zenfone 9; battery restriction and Doze effect on Undo redraw;
widget resize across sizes; Priority-full fallback from a widget (JVM-tested only); free limited-distribution
registration; Google sign-in; backend; iPhone; backup and restore.

Key findings: F-01 Smart App Control blocks unsigned native Node modules; F-02 JDK 25 incompatible with Gradle 8.14.3;
**F-03 Glance session staleness left the Undo control visible after its deadline (fixed and re-verified)**; F-04 widget list
choice ignored on first bind (fixed and re-verified). See SPIKE_STATUS.md.

## Result (macOS browser checks, 28 November)

Twelve local desktop-browser checks passed. The experiment supports transactionally storing tasks and their outgoing queue in IndexedDB and retaining them across offline reopening, browser-process termination and a service-worker replacement. This is not an end-to-end application test. No backend, live Google login, Android APK or iPhone test has run.

## Executed checks

Environment: macOS desktop; Node 24.22.3; Chrome 158.0.8127.37; Playwright; isolated temporary browser profile; localhost-only server; synthetic data. The test server and browser were stopped afterward and the temporary profile removed. The host sandbox required an approved local execution escalation for the localhost listener/browser run; the tests did not use the owner's browsing profile.

| ID | Check | Result |
|---|---|---|
| B-01 | Task and outgoing operation commit in one IndexedDB transaction | PASS |
| B-02 | Forced abort after task write and before queue write leaves neither change | PASS |
| B-03 | Cached shell reloads offline and can capture another task | PASS |
| B-04 | Store 1,000 synthetic tasks and queue records; scan title/notes offline | PASS |
| B-05 | SIGKILL the isolated Chrome browser process, relaunch same profile, retain committed records | PASS |
| B-06 | Two tabs race for the final Priority slot; one succeeds and total remains five | PASS |
| B-07 | Move after local completion is rejected without undoing archive state | PASS |
| B-08 | Undo at 4,999 ms restores to Backlog if Priority has refilled | PASS |
| B-09 | Undo at exactly 5,000 ms is rejected without changing completion | PASS |
| B-10 | Overlong title/notes abort atomically; Unicode text round-trips | PASS |
| B-11 | Replace service-worker cache version without losing tasks or queue | PASS |
| B-12 | Reopen offline after worker replacement and read stored tasks | PASS |

The 1,000-record seed transaction took about 64 ms on this desktop. This is not a phone performance measurement or proof of production search responsiveness. The search check scans stored records; no full search UI/index was implemented. B-06 proves local IndexedDB transaction serialisation only, not Postgres locking or cross-device capacity enforcement. Undo tests inject deterministic timestamps; they do not measure widget rendering latency. Browser termination is stronger than a page reload, but it is not a power-loss or phone-reboot durability test.

The prototype intentionally omits production UI, authentication, cloud sync, categories, transfer, deletion, account isolation and encryption. Its local queue rejects duplicate operation IDs; server retry/idempotency behaviour remains untested. The service-worker test replaces a cache version, not the database schema. Do not ship the experiment as the application or claim it fulfils Release 1.

## Documentation checks

Official documentation supports Capacitor's Kotlin bridge, Android widget callbacks and updates, WebKit IndexedDB/persistence APIs, Supabase Google authentication and database functions, Cloudflare static hosting and Google's free private-distribution route. Sources and implications appear in ARCHITECTURE.md and COSTS.md. Documentation checks are separate from executed implementation tests.

## Previous Mac environment findings

- No existing application project was present in the task workspace.
- No applicable ancestor AGENTS.md was found at the inspected workspace path levels.
- java/javac commands are macOS stubs here; running Java reports no runtime.
- No Android SDK/adb/Gradle installation was found in the usual inspected paths or command path. This is not a whole-disk inventory.
- No Docker or Postgres tools were found on the command path. No Postgres test was substituted with SQLite or an in-memory mock.
- Bundled Playwright exists but its downloaded Chromium/WebKit binaries are missing. The actual test used installed Chrome with an isolated profile. It did not use WebKit or control the owner's active browser.
- No provider account credentials were inspected and no external services were provisioned or deployed.

## Outstanding evidence gates

| Gate | Status | Exact evidence still required |
|---|---|---|
| A Android build | **PASSED (COMPILED, 29 Nov)** | Signed Capacitor/Room/Glance spike builds on Windows; v1 and v2 APKs with checksums. Release signing key exists locally; owner backup pending |
| B Android behaviour | **PARTIAL: emulator passed, phone partly passed** | Asus (7 Dec): Today widget, complete/Undo, Undo removal about +5.17 s, shortcuts (title tap needed a fix). Still required on the Asus: tap fix, two instances, reboot, long idle and battery restrictions |
| C Android distribution | **PARTIAL: install passed on Asus, update on emulator only** | Manual private install worked on the Asus; v1 to v2 update preserved data on the emulator. Still required: in-place update on the Asus and any free limited-distribution registration |
| D iPhone | UNTESTED | iPhone 12: add to home screen, offline capture, close/reopen/reboot, quota error behaviour, service-worker/schema update |
| E Google authentication | DOCUMENTED ONLY | Owner-controlled projects; correct minimal scopes and audience; both family accounts; native Android token exchange; iPhone OAuth callback/session persistence; no paid domain dependency |
| F Server invariants | UNTESTED | Actual Postgres concurrent final-slot moves, idempotent replay/payload mismatch, invitation races, atomic transfer/disconnect and revoked ownership |
| G Security/lifecycle | UNTESTED | Direct API denial, sender status-only projection, logout/access-token revocation, inactive-account denial, deletion preventing old-device replay |
| H Sync recovery | UNTESTED | Lost responses, multiple local edits before upload, old-phone overlap, conflict text preserved and expired cursor/full-refresh path |
| I Backup restore | UNTESTED | Real export/restore including Google identity mapping, deletion handling and successful client reauthentication |
| J Actual costs | PARTIAL | Published plan review complete; inspect actual configured Free accounts, quota consequences and zero paid add-ons |

No failing implementation test was observed in the final run. Untested gates remain blockers to claiming full architecture validation.

## Next validation sequence

1. Build the smallest Android prototype first because widgets are essential: one local task list, one Room/outbox bridge, one widget with completion/Undo and configuration. No family feature build yet.
2. Run it on the Asus and demonstrate private installation/update. Resolve any five-second Undo problem with a concrete owner-reviewed alternative.
3. Configure owner-controlled Free Supabase, Google OAuth and static hosting. Keep secrets local; record configuration identifiers without publishing credentials.
4. Deploy only the minimal authenticated synthetic-data web prototype after deployment authorisation. Test on the iPhone home screen.
5. Execute transactional server/security and backup/restore tests. Update this evidence table from observed results.
6. Present the architecture with all critical gates passed for owner approval before full implementation.

## Reproduction

The current Windows transfer ZIP contains this pack, the product handoff, original PRD, Windows instructions and local experiment sources/results. Historical results are preserved in local-browser-spike/prior-evidence/macos-browser-results.json. The portable runner has been adapted for Windows browser discovery, but has not been executed on Windows. Follow the local-browser-spike README. No APK or deployed demo URL is included.
