/**
 * Test fixtures for the media Worker.
 *
 * Everything a real deployment gets from the platform - the R2 bucket, the Cognito JWKS endpoint,
 * the AppSync membership query - is replaced here by something deterministic. Nothing in this file
 * touches the network, and nothing in it can reach the production bucket.
 *
 * The tokens are real RS256 JWTs signed by a key pair generated fresh for each test run. That is
 * the point: the Worker's verification path runs exactly as it would in production, against a key
 * it has to fetch and a signature it has to check.
 */

import { resetJwksCache } from "../src/auth.js";

export const REGION = "ap-south-1";
export const POOL_ID = "ap-south-1_TESTPOOL";
export const CLIENT_ID = "testclientid1234567890";
export const ISSUER = `https://cognito-idp.${REGION}.amazonaws.com/${POOL_ID}`;
export const JWKS_URI = `${ISSUER}/.well-known/jwks.json`;
export const WORKER_ORIGIN = "https://skyplus-media.example.workers.dev";

/** A household the fixtures use. */
export const HOUSEHOLD = "hh-4f2a";

/** Seconds since the epoch, the unit Cognito uses. */
export function epochSeconds(offsetSeconds = 0) {
  return Math.floor(Date.now() / 1000) + offsetSeconds;
}

/**
 * base64url, without padding.
 *
 * @param {Uint8Array|Buffer} bytes
 * @returns {string}
 */
export function base64Url(bytes) {
  return Buffer.from(bytes)
    .toString("base64")
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");
}

/**
 * A fresh RS256 key pair, plus the JWKS entry that publishes it.
 *
 * @param {string} [kid]
 */
export async function createSigner(kid = "test-kid-1") {
  const pair = await crypto.subtle.generateKey(
    {
      name: "RSASSA-PKCS1-v1_5",
      modulusLength: 2048,
      publicExponent: new Uint8Array([1, 0, 1]),
      hash: "SHA-256",
    },
    true,
    ["sign", "verify"],
  );
  const exported = await crypto.subtle.exportKey("jwk", pair.publicKey);
  return {
    kid,
    privateKey: pair.privateKey,
    jwk: { kty: exported.kty, n: exported.n, e: exported.e, kid, alg: "RS256", use: "sig" },
  };
}

/**
 * Signs a JWT with a signer's private key.
 *
 * @param {object} args
 * @param {CryptoKey} args.privateKey
 * @param {string} args.kid
 * @param {Record<string, unknown>} args.claims
 * @param {Record<string, unknown>} [args.header]
 * @returns {Promise<string>}
 */
export async function signJwt({ privateKey, kid, claims, header }) {
  const head = { alg: "RS256", kid, typ: "JWT", ...(header ?? {}) };
  const encodedHeader = base64Url(Buffer.from(JSON.stringify(head), "utf8"));
  const encodedClaims = base64Url(Buffer.from(JSON.stringify(claims), "utf8"));
  const signingInput = Buffer.from(`${encodedHeader}.${encodedClaims}`, "utf8");
  const signature = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", privateKey, signingInput);
  return `${encodedHeader}.${encodedClaims}.${base64Url(new Uint8Array(signature))}`;
}

/**
 * A complete, valid set of ID-token claims.
 *
 * @param {Record<string, unknown>} [overrides]
 */
export function idClaims(overrides = {}) {
  const now = epochSeconds();
  return {
    sub: "user-sub-1",
    iss: ISSUER,
    aud: CLIENT_ID,
    token_use: "id",
    iat: now,
    exp: now + 3600,
    "cognito:username": "john",
    email: "john@example.in",
    ...overrides,
  };
}

/**
 * An R2 bucket stand-in. Small, in-memory, and impossible to confuse with the real one.
 *
 * @param {Record<string, Uint8Array>} [seed]
 */
export function fakeBucket(seed = {}) {
  const store = new Map(Object.entries(seed));
  return {
    store,
    /**
     * @param {string} key
     * @param {Uint8Array} value
     * @param {object} [options]
     */
    async put(key, value, options = {}) {
      store.set(key, { bytes: value, options });
    },
    /** @param {string} key */
    async get(key) {
      const entry = store.get(key);
      if (!entry) return null;
      // A seeded object is a bare Uint8Array; one written by the Worker is `{ bytes, options }`.
      const bytes = entry.bytes instanceof Uint8Array ? entry.bytes : new Uint8Array(entry);
      const options = entry.options ?? {};
      return {
        body: bytes,
        size: bytes.byteLength,
        httpEtag: '"fixture-etag"',
        writeHttpMetadata(headers) {
          const type = options?.httpMetadata?.contentType ?? "application/octet-stream";
          headers.set("content-type", type);
        },
      };
    },
  };
}

/**
 * A `fetch` that answers the two outbound calls the Worker makes.
 *
 * The membership branch models AppSync with `checkMembership` attached: a caller whose `sub` has a
 * row for the household gets data (an empty list is still success), and anyone else gets
 * `util.unauthorized()`'s `Unauthorized` error.
 *
 * @param {object} args
 * @param {any[]} args.jwks the published keys
 * @param {Map<string, string[]>} [args.members] householdId -> member subs
 * @param {string} [args.callerSub] the subject the fake token carries
 * @param {number} [args.membershipStatus] force a non-200 from AppSync
 * @param {boolean} [args.membershipErrors] return a non-authorization GraphQL error
 */
export function fakeFetch({
  jwks,
  members = new Map(),
  callerSub = "user-sub-1",
  membershipStatus = 200,
  membershipErrors = false,
}) {
  const calls = { jwks: 0, membership: 0 };
  /**
   * @param {RequestInfo|URL} input
   * @param {RequestInit} [init]
   */
  const impl = async (input, init = {}) => {
    const href = String(input);
    if (href === JWKS_URI) {
      calls.jwks += 1;
      return new Response(JSON.stringify({ keys: jwks }), {
        status: 200,
        headers: { "content-type": "application/json" },
      });
    }
    calls.membership += 1;
    if (membershipStatus !== 200) {
      return new Response(JSON.stringify({ message: "no" }), { status: membershipStatus });
    }
    if (membershipErrors) {
      return new Response(JSON.stringify({ errors: [{ message: "Internal failure" }], data: null }), {
        status: 200,
        headers: { "content-type": "application/json" },
      });
    }
    const body = init.body ? JSON.parse(String(init.body)) : {};
    const householdId = body?.variables?.householdId;
    const subs = members.get(householdId) ?? [];
    if (!subs.includes(callerSub)) {
      return new Response(
        JSON.stringify({
          errors: [{ errorType: "Unauthorized", message: "Not Authorized to access listChatMessages" }],
          data: null,
        }),
        { status: 200, headers: { "content-type": "application/json" } },
      );
    }
    return new Response(JSON.stringify({ data: { listChatMessages: [] } }), {
      status: 200,
      headers: { "content-type": "application/json" },
    });
  };
  return { impl, calls };
}

/**
 * A Worker environment.
 *
 * @param {object} args
 * @param {ReturnType<typeof fakeBucket>} args.bucket
 * @param {boolean} [args.authConfigured]
 * @param {boolean} [args.membershipConfigured]
 */
export function fakeEnv({ bucket, authConfigured = true, membershipConfigured = true }) {
  return {
    MEDIA_BUCKET: bucket,
    COGNITO_REGION: authConfigured ? REGION : "",
    COGNITO_USER_POOL_ID: authConfigured ? POOL_ID : "",
    COGNITO_CLIENT_ID: authConfigured ? CLIENT_ID : "",
    MEMBERSHIP_ENDPOINT: membershipConfigured
      ? "https://test.appsync-api.ap-south-1.amazonaws.com/graphql"
      : "",
    MEMBERSHIP_REGION: "ap-south-1",
    // The deployed binding said "false". It must make no difference at all.
    REQUIRE_AUTH: "false",
  };
}

/** A minimal, structurally valid JPEG. */
export function jpegBytes(length = 64) {
  const bytes = new Uint8Array(length);
  bytes.set([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46, 0x00, 0x01]);
  return bytes;
}

/** A minimal, structurally valid PNG. */
export function pngBytes(length = 64) {
  const bytes = new Uint8Array(length);
  bytes.set([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
  return bytes;
}

/**
 * A minimal ISO base media header: a 20 byte `ftyp` box with the given brand.
 *
 * @param {string} brand four characters
 */
export function ftypBytes(brand = "isom", length = 64) {
  const bytes = new Uint8Array(length);
  bytes.set([0x00, 0x00, 0x00, 0x14], 0);
  bytes.set([0x66, 0x74, 0x79, 0x70], 4); // "ftyp"
  for (let i = 0; i < 4; i += 1) bytes[8 + i] = brand.charCodeAt(i);
  return bytes;
}

/**
 * A POST / upload request.
 *
 * @param {object} args
 * @param {string|null} args.token
 * @param {string|null} [args.householdId]
 * @param {Uint8Array} args.bytes
 * @param {string} [args.type] the declared MIME type
 * @param {string} [args.name]
 */
export function uploadRequest({
  token,
  householdId = HOUSEHOLD,
  bytes,
  type = "image/jpeg",
  name = "photo.jpg",
}) {
  const form = new FormData();
  form.append("file", new File([bytes], name, { type }));
  const headers = new Headers();
  if (token) headers.set("authorization", `Bearer ${token}`);
  if (householdId) headers.set("x-household-id", householdId);
  return new Request(`${WORKER_ORIGIN}/`, { method: "POST", headers, body: form });
}

/**
 * A GET /media/<ref> request.
 *
 * @param {object} args
 * @param {string} args.ref
 * @param {string|null} args.token
 */
export function downloadRequest({ ref, token }) {
  const headers = new Headers();
  if (token) headers.set("authorization", `Bearer ${token}`);
  return new Request(`${WORKER_ORIGIN}/media/${ref}`, { method: "GET", headers });
}

/** Clears the module-level JWKS cache so each test starts cold. */
export function resetCache() {
  resetJwksCache();
}
