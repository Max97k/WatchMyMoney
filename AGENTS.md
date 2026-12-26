# WatchMyMoney

Offline Wear OS app + complication showing real-time salary earnings at 60fps. Modules: `:wear` (main), `:phone` (companion), `:core-model` (shared DTOs). Package `com.watchmymoney`; layers `ui/`, `complication/`, `logic/` (pure calc, `TimeProvider` for test clocks), `data/` (DataStore).

## Commands (Windows: `.\gradlew.bat`)
- Verify before finishing: `test` and `lint`
- Release: `:wear:bundleRelease`; internal sharing: `python scripts/upload_internal_sharing.py`
- Test strategy: `TEST_INFRA.md`; tests live in `wear/src/test/`.

## Rules
- Hoist state; use `remember`/`derivedStateOf` to avoid recomposition in the 60fps ticker.
- Ticker loop must stop in ambient mode / screen off. Complications use system-scheduled updates, no polling. No wake locks.
- Onboarding numpad: positive non-zero integers only, guard overflow.
- No network, analytics or tracking; data stays in local DataStore.
- Conventional commits.
