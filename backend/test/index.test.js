import assert from "node:assert/strict";
import { afterEach, test } from "node:test";
import worker from "../src/index.js";

const BOARD =
  "/v2/pid/departureboards?ids%5B%5D=U286Z101P&minutesAfter=60&limit=30&mode=departures&order=real";
const realFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = realFetch;
});

async function call(path, { method = "GET", allowed = true, upstream = () => new Response("{}") } = {}) {
  const sent = [];
  globalThis.fetch = async (url, options) => {
    sent.push({ url, key: options.headers["X-Access-Token"], redirect: options.redirect });
    return upstream();
  };
  const env = {
    GOLEMIO_API_KEY: "test-key",
    RATE_LIMITER: { limit: async () => ({ success: allowed }) },
  };
  const response = await worker.fetch(new Request(`https://proxy.test${path}`, { method }), env);
  return { response, sent };
}

test("forwards a board request with the key and caches it for a minute", async () => {
  const { response, sent } = await call(`/v1${BOARD}`);
  assert.equal(response.status, 200);
  assert.equal(response.headers.get("Cache-Control"), "public, max-age=60");
  assert.deepEqual(sent, [
    { url: `https://api.golemio.cz${BOARD}`, key: "test-key", redirect: "manual" },
  ]);
});

test("caches catalogue requests for an hour", async () => {
  for (const path of [
    "routes?limit=10000",
    "stops?names%5B%5D=And%C4%9Bl&names%5B%5D=I.+P.+Pavlova&limit=10000",
    "trips?stopId=U1Z1P&limit=1000&offset=0",
    "trips?stopId=U1Z1P&limit=1000&offset=10000",
    "trips/991_1%2F2?includeStops=true&includeStopTimes=true",
  ]) {
    const { response, sent } = await call(`/v1/v2/gtfs/${path}`);
    assert.equal(response.headers.get("Cache-Control"), "public, max-age=3600");
    assert.equal(sent[0].url, `https://api.golemio.cz/v2/gtfs/${path}`);
  }
});

test("rejects anything outside the allowlist without calling Golemio", async () => {
  const board = (ids) => `/v1${BOARD.replace("ids%5B%5D=U286Z101P", ids)}`;
  const tooMany = Array.from({ length: 11 }, (_, i) => `ids%5B%5D=U${i}Z1P`).join("&");
  for (const path of [
    BOARD,
    "/v1/v2/vehiclepositions",
    "/v1/v2/pid/departureboards",
    board("ids%5B%5D=evil"),
    board(tooMany),
    // Same request to Golemio, but each would have its own cache entry.
    board("ids[]=U286Z101P"),
    `/v1${BOARD}&extra=1`,
    `/v1${BOARD}&limit=30`,
    "/v1/v2/pid/departureboards?limit=30&minutesAfter=60&ids%5B%5D=U286Z101P&mode=departures&order=real",
    "/v1/v2/gtfs/routes",
    "/v1/v2/gtfs/trips?stopId=U1Z1P&limit=1000&offset=1",
    "/v1/v2/gtfs/trips/991_1",
    "/v1/v2/gtfs/trips/../../vehiclepositions",
  ]) {
    const { response, sent } = await call(path);
    assert.equal(response.status, 404, path);
    assert.equal(sent.length, 0, path);
  }
  assert.equal((await call(`/v1${BOARD}`, { method: "POST" })).response.status, 405);
});

test("rate-limited clients never reach Golemio", async () => {
  const { response, sent } = await call(`/v1${BOARD}`, { allowed: false });
  assert.equal(response.status, 429);
  assert.equal(response.headers.get("Retry-After"), "60");
  assert.equal(sent.length, 0);
});

test("passes Golemio errors on uncached and without their body", async () => {
  const { response } = await call(`/v1${BOARD}`, {
    upstream: () => new Response("details", { status: 429, headers: { "Retry-After": "5" } }),
  });
  assert.equal(response.status, 429);
  assert.equal(response.headers.get("Retry-After"), "5");
  assert.equal(response.headers.get("Cache-Control"), "no-store");
  assert.equal(await response.text(), "");
});

test("reports an unreachable Golemio as 504", async () => {
  const { response } = await call(`/v1${BOARD}`, {
    upstream: () => {
      throw new TypeError("network");
    },
  });
  assert.equal(response.status, 504);
});

test("does not follow redirects, which would leak the key", async () => {
  const { response, sent } = await call(`/v1${BOARD}`, {
    upstream: () => new Response(null, { status: 302, headers: { Location: "https://other.test/" } }),
  });
  assert.equal(response.status, 502);
  assert.equal(response.headers.get("Location"), null);
  assert.equal(sent.length, 1);
});
