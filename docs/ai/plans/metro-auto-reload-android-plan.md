# Automatic Metro Data Reload — Android Plan

## Goal

Reload the full metro catalogue and all station departure boards automatically while the app is
visible, instead of only when the user taps **Settings → Metro data → Reload data**.

## Spec rules (Must match)

From `docs/product/features/metro-data-sync.md` and the 2026-12-15 entry in
`docs/product/decisions.md`:

1. While the app is visible, a full reload runs as soon as the saved snapshot is missing or its last
   successful reload is at least five minutes old; an open app then reloads every five minutes.
2. A failed or skipped automatic attempt waits a full five minutes before the next one, including
   when the app was backgrounded or rotated while that attempt was still running.
3. A backgrounded app does not reload.
4. The manual Settings reload stays available and is not cancelled by leaving Settings.
5. Existing rules still apply: complete-snapshot replacement, failure retention, 600 ms request
   pacing, HTTP 429 handling, and metro-only scope.

## Implementation

- `data/repository/MetroDataAutoReloader.kt` (`@Singleton`): loops on `MetroDataRepository.status`;
  waits until `max(reloadedAtMillis, lastAttemptMillis) + 5 min`, records the attempt time
  **before** calling `reload()`, and returns when `canReload` is false (mock builds).
- `MainActivity` runs it in `lifecycleScope` under `repeatOnLifecycle(Lifecycle.State.STARTED)`,
  so polling stops in the background. The download itself stays in the application scope owned by
  `GolemioMetroDataRepository`, whose mutex keeps a full reload, a manual reload, and the Home
  favorite refresh from overlapping.
- A full reload is about 58 paced requests (~40 s), within Golemio's 20 requests / 8 s per key.

## Tests

- `MetroDataAutoReloaderTest`: immediate reload without data, five-minute cadence, waiting for fresh
  saved data, full-interval wait after failure, full-interval wait after an attempt cancelled by
  leaving the app, and no work when live data is unavailable.
- Existing `GolemioMetroDataRepositoryTest` covers duplicate-reload rejection and failure retention.

## Status

Android implemented; iOS is `behind spec` in `docs/product/parity.md`.
