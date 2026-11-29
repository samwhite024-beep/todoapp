# Family ToDo remaining validation steps

28 November 2026

The owner confirmed the Asus Zenfone 9 is not currently available and asked for preparation for later testing. No phone installation has been attempted. This sequence closes the architecture gate; it is not the full application implementation plan.

## First prepare Android development tools

The previous Mac lacked a working Java runtime and Android SDK. Inspect the new Windows machine independently and install/configure missing Android tooling there. Android Studio includes a suitable bundled JDK; check the required version for the selected Gradle/Capacitor toolchain before installing another JDK. Use the official Android Studio distribution or an isolated command-line toolchain. An authorised person must accept the applicable SDK licences; do not silently accept them on the owner's behalf. Avoid paid cloud build services. No iOS native tooling or Apple developer account is needed.

Record the JDK, Gradle, Android Gradle Plugin, compile/target SDK and Capacitor versions selected together. Build a blank local Android package before adding widgets. Keep dependencies pinned and provide a one-command build once configured. Do not promise an APK has been built until the compiler succeeds.

For repeatable future builds, retain the Gradle wrapper, package lockfile, SDK version list, release build instructions and a secure signing-key backup. Do not store signing secrets in the source ZIP or send them through chat.

## Minimal Android spike to implement

Limit the prototype to these components:

- A basic Capacitor screen that displays synthetic local tasks and can add one.
- A native Room or SQLite repository, one outbox and one native bridge. SQLiteOpenHelper is an acceptable simpler spike alternative if explicitly recorded; the production storage choice remains subject to review.
- Two independently configured widget instances, one Today and one Priority.
- A completion action that commits locally without launching the app and refreshes the widgets.
- A stored five-second Undo action with task/version/deadline validation, not an in-memory timer as the source of truth.
- Fixed rows showing only what fits, an open-list button, title-to-details and Add-to-Backlog actions.
- A second signed APK with a higher version code to test a manual in-place update.

Use synthetic tasks and no live authentication for the first widget/storage experiment. This proves the bridge and widget architecture only. Add Google login and a single backend write later as separate bounded validation. Do not build categories, family connections, archive screens or the final visual design during this spike.

## Android device session

When the Asus is available:

1. Record model, Android version/build, launcher, WebView version and battery restrictions relevant to the app.
2. Use the approved private install path. If USB debugging is needed, give the owner instructions to enable it and approve this computer. Do not bypass device trust or installation confirmations.
3. Install the signed synthetic-data APK. Place Today and Priority widgets, selecting the views independently.
4. Add a task in the app; check widget order. Complete from the widget while the app is closed; reopen and verify the shared record and outbox agree.
5. Repeat offline. Undo within five seconds, then attempt Undo after five seconds. Check a full-Priority restore falls back to Backlog. Check rapid actions on two tasks do not undo the wrong task.
6. Tap title, Add and Open Today/Open Priority. Confirm Add always targets Backlog. Resize the widget and enlarge system text: controls remain usable and overflow does not become scrolling.
7. Reboot and check the data/widgets. Test under normal battery restrictions. Document delayed refresh separately from lost state. Do not describe Android Settings Force stop as ordinary process closure: it can intentionally stop background execution until the app is reopened.
8. Install the second signed APK over the first. Verify existing tasks, pending operations and widget configuration remain intact. Do not uninstall as an update procedure.
9. Record each observation and exact APK checksum/version. Remove only synthetic test data at the end with the owner's agreement.

## Free service and identity setup

Prepare the configuration before asking the owner to approve deployment:

- Owner-controlled Supabase Free project in a suitable region. No billing upgrade, custom domain, PITR or paid add-on.
- Google Cloud OAuth configuration restricted to basic identity scopes. Keep credentials in local environment/provider console, not chat.
- Android client/package/signing setup for the chosen native token flow; web client and Supabase callback for the iPhone flow.
- Owner-controlled Cloudflare Pages Free static project on its provider hostname. No Functions/Workers paid subscription.
- Exact redirect URLs, appropriate audience/publishing configuration and session handling. Confirm actual Google-account eligibility, including supervised/managed-account restrictions if relevant.

If an account already exists, use it only after confirming ownership and selecting the correct project. A provider Free label is not proof that billing is disabled everywhere. Reading documentation does not count as account setup.

## iPhone device session

After authorising the prepared minimal synthetic-data deployment, open its HTTPS URL on the iPhone 12 and add it to the home screen. Record exact iOS/Safari versions. Sign in with Google from the home-screen app, return to the intended context, close/reopen and confirm session persistence. Test expiry/reauthentication without losing offline text.

Create and edit offline; close/reopen and restart the phone; verify records and queued changes. Apply a safe service-worker/database migration while preserving pending work. Record persistence-request outcome and test a simulated storage-write failure without actually filling the owner's phone. Never instruct the owner to clear Safari website data as a routine fix while unsynced tasks exist.

## Database and security session

Execute tests against actual Postgres/Supabase using at least two synthetic accounts. Cover concurrent Priority moves, duplicate operation retry, same ID/different payload, transfer/retry, invitation races, disconnect/transfer races, direct table access denial, sender status-only visibility, revoked sessions and deleted-account replay. Exercise multiple offline edits to one task before reconnecting, cursor expiry and old/new phone overlap. A browser mock is not a substitute.

Then export the synthetic database, encrypt the export and restore into an isolated environment. Confirm Google identity mapping, account access, tracked deletions and sync cursors after restore. Produce an owner-friendly backup/restore guide only after this works.

## Closing the gate

Update VALIDATION.md with actual passed/failed results and evidence. Resolve any five-second widget Undo limitation through a concrete product decision. Verify configured accounts stay on the accepted free plans. Present the final architecture and remaining noncritical operational limitations to the owner for approval. Begin the full build only after that approval.
