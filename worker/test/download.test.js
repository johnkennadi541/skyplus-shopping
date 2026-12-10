/**
 * Phase 3 and Phase 5, requirements 10, 11, 12 and 15: private delivery.
 */

import test from "node:test";
import assert from "node:assert/strict";

import { handle } from "../src/worker.js";
import {
  HOUSEHOLD,
  createSigner,
  downloadRequest,
  epochSeconds,
  fakeBucket,
  fakeEnv,
  fakeFetch,
  idClaims,
  jpegBytes,
  resetCache,
  signJwt,
} from "./helpers.js";

const OWNED_REF = `${HOUSEHOLD}/4f2a6c1e-0000-4000-8000-000000000001.jpg`;
const OTHER_REF = "hh-other/4f2a6c1e-0000-4000-8000-000000000002.jpg";
/** What the deployed Worker wrote: no household, and the user's filename. */
const LEGACY_REF = "1699999999999-ab12cd34-photo.jpg";

/**
 * A member of [HOUSEHOLD] with three objects in the bucket.
 *
 * @param {object} [options]
 * @param {Record<string, unknown>} [options.claims]
 */
async function member(options = {}) {
  resetCache();
  const signer = await createSigner();
  const token = await signJwt({
    privateKey: signer.privateKey,
    kid: signer.kid,
    claims: idClaims(options.claims),
  });
  const { impl } = fakeFetch({
    jwks: [signer.jwk],
    members: new Map([
      [HOUSEHOLD, ["user-sub-1"]],
      ["hh-other", ["a-different-person"]],
    ]),
  });
  const bucket = fakeBucket();
  const seeded = { httpMetadata: { contentType: "image/jpeg" } };
  await bucket.put(OWNED_REF, jpegBytes(), seeded);
  await bucket.put(OTHER_REF, jpegBytes(), seeded);
  await bucket.put(LEGACY_REF, jpegBytes(), seeded);
  const env = fakeEnv({ bucket });
  return { token, bucket, env, deps: { fetchImpl: impl, now: Date.now() } };
}

test("11. an unauthenticated download is refused with 401 and returns no bytes", async () => {
  const { env, deps } = await member();
  const response = await handle(downloadRequest({ ref: OWNED_REF, token: null }), env, deps);
  assert.equal(response.status, 401);
  const body = await response.text();
  assert.ok(!body.includes("\ufffd"), "no object bytes may be returned on a refusal");
  assert.equal(response.headers.get("content-type"), "application/json; charset=utf-8");
});

test("10. a cross-household download is refused with 403", async () => {
  const { token, env, deps } = await member();
  const response = await handle(downloadRequest({ ref: OTHER_REF, token }), env, deps);
  assert.equal(response.status, 403);
  assert.equal((await response.json()).error, "not_a_household_member");
});

test("10b. a member's own download succeeds and is marked uncacheable", async () => {
  const { token, env, deps } = await member();
  const response = await handle(downloadRequest({ ref: OWNED_REF, token }), env, deps);
  assert.equal(response.status, 200);
  assert.equal(response.headers.get("cache-control"), "private, no-store, max-age=0");
  assert.equal(response.headers.get("vary"), "Authorization");
  assert.equal(response.headers.get("x-content-type-options"), "nosniff");
  assert.equal(response.headers.get("content-type"), "image/jpeg");
  const bytes = new Uint8Array(await response.arrayBuffer());
  assert.ok(bytes.byteLength > 0);
});

test("12. an expired token cannot open a media reference", async () => {
  const { token, env, deps } = await member({
    claims: { iat: epochSeconds(-7200), exp: epochSeconds(-1) },
  });
  const response = await handle(downloadRequest({ ref: OWNED_REF, token }), env, deps);
  assert.equal(response.status, 401);
  assert.equal((await response.json()).error, "expired_token");
});

test("12b. no response header invites a shared cache to keep private media", async () => {
  const { token, env, deps } = await member();
  const response = await handle(downloadRequest({ ref: OWNED_REF, token }), env, deps);
  const cacheControl = response.headers.get("cache-control") ?? "";
  assert.ok(cacheControl.includes("no-store"), "private media must not be stored");
  assert.ok(!cacheControl.includes("public"), "private media must never be public");
  assert.ok(!/max-age=[1-9]/.test(cacheControl), "private media must not carry a positive max-age");
});

test("15. a legacy media reference is still readable by a signed-in user", async () => {
  const { token, env, deps } = await member();
  const response = await handle(downloadRequest({ ref: LEGACY_REF, token }), env, deps);
  assert.equal(response.status, 200);
  assert.equal(response.headers.get("cache-control"), "private, no-store, max-age=0");
});

test("15b. a legacy media reference is still refused to a caller with no token", async () => {
  const { env, deps } = await member();
  const response = await handle(downloadRequest({ ref: LEGACY_REF, token: null }), env, deps);
  assert.equal(response.status, 401);
});

test("a path traversal attempt is refused with 400", async () => {
  const { token, env, deps } = await member();
  for (const ref of ["..%2Fsecrets", "%2e%2e%2fsecrets", `${HOUSEHOLD}%2F..%2F..%2Fetc`, "a%00b"]) {
    const response = await handle(downloadRequest({ ref, token }), env, deps);
    assert.equal(response.status, 400, `expected 400 for ${ref}`);
  }
});

test("a missing object is 404, not 403, for a member of the owning household", async () => {
  const { token, env, deps } = await member();
  const response = await handle(
    downloadRequest({ ref: `${HOUSEHOLD}/does-not-exist.jpg`, token }),
    env,
    deps,
  );
  assert.equal(response.status, 404);
});

test("healthz answers without a token and exposes nothing", async () => {
  const { env, deps } = await member();
  const response = await handle(
    new Request("https://skyplus-media.example.workers.dev/healthz"),
    env,
    deps,
  );
  assert.equal(response.status, 200);
  assert.deepEqual(await response.json(), { ok: true });
});

test("an unknown route is 404 and an unknown method is not silently accepted", async () => {
  const { env, deps } = await member();
  const notFound = await handle(
    new Request("https://skyplus-media.example.workers.dev/nope"),
    env,
    deps,
  );
  assert.equal(notFound.status, 404);

  const wrongMethod = await handle(
    new Request("https://skyplus-media.example.workers.dev/", { method: "PUT" }),
    env,
    deps,
  );
  assert.equal(wrongMethod.status, 404);
});
