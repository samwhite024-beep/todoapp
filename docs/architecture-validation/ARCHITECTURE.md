# Family ToDo architecture validation proposal

28 November 2026 · updated 29 November 2026 · Review draft · Full build not approved

The recommended direction is a shared React and TypeScript interface, delivered as an Android application with native widgets and an iPhone home-screen web app. A free managed Postgres backend provides authentication, authorisation and synchronisation. Twelve desktop-browser checks support the local-storage approach. The architecture gate remains open until Android, iPhone, authentication and server tests pass.

> **Update 29 November 2026.** The Android path (Capacitor bridge, one Room store and outbox, Glance widgets, persisted
> Undo) now compiles and passes JVM tests and an Android 14 emulator run. It found one design rule that must carry into
> the real widgets: Glance runs `provideGlance` only when it starts a new render session, so widget content must reload
> from Room on a refresh signal and read its configuration from Glance state inside the composition (ADR-12). Nothing
> here has been run on the Asus, and the backend, sign-in, iPhone and backup gates are untouched. See
> `android-spike/SPIKE_STATUS.md` and VALIDATION.md.

## Platform and component selection

| Component | Proposed selection | Evidence status |
|---|---|---|
| Shared interface | React and TypeScript with Vite | Conventional choice; no production UI implemented |
| Android package | Capacitor with bundled web assets | Official native bridge documented; not compiled here |
| Android data | Room over SQLite, one native repository and transactional outbox | Design selected for prototype; not implemented or tested on Android |
| Android widgets | Kotlin with Jetpack Glance | Supported interactions documented; device test required |
| Android background sync | WorkManager and native sync transport | Design only; no timing guarantee |
| iPhone app | HTTPS home-screen PWA with IndexedDB and service worker | Storage mechanics tested in desktop Chrome; iPhone untested |
| Authentication | Google only through Supabase Auth | Official integration documented; live configuration untested |
| Backend | Supabase Free Postgres and transactional database functions | Documentation reviewed; no project created or database tests run |
| Static hosting | Cloudflare Pages Free on a provider subdomain | Published limits reviewed; no deployment or account billing audit performed |
| Native distribution | Signed Android APK with private manual installation/update | Free limited-distribution route documented; registration/device installation untested |

Capacitor explicitly permits JavaScript-to-Kotlin communication. That supports sharing the interface while retaining a native Android data layer. This is an architectural inference, not evidence that our bridge has been compiled. [Capacitor Android](https://capacitorjs.com/docs/android), [native plugins](https://capacitorjs.com/docs/plugins/android)

```text
Shared interface and task contracts
  |
  +-- iPhone PWA ---- IndexedDB and outbox ---- TypeScript sync adapter
  |
  +-- Android app -- Capacitor bridge -- Room and outbox -- Native sync adapter
                                           ^
                                   Glance widgets

Both sync adapters -> Supabase Auth and narrow database RPCs -> Postgres
```

## One Android database and one session owner

Bundle the web assets in the APK so the Android app can launch without reaching the static host. Route all Android task reads and writes through a narrow native bridge. The app interface, widget completion handlers and sync worker share the Room repository and outbox. They must not maintain separate authoritative task copies in WebView storage and widget preferences.

The native Android layer owns sign-in tokens, token refresh and background requests; the web interface receives account metadata and operation results, not a second refresh-token store. Use a single coordinated token-refresh path. Store sensitive tokens using Android platform-backed protection. Only trusted bundled pages may access the bridge; open external links outside the privileged WebView.

Prototype Google Credential Manager sign-in, exchanging the Google identity token with Supabase. Bind OAuth credentials to the APK package and release-signing configuration as required by the selected flow. The iPhone uses a standard HTTPS OAuth flow with PKCE and exact redirect allowlists. Never place a Google client secret or Supabase service-role key in the app. [Android Google sign-in](https://developer.android.com/identity/sign-in/credential-manager-siwg), [Supabase Google integration](https://supabase.com/docs/guides/auth/social-sign-in/auth-google)

There are necessarily two storage/sync adapters, native Android and browser, but one versioned protocol. Keep contract fixtures shared and execute identical operation scenarios against each adapter. Avoid a general plugin framework or custom distributed merge engine.

## iPhone offline behaviour

Cache only the static app shell. IndexedDB stores account-scoped tasks, queued writes and recoverable conflicting text. Commit a task change and its queued operation in one read-write transaction. Keep unsaved editor text safe when a quota or write error occurs; show the failure instead of reporting a successful save.

Request persistent browser storage where available, explain that clearing website data removes local copies, and sync when the app opens or regains connectivity while running. Do not depend on background synchronisation after the iPhone web app is closed. Requesting persistence does not eliminate all data-loss risks. WebKit documents quotas, eviction and persistence heuristics. [WebKit storage policy](https://webkit.org/blog/14403/updates-to-storage-policy/)

Use versioned service-worker assets and forward-compatible migrations. The validation prototype replaces a service worker without losing data, but has not tested a production schema migration. In the product, avoid forcing a reload while writes or editor changes are pending.

## Android widgets and Undo

Each widget stores its own Today/Priority configuration. Render a fixed number of tasks based on widget size, in manual order, with an Open Today or Open Priority button. Completion writes to Room immediately, updates the affected widget instances and enqueues durable sync work. Title and Add actions start the intended activity directly. Do not rely on in-memory state or a running JavaScript engine. Glance documents both action callbacks and explicit widget updates. [Widget interaction](https://developer.android.com/develop/ui/compose/glance/user-interaction), [widget state and updates](https://developer.android.com/develop/ui/compose/glance/glance-app-widget)

Persist an Undo record with task ID, original list/position, resulting task version and a deadline five seconds after completion. Validate the deadline and version transactionally on tap. If Priority has refilled, restore to Backlog and explain. Requests after the deadline must not undo the completion even if a stale control remains visible.

Prototype prompt display and removal of Undo using supported event-driven updates. Do not request exact-alarm privileges or run an always-on service merely to enforce a five-second timer. The timestamp enforces correctness; control redraw is subject to OS execution. If the prototype cannot provide a usable five-second window, ask the owner to approve a concrete fallback. The short Undo window is the principal remaining widget UX risk. Android's periodic widget refresh is not a five-second timer. [Android widget update guidance](https://developer.android.com/develop/ui/views/appwidgets/advanced)

Phone reboot, process death, completion followed by another completion, and old widget actions must not apply an Undo to the wrong task. Background refresh and sync may be delayed by battery restrictions. Local widget actions should still work; background transfers are eventually reflected when the OS permits sync or the user opens the app. Test on the Asus Zenfone 9 rather than relying solely on an emulator.

## Synchronisation and server authority

Use narrow typed commands carrying operation ID, expected task version and payload. Apply optimistic local changes immediately. Process each account's outgoing queue in order; rebase consecutive local edits onto acknowledged versions. Do not label edits created in the same local queue as cross-device conflicts. Preserve rejected title/notes for manual recovery into a new Backlog task.

The server records operation ID and a digest of the canonical command, with a content-free result. Retrying the same command returns the original outcome; using that ID with different content is rejected. A receipt must never leak task content after a transfer or deletion. A stale client cannot edit someone else's task, reactivate a completed task via a move, or recreate a deleted task under its old ID.

Expose mutations only through controlled database functions; deny direct table INSERT/UPDATE/DELETE privileges to client roles. For privileged functions, use a fixed empty search path with fully qualified objects, explicit grants and explicit identity/ownership checks. Do not assume SECURITY DEFINER functions inherit safe RLS behaviour. Keep administrative credentials confined to an admin deletion endpoint. [Database functions](https://supabase.com/docs/guides/database/functions), [row-level security](https://supabase.com/docs/guides/database/postgres/row-level-security)

Serialize account-affecting changes by locking involved account rows in canonical order before validating capacity, applying ownership changes or allocating change cursors. Priority validation and writes share one transaction. Transfers lock both parties and validate connection and creator permission before changing owner/category/order and creating tracking metadata. Disconnect freezes tracking in the same transaction. Concurrent transfer, disconnect and deletion tests are mandatory.

Maintain content-free per-account change entries. Allocate each account's sequence while holding its account lock; do not assume a global auto-increment number is commit order. Pull changes and return an account high-water mark from a consistent database snapshot. Return current authorised snapshots for changed IDs and removal markers for lost/deleted tasks. Expired cursors trigger a full authorised snapshot without discarding pending local text.

To keep receipts bounded without allowing old deletes to resurrect, tie accepted operation sequences to registered installation streams. Expire an inactive stream only with a documented full-refresh/new-stream recovery path; never replay old stream commands as new creates automatically. Validate receipt pruning and stale-device tests before choosing an exact retention mechanism. Prefer this small explicit protocol to an unbounded receipt log or silent best-effort deduplication.

## Permissions and lifecycle

An owner reads their task content. A sender reads only assignment metadata, never the recipient's task row. A disconnected sender's old tracking remains frozen even if the users reconnect. Creation identity is immutable; Repeat deliberately makes a separate task owned/created by the repeating user.

Normally one device is used, with temporary overlap for replacement. Do not implement a single-device lock. Sign-out clears local data after sync and records the relevant session revocation if immediate rejection is required. Provider refresh-token invalidation alone is not sufficient proof that issued access tokens are rejected. Account deletion marks the app account inactive first so all protected endpoints/RLS reject its access before administrative cleanup runs. Retain only the minimum content-free deletion state needed to prevent replay. Purge task content in server receipts, change logs and assignment projections as well as task rows.

Deletion while offline is locally final after Undo expires; server deletion waits for reconnect. Backup copies have separate documented retention. Do not describe instant deletion from disconnected phones or old backup files as guaranteed.

## Operations and alternatives

Use only static Pages hosting, no Pages Functions or Workers subscription. Use Supabase SQL functions for most business operations; keep any administrative Edge Function minimal and within the Free plan. No runtime AI service, push system, paid domain, cloud build subscription or custom authentication server is required by this proposal.

Retain a versioned encrypted manual backup and release-signing key backup. Propose monthly owner-run database export plus a backup before migrations. Test a restore into an isolated project including account identity mapping and a deletion ledger before presenting the procedure as working. An encrypted database dump alone does not prove restored Google accounts can reach the intended tasks.

React Native plus a separate web interface would add a second UI; a native iOS app would reintroduce the distribution constraint. A web-only Android app does not meet required widgets without additional native packaging. These alternatives are not preferred unless the Capacitor/native-store prototype fails.

## Gate outcome

Proceed with bounded validation of this candidate. Do not approve the full build yet. Required next evidence: compiled Android bridge/widget and private update test; iPhone home-screen OAuth/offline test; live Postgres transaction/permission tests; and manual backup/restore with identity recovery. Twelve desktop checks are a useful start, not substitutes for these gates.
