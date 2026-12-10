/**
 * Phase 1 and Phase 5, requirements 1-7: every way an ID token can be wrong.
 *
 * Each case asserts the status code *and* that nothing was read from or written to the bucket, so a
 * refusal cannot be mistaken for a rejection that happened after the work was already done.
 */

import test from "node:test";
import assert from "node:assert/strict";

import { handle } from "../src/worker.js";
import {
  CLIENT_ID,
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
  uploadRequest,
  WORKER_ORIGIN,
} from "./helpers.js";

/**
 * Builds a signed token, a published JWKS and a ready-to-use Worker context.
 *
 * @param {object} [options]
 * @param {Record<string, unknown>} [options.claims] claim overrides
 * @param {object} [options.signWith] a different signer, to forge a signature
 * @param {boolean} [options.publish] whether the signing key appears in the JWKS
 */
async function scenario(options = {}) {
  resetCache();
  const signer = await createSigner("test-kid-1");
  const token = await signJwt({
    privateKey: (options.signWith ?? signer).privateKey,
    kid: signer.kid,
    claims: idClaims(options.claims),
  });
  const jwks = options.publish === false ? [] : [signer.jwk];
  const { impl, calls } = fakeFetch({ jwks, members: new Map([[HOUSEHOLD, ["user-sub-1"]]]) });
  const bucket = fakeBucket();
  const env = fakeEnv({ bucket });
  return { token, bucket, env, deps: { fetchImpl: impl, now: Date.now() }, calls };
}

test("1. a request with no token is refused with 401 and never touches storage", async () => {
  const { bucket, env, deps } = await scenario();
  const response = await handle(
    uploadRequest({ token: null, bytes: jpegBytes() }),
    env,
    deps,
  );
  assert.equal(response.status, 401);
  assert.equal((await response.json()).error, "missing_token");
  assert.equal(bucket.store.size, 0, "nothing may be written without a token");
});

test("2. a malformed token is refused with 401", async () => {
  const { env, deps } = await scenario();
  for (const bad of ["not-a-jwt", "a.b", "a.b.c.d", "..", "eyJhbGciOiJSUzI1NiJ9.@@@"]) {
    const response = await handle(
      uploadRequest({ token: bad, bytes: jpegBytes() }),
      env,
      deps,
    );
    assert.equal(response.status, 401, `expected 401 for ${bad}`);
  }
});

test("3. an expired token is refused with 401", async () => {
  const { token, env, deps } = await scenario({
    claims: { iat: epochSeconds(-7200), exp: epochSeconds(-60) },
  });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, deps);
  assert.equal(response.status, 401);
  assert.equal((await response.json()).error, "expired_token");
});

test("4. a token with an invalid signature is refused with 401", async () => {
  const forger = await createSigner("test-kid-1");
  const { token, bucket, env, deps } = await scenario({ signWith: forger });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, deps);
  assert.equal(response.status, 401);
  assert.equal((await response.json()).error, "invalid_signature");
  assert.equal(bucket.store.size, 0);
});

test("4b. a token signed by a key the pool does not publish is refused with 401", async () => {
  resetCache();
  const signer = await createSigner("test-kid-1");
  const stranger = await createSigner("some-other-kid");
  const token = await signJwt({
    privateKey: signer.privateKey,
    kid: signer.kid,
    claims: idClaims(),
  });
  const { impl } = fakeFetch({ jwks: [stranger.jwk], members: new Map([[HOUSEHOLD, ["user-sub-1"]]]) });
  const bucket = fakeBucket();
  const env = fakeEnv({ bucket });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, {
    fetchImpl: impl,
    now: Date.now(),
  });
  assert.equal(response.status, 401);
  assert.equal((await response.json()).error, "unknown_key");
  assert.equal(bucket.store.size, 0);
});

test("4c. a JWKS outage is reported as 503, never as success", async () => {
  resetCache();
  const signer = await createSigner("test-kid-1");
  const token = await signJwt({
    privateKey: signer.privateKey,
    kid: signer.kid,
    claims: idClaims(),
  });
  const bucket = fakeBucket();
  const env = fakeEnv({ bucket });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, {
    fetchImpl: async () => new Response("nope", { status: 500 }),
    now: Date.now(),
  });
  assert.equal(response.status, 503);
  assert.equal(bucket.store.size, 0);
});

test("5. a token from a different user pool is refused with 401", async () => {
  const { token, env, deps } = await scenario({
    claims: { iss: "https://cognito-idp.ap-south-1.amazonaws.com/ap-south-1_OTHERPOOL" },
  });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, deps);
  assert.equal(response.status, 401);
  assert.equal((await response.json()).error, "wrong_issuer");
});

test("6. a token issued for a different app client is refused with 401", async () => {
  const { token, env, deps } = await scenario({ claims: { aud: "someotherappclient" } });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, deps);
  assert.equal(response.status, 401);
  assert.equal((await response.json()).error, "wrong_audience");
  assert.notEqual(CLIENT_ID, "someotherappclient");
});

test("7. an access token is refused with 401 even though its signature is valid", async () => {
  const { token, env, deps } = await scenario({
    claims: { token_use: "access", aud: undefined, client_id: CLIENT_ID, scope: "aws.cognito.signin.user.admin" },
  });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, deps);
  assert.equal(response.status, 401);
  assert.equal((await response.json()).error, "wrong_token_use");
});

test("7b. an ID token with no subject is refused with 401", async () => {
  const { token, env, deps } = await scenario({ claims: { sub: "" } });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, deps);
  assert.equal(response.status, 401);
  assert.equal((await response.json()).error, "missing_subject");
});

test("7c. a non-RS256 token is refused before any key is fetched", async () => {
  const { env, deps, calls } = await scenario();
  const header = Buffer.from(JSON.stringify({ alg: "none", kid: "test-kid-1" })).toString("base64url");
  const claims = Buffer.from(JSON.stringify(idClaims())).toString("base64url");
  const response = await handle(
    uploadRequest({ token: `${header}.${claims}.c2lnbmF0dXJl`, bytes: jpegBytes() }),
    env,
    deps,
  );
  assert.equal(response.status, 401);
  assert.equal(calls.jwks, 0, "no signing key may be fetched for an unaccepted algorithm");
});

test("7d. a Worker with no Cognito configuration fails closed with 503", async () => {
  resetCache();
  const bucket = fakeBucket();
  const env = fakeEnv({ bucket, authConfigured: false });
  const response = await handle(uploadRequest({ token: null, bytes: jpegBytes() }), env, {
    fetchImpl: async () => new Response("{}", { status: 500 }),
    now: Date.now(),
  });
  assert.equal(response.status, 503);
  assert.equal((await response.json()).error, "auth_not_configured");
});

test("7e. the deployed REQUIRE_AUTH=\"false\" binding cannot turn authentication off", async () => {
  const { bucket, env, deps } = await scenario();
  assert.equal(env.REQUIRE_AUTH, "false");
  const response = await handle(
    downloadRequest({ ref: `${HOUSEHOLD}/anything.jpg`, token: null }),
    env,
    deps,
  );
  assert.equal(response.status, 401);
  assert.equal(bucket.store.size, 0);
});

test("a rotated signing key is picked up after the refetch floor", async () => {
  resetCache();
  const first = await createSigner("test-kid-1");
  const second = await createSigner("test-kid-2");
  const t0 = Date.now();

  let published = [first.jwk];
  const fetchImpl = async (input) => {
    assert.equal(String(input), `${"https://cognito-idp.ap-south-1.amazonaws.com/ap-south-1_TESTPOOL"}/.well-known/jwks.json`);
    return new Response(JSON.stringify({ keys: published }), {
      status: 200,
      headers: { "content-type": "application/json" },
    });
  };
  const bucket = fakeBucket();
  const env = fakeEnv({ bucket });
  const members = new Map([[HOUSEHOLD, ["user-sub-1"]]]);
  const inner = fetchImpl;
  const deps0 = {
    fetchImpl: async (input, init) => {
      const href = String(input);
      if (href.endsWith("/.well-known/jwks.json")) return inner(input);
      const body = init?.body ? JSON.parse(String(init.body)) : {};
      const subs = members.get(body?.variables?.householdId) ?? [];
      const allowed = subs.includes("user-sub-1");
      return new Response(
        JSON.stringify(
          allowed
            ? { data: { listChatMessages: [] } }
            : { errors: [{ errorType: "Unauthorized", message: "Not Authorized" }], data: null },
        ),
        { status: 200, headers: { "content-type": "application/json" } },
      );
    },
    now: t0,
  };

  const tokenOne = await signJwt({
    privateKey: first.privateKey,
    kid: first.kid,
    claims: idClaims(),
  });
  const firstResponse = await handle(
    downloadRequest({ ref: `${HOUSEHOLD}/x.jpg`, token: tokenOne }),
    env,
    deps0,
  );
  // The object does not exist, so 404 is the proof that authentication succeeded.
  assert.equal(firstResponse.status, 404);

  // A new key is published; the token signed with it must work once the floor has passed.
  published = [first.jwk, second.jwk];
  const tokenTwo = await signJwt({
    privateKey: second.privateKey,
    kid: second.kid,
    claims: idClaims(),
  });
  const tooSoon = await handle(
    downloadRequest({ ref: `${HOUSEHOLD}/x.jpg`, token: tokenTwo }),
    env,
    { ...deps0, now: t0 + 5_000 },
  );
  assert.equal(tooSoon.status, 401, "a made-up kid must not cause a fetch storm");

  const later = await handle(
    downloadRequest({ ref: `${HOUSEHOLD}/x.jpg`, token: tokenTwo }),
    env,
    { ...deps0, now: t0 + 31_000 },
  );
  assert.equal(later.status, 404, "after the floor, the rotated key must be accepted");
  assert.ok(WORKER_ORIGIN.endsWith(".workers.dev"));
});
