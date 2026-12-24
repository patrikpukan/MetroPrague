// The app calls /v1/<Golemio path>, so a later API can live beside this one under /v2.
const PREFIX = "/v1";
const UPSTREAM = "https://api.golemio.cz";

// The exact requests the apps send, and how many seconds to cache each. The raw query is matched,
// not parsed, because it is part of Cloudflare's cache key: any other spelling or parameter order
// would miss the cache and spend Golemio quota.
const ROUTES = [
  {
    path: /^\/v2\/pid\/departureboards$/,
    query: /^\?(ids%5B%5D=U\d+Z\d+P&){1,10}minutesAfter=60&limit=30&mode=departures&order=real$/,
    ttl: 60,
  },
  { path: /^\/v2\/gtfs\/routes$/, query: /^\?limit=10000$/, ttl: 3600 },
  { path: /^\/v2\/gtfs\/stops$/, query: /^\?(names%5B%5D=[^&]+&){1,100}limit=10000$/, ttl: 3600 },
  {
    path: /^\/v2\/gtfs\/trips$/,
    query: /^\?stopId=U\d+Z\d+P&limit=1000&offset=(0|[1-9]000|10000)$/,
    ttl: 3600,
  },
  {
    path: /^\/v2\/gtfs\/trips\/[^/]+$/,
    query: /^\?includeStops=true&includeStopTimes=true$/,
    ttl: 3600,
  },
];

export default {
  async fetch(request, env) {
    if (request.method !== "GET") return fail(405);
    const url = new URL(request.url);
    if (!url.pathname.startsWith(`${PREFIX}/`)) return fail(404);
    const path = url.pathname.slice(PREFIX.length);
    const route = ROUTES.find((r) => r.path.test(path) && r.query.test(url.search));
    if (!route) return fail(404);

    const ip = request.headers.get("CF-Connecting-IP") ?? "unknown";
    const { success } = await env.RATE_LIMITER.limit({ key: ip });
    if (!success) return fail(429, "60");

    const upstream = await fetch(UPSTREAM + path + url.search, {
      headers: { "X-Access-Token": env.GOLEMIO_API_KEY, Accept: "application/json" },
      // Following a redirect would send the key to whatever host it names.
      redirect: "manual",
      signal: AbortSignal.timeout(9000),
    }).catch(() => null);

    if (!upstream) return fail(504);
    if (upstream.status >= 300 && upstream.status < 400) return fail(502);
    if (!upstream.ok) return fail(upstream.status, upstream.headers.get("Retry-After"));
    return new Response(upstream.body, {
      headers: {
        "Content-Type": "application/json; charset=utf-8",
        "Cache-Control": `public, max-age=${route.ttl}`,
      },
    });
  },
};

function fail(status, retryAfter) {
  const headers = { "Cache-Control": "no-store" };
  if (retryAfter) headers["Retry-After"] = retryAfter;
  return new Response(null, { status, headers });
}
