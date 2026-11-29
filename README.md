# todoapp

Family ToDo App.

**Status: architecture validation only. The application has not been built.** The full build is gated on the
validation records below and on the product owner's approval of the final architecture.

| Path | What it is |
|---|---|
| `android-spike/` | TEST-ONLY Android architecture spike (Capacitor + Room + Glance widgets). Synthetic data, no network, not the app. Start with `android-spike/SPIKE_STATUS.md` |
| `docs/architecture-validation/` | Architecture, decisions, cost register, validation evidence and the remaining test sequence. Gate A is open |

Never commit signing keys, keystores, `.env` files or APKs. The release signing identity lives outside this repository.
