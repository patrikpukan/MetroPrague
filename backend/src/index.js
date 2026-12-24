// The app calls /v1/<Golemio path>, so a later API can live beside this one under /v2.
const PREFIX = "/v1";
const UPSTREAM = "https://api.golemio.cz";
const PLATFORM_ID = /^U\d+Z\d+P$/;

// Seconds to cache each allowed endpoint, or null if the request is not allowed.
function cacheSeconds(pathname, searchParams) {
  if (pathname === "/v2/pid/departureboards") {
    const ids = searchParams.getAll("ids[]");
    const ok = ids.length > 0 && ids.length <= 10 && ids.every((id) => PLATFORM_ID.test(id));
    return ok ? 60 : null;
  }
  if (/^\/v2\/gtfs\/(routes|stops|trips|trips\/[^/]+)$/.test(pathname)) return 3600;
  return null;
}

export default {
  async fetch(request, env) {
    if (request.method !== "GET") return fail(405);
    const url = new URL(request.url);
    if (!url.pathname.startsWith(`${PREFIX}/`)) return fail(404);
    const path = url.pathname.slice(PREFIX.length);
    const ttl = cacheSeconds(path, url.searchParams);
    if (ttl === null) return fail(404);

    const ip = request.headers.get("CF-Connecting-IP") ?? "unknown";
    const { success } = await env.RATE_LIMITER.limit({ key: ip });
    if (!success) return fail(429, "60");

    const upstream = await fetch(UPSTREAM + path + url.search, {
      headers: { "X-Access-Token": env.GOLEMIO_API_KEY, Accept: "application/json" },
      signal: AbortSignal.timeout(9000),
    }).catch(() => null);

    if (!upstream) return fail(504);
    if (!upstream.ok) return fail(upstream.status, upstream.headers.get("Retry-After"));
    return new Response(upstream.body, {
      headers: {
        "Content-Type": "application/json; charset=utf-8",
        "Cache-Control": `public, max-age=${ttl}`,
      },
    });
  },
};

function fail(status, retryAfter) {
  const headers = { "Cache-Control": "no-store" };
  if (retryAfter) headers["Retry-After"] = retryAfter;
  return new Response(null, { status, headers });
}
