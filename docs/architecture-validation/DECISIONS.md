# Family ToDo architecture decisions

28 November 2026

## Product decisions retained

The owner approved an installed Android app with mandatory native widgets, an iPhone home-screen web app without widgets, Google-only sign-in, private Android installation and manual updates. No mandatory recurring fees. Temporary phone-replacement overlap is allowed. Undo is five seconds, including inside Android widgets. Widget overflow shows only what fits plus an open-list button. Manual backups, occasional backend pauses and manual text-conflict recovery are acceptable.

The initial devices are an iPhone 12 on its latest supported updates and an Asus Zenfone 9 running Android 14. Exact iOS/browser versions and Android build/launcher remain device-test inputs. Plan for new phones without guaranteeing unknown future OS behaviour.

The complete product baseline remains in Family_ToDo_Coding_Agent_Handoff.md at the root of this transfer package. This validation pack supplements it; it does not override the owner's full-build gate.

## Engineering decisions proposed

| ID | Decision | Status |
|---|---|---|
| ADR-01 | Shared React/TypeScript UI with Capacitor Android package | Proposed; bridge compiled and exercised on emulator (29 Nov); phone untested |
| ADR-02 | Native Android Room repository/outbox shared by widgets and app | Proposed; JVM tests and emulator pass (29 Nov); phone untested |
| ADR-03 | Native Android layer owns authentication and background sync | Proposed to avoid duplicate refresh-token ownership |
| ADR-04 | IndexedDB plus static-shell service worker for iPhone | Desktop storage mechanics passed; iPhone pending |
| ADR-05 | Supabase Free Auth/Postgres; RPC-controlled mutations and RLS reads | Documentation checked; actual project tests pending |
| ADR-06 | Cloudflare Pages Free static hosting on provider subdomain | Limits checked; live OAuth-domain setup pending |
| ADR-07 | No push or always-on sync; sync on app activity and OS-permitted background Android work | Proposed within PRD refresh constraints |
| ADR-08 | Stored Undo deadlines; no exact-alarm permission or permanent service | Stored-deadline logic JVM-tested; widget redraw about +5.25 s on emulator; battery-restricted phone timing untested |
| ADR-09 | Encrypted manual database backups and separate signing-key backup | Owner accepted manual work; restore method untested |

## Technical defaults for the prototype

Use Android 14 as the minimum support target for this private initial release unless a dependency forces a higher minimum, which would be a blocker. Compile/target the current suitable Android SDK after validating dependency compatibility. Do not unnecessarily promise support for older Android versions. Test iPhone 12 Safari/home-screen behaviour on its actual latest supported version.

Use account-scoped change cursors and content-free replay protection, with a full-refresh path for old devices. Retention numbers for technical logs and receipts are not baseline product choices: select the minimum that remains correct under replay, backup and deletion tests. No automatic completed-task or assignment-history expiry.

Count title/category/notes limits consistently by Unicode code points across JavaScript, Kotlin and Postgres. The desktop prototype tested task-title and notes bounds only; it has no category implementation.

The user receives a Sync unavailable or Sign in to sync state rather than losing local task access when connectivity/backend/auth fails. Recovery text is protected under the same account and may become a new Backlog task; it never revives a deleted or transferred original automatically.

## Decisions requiring the owner

No new product trade-off is needed on current evidence. A change to the five-second widget Undo or a new paid dependency requires a concrete proposal. Full-build approval is requested only after the outstanding evidence gates pass.

The next practical owner involvement is access to the Asus phone for installation/widget tests and owner-controlled free service/OAuth setup. Do not ask for account passwords or private keys in chat. SDK licence acceptance and provider account consent must be completed by an authorised person.

## Engineering decisions added 29 November 2026 (proposed; evidence in SPIKE_STATUS.md)

| ID | Decision | Status |
|---|---|---|
| ADR-10 | Build with JDK 21 (portable Temurin) and Gradle 8.14.3 / AGP 8.13.0, not Android Studio's bundled JDK 25 | Evidence F-02. Revisit when Capacitor moves to Gradle 9 |
| ADR-11 | Web build uses Vite 7 with the official `@rollup/wasm-node` override because Smart App Control blocks unsigned native Node modules | Evidence F-01. Do not weaken Windows security |
| ADR-12 | Widget content must reload from Room on a process-wide refresh signal and read its list from Glance state inside the composition, never capture data once in `provideGlance` | Evidence F-03, F-04. Mandatory for the real widgets |
| ADR-13 | Android manifest: no INTERNET permission in the spike; `allowBackup=false`; minSdk 34 | Spike setting. INTERNET returns with sync as a separate step |
| ADR-14 | Release signing identity kept outside the repository in the user profile with owner-only permissions; owner backs it up offline | Backup pending |

No new product trade-off is requested. The five-second in-widget Undo is retained. A change would need a concrete
proposal after phone measurements.
