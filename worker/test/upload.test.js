/**
 * Phase 2 and Phase 5, requirements 8, 9, 13 and 14: who may upload, and what may be uploaded.
 */

import test from "node:test";
import assert from "node:assert/strict";

import { handle } from "../src/worker.js";
import { MAX_BYTES } from "../src/media.js";
import {
  HOUSEHOLD,
  createSigner,
  fakeBucket,
  fakeEnv,
  fakeFetch,
  ftypBytes,
  idClaims,
  jpegBytes,
  pngBytes,
  resetCache,
  signJwt,
  uploadRequest,
} from "./helpers.js";

/**
 * A signed-in member of [HOUSEHOLD], ready to upload.
 *
 * @param {object} [options]
 * @param {Map<string, string[]>} [options.members]
 * @param {boolean} [options.membershipConfigured]
 * @param {boolean} [options.membershipErrors]
 */
async function member(options = {}) {
  resetCache();
  const signer = await createSigner();
  const token = await signJwt({
    privateKey: signer.privateKey,
    kid: signer.kid,
    claims: idClaims(),
  });
  const members = options.members ?? new Map([[HOUSEHOLD, ["user-sub-1"]]]);
  const { impl, calls } = fakeFetch({
    jwks: [signer.jwk],
    members,
    membershipErrors: options.membershipErrors,
  });
  const bucket = fakeBucket();
  const env = fakeEnv({
    bucket,
    membershipConfigured: options.membershipConfigured ?? true,
  });
  return { token, bucket, env, calls, deps: { fetchImpl: impl, now: Date.now() } };
}

test("8. a household member's upload succeeds and returns an opaque, household-scoped reference", async () => {
  const { token, bucket, env, deps } = await member();
  const response = await handle(
    uploadRequest({
      token,
      bytes: jpegBytes(),
      type: "image/jpeg",
      name: "IMG_20241209_school_fees.jpg",
    }),
    env,
    deps,
  );

  assert.equal(response.status, 201);
  const body = await response.json();
  assert.match(body.id, new RegExp(`^${HOUSEHOLD}/[0-9a-f-]{36}\\.jpg$`));
  assert.ok(!body.id.includes("school_fees"), "the user's filename must not appear in the key");
  assert.equal(body.mimeType, "image/jpeg");
  assert.equal(bucket.store.size, 1);
  assert.ok(bucket.store.has(body.id));

  const stored = bucket.store.get(body.id);
  assert.equal(stored.options.httpMetadata.cacheControl, "private, no-store");
  assert.equal(stored.options.customMetadata.householdId, HOUSEHOLD);
  assert.equal(stored.options.customMetadata.uploadedBy, "user-sub-1");

  // The JSON reply itself must not be cacheable either.
  assert.equal(response.headers.get("cache-control"), "no-store");
});

test("8b. an upload from a member of another household is refused with 403", async () => {
  const { token, bucket, env, deps } = await member({
    members: new Map([["hh-other", ["user-sub-1"]]]),
  });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, deps);
  assert.equal(response.status, 403);
  assert.equal((await response.json()).error, "not_a_household_member");
  assert.equal(bucket.store.size, 0);
});

test("8c. an upload with no household header is refused with 400", async () => {
  const { token, bucket, env, deps } = await member();
  const response = await handle(
    uploadRequest({ token, householdId: null, bytes: jpegBytes() }),
    env,
    deps,
  );
  assert.equal(response.status, 400);
  assert.equal((await response.json()).error, "missing_household");
  assert.equal(bucket.store.size, 0);
});

test("8d. an upload when membership cannot be verified fails closed with 503", async () => {
  const { token, bucket, env, deps } = await member({ membershipConfigured: false });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, deps);
  assert.equal(response.status, 503);
  assert.equal((await response.json()).error, "membership_not_configured");
  assert.equal(bucket.store.size, 0, "nothing may be stored while ownership is unproven");
});

test("8e. a membership query that errors fails closed with 503", async () => {
  const { token, bucket, env, deps } = await member({ membershipErrors: true });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, deps);
  assert.equal(response.status, 503);
  assert.equal(bucket.store.size, 0);
});

test("9. a signed-in user who is not a member of the household is refused with 403", async () => {
  const { token, bucket, env, deps } = await member({ members: new Map([[HOUSEHOLD, ["someone-else"]]]) });
  const response = await handle(uploadRequest({ token, bytes: jpegBytes() }), env, deps);
  assert.equal(response.status, 403);
  assert.equal(bucket.store.size, 0);
});

test("9b. a client-supplied member id is ignored; only the token's subject counts", async () => {
  const { token, bucket, env, deps } = await member({ members: new Map([[HOUSEHOLD, ["someone-else"]]]) });
  const form = new FormData();
  form.append("file", new File([jpegBytes()], "photo.jpg", { type: "image/jpeg" }));
  form.append("memberId", "user-sub-1");
  form.append("memberSub", "user-sub-1");
  const request = new Request("https://skyplus-media.example.workers.dev/", {
    method: "POST",
    headers: {
      authorization: `Bearer ${token}`,
      "x-household-id": HOUSEHOLD,
    },
    body: form,
  });
  const response = await handle(request, env, deps);
  assert.equal(response.status, 403);
  assert.equal(bucket.store.size, 0);
});

test("13. an oversized upload is refused with 413", async () => {
  const { token, bucket, env, deps } = await member();
  const tooBig = new Uint8Array(MAX_BYTES + 1024);
  tooBig.set([0xff, 0xd8, 0xff, 0xe0]);
  const response = await handle(uploadRequest({ token, bytes: tooBig }), env, deps);
  assert.equal(response.status, 413);
  assert.equal(bucket.store.size, 0);
});

test("14. a JPEG that is really a PNG is refused with 415", async () => {
  const { token, bucket, env, deps } = await member();
  const response = await handle(
    uploadRequest({ token, bytes: pngBytes(), type: "image/jpeg" }),
    env,
    deps,
  );
  assert.equal(response.status, 415);
  assert.equal((await response.json()).error, "content_type_mismatch");
  assert.equal(bucket.store.size, 0);
});

test("14b. a file with no recognisable signature is refused with 415", async () => {
  const { token, bucket, env, deps } = await member();
  const response = await handle(
    uploadRequest({
      token,
      bytes: new Uint8Array([0x4d, 0x5a, 0x90, 0x00, 0x03, 0x00, 0x00, 0x00]),
      type: "image/jpeg",
    }),
    env,
    deps,
  );
  assert.equal(response.status, 415);
  assert.equal(bucket.store.size, 0);
});

test("14c. a type outside the allowed set is refused with 415", async () => {
  const { token, bucket, env, deps } = await member();
  const response = await handle(
    uploadRequest({ token, bytes: jpegBytes(), type: "text/html" }),
    env,
    deps,
  );
  assert.equal(response.status, 415);
  assert.equal((await response.json()).error, "unsupported_type");
  assert.equal(bucket.store.size, 0);
});

test("14d. a genuine MP4 and a genuine 3GP are both accepted", async () => {
  const { token, env, deps } = await member();
  const mp4 = await handle(
    uploadRequest({ token, bytes: ftypBytes("isom"), type: "video/mp4", name: "clip.mp4" }),
    env,
    deps,
  );
  assert.equal(mp4.status, 201);
  assert.match((await mp4.json()).id, /\.mp4$/);

  const threeGp = await handle(
    uploadRequest({ token, bytes: ftypBytes("3gp4"), type: "video/3gpp", name: "clip.3gp" }),
    env,
    deps,
  );
  assert.equal(threeGp.status, 201);
  assert.match((await threeGp.json()).id, /\.3gp$/);
});
