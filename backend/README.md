# MetroPrague backend

A Cloudflare Worker that forwards an allowlist of Golemio requests, adds the API key, and caches the
responses for all users. The apps call `/v1/<Golemio path>`, for example
`https://metroprague-api.pukan.dev/v1/v2/gtfs/routes`.

- Only the exact requests the apps send are accepted, including parameter order. An app change that
  alters a Golemio URL needs a matching change in `src/index.js`, deployed first.
- Departure boards are cached for 60 seconds, catalogue data for one hour.
- Errors are never cached. Golemio's `Retry-After` header is passed on.
- Each client IP gets 120 uncached requests per minute.

## Commands

Run from `backend/`:

```sh
npm install
npm test
npx wrangler login                        # once
npx wrangler secret put GOLEMIO_API_KEY   # before the first deploy, and when the key changes
npx wrangler deploy
```

For `npm run dev`, put `GOLEMIO_API_KEY=...` in the gitignored `.dev.vars`.
