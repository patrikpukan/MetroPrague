# Backend Proxy — Android Plan

## Goal

Load metro data through the Worker in `backend/` so the app contains no Golemio key and release
builds show live departures (decision of 2026-12-24 in `docs/product/decisions.md`).

## Spec rules (Must match)

From `docs/product/features/metro-data-sync.md`, all unchanged: automatic and manual reloads (1),
complete-snapshot replacement (2), failure retention and HTTP error mapping (4), 600 ms pacing and
`Retry-After` handling (5), and the board query (6). The proxy accepts the same paths and passes
Golemio's status codes and `Retry-After` through.

## Implementation

- Point `boardUrl` and `HttpGolemioCatalogueService` at `GOLEMIO_PROXY_URL`; stop sending
  `X-Access-Token`.
- Remove the key from `build.gradle.kts` and the string resources.
- `LiveDeparturesModule` enables live data in every build. `MockDeparturesModule` replaces it in
  instrumentation tests so they stay deterministic and offline.
- Reword the authentication error, because users no longer have a key to fix.

## Tests

- `GolemioBoardServiceTest` checks the proxy URL; `LiveDeparturesModuleTest` checks that app builds
  are live.
- Check that debug and release APKs contain no key, and run a full reload on an emulator.
