# Backend Proxy — iOS Plan

## Goal

Load metro data through the Worker in `backend/` so the app contains no Golemio key and Release
builds show live departures (decision of 2026-12-24 in `docs/product/decisions.md`).

## Spec rules (Must match)

From `docs/product/features/metro-data-sync.md`, all unchanged: automatic and manual reloads (1),
complete-snapshot replacement (2), failure retention and HTTP error mapping (4), 600 ms pacing and
`Retry-After` handling (5), and the board query (6).

## Decisions

- `GolemioEndpoints.base` points at the proxy. Paths and queries stay the same, and the proxy accepts
  only those exact queries.
- Requests use `.reloadIgnoringLocalCacheData`. The proxy sends `Cache-Control: max-age` for
  Cloudflare's shared cache; `URLSession.shared` would honor it too, and a reload could then return
  departures from the device.
- `AppConfiguration`, `Config/Info.plist`, and the key build setting are removed, because the key was
  their only content. `Secrets.xcconfig` stays as the optional place for `DEVELOPMENT_TEAM`.
- The unit-test host still uses mock data, so tests never touch the network.
- The authentication error is reworded, because users have no key to fix.

## Tests

- `GolemioEndpointsTests` checks the proxy URLs, `GolemioHTTPClientTests` checks the cache policy and
  that no key is sent, and `MetroPragueAppTests` checks that the app is live outside tests.
- Check that Debug and Release app bundles contain no key, and run a full reload on a simulator.
