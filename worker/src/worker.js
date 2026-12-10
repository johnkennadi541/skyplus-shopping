/**
 * SkyPlus Shopping - private media endpoint on Cloudflare Workers + R2.
 *
 * ## What changed, and why
 *
 * The deployed Worker served every object at `GET /media/<key>` with
 * `cache-control: public, max-age=31536000, immutable`, and accepted an upload whenever
 * `REQUIRE_AUTH` was not `"true"` - which, in production, it was not. Anyone with a URL could read
 * a family's photos and voice notes, forever, and the URL was a plain `https://` string sitting in
 * a chat row.
 *
 * This version makes the bucket a private store behind an authenticated endpoint:
 *
 *   POST /                 upload   -> 201 { id, url, ... }        requires an ID token + membership
 *   GET  /media/<ref>      download -> the bytes                   requires an ID token + membership
 *   GET  /healthz          liveness -> 200 { ok: true }            no auth, no data
 *
 * Both paths fail closed. If the Cognito configuration is absent the answer is 503, never "allow".
 * If the membership source is absent the answer is 503, never "assume member".
 *
 * ## Why streaming and not short-lived signed URLs
 *
 * The brief allowed either. Signed URLs would need a signing secret in the Worker - a new secret
 * binding on a production Worker, which this change is not permitted to add - and they leak the
 * moment someone forwards the link, because the URL is the credential. Authenticated streaming
 * costs one Worker invocation and one R2 read per view, and the credential is the user's own ID
 * token, which expires in an hour and cannot be forwarded usefully. The trade-off is recorded in
 * `worker/README.md`.
 *
 * ## Bindings this Worker expects
 *
 * Existing (unchanged):  MEDIA_BUCKET     R2 bucket  `skyplus-media`
 * Required, to be added: COGNITO_REGION   plain text  e.g. `ap-south-1`
 *                        COGNITO_USER_POOL_ID plain text
 *                        COGNITO_CLIENT_ID plain text
 *                        MEMBERSHIP_ENDPOINT plain text  the AppSync GraphQL URL
 * Optional:              MEMBERSHIP_REGION, MEMBERSHIP_QUERY
 *
 * The legacy `REQUIRE_AUTH` binding is ignored on purpose. It defaulted to `"false"`, and a switch
 * that can turn authentication off is the bug, not the feature.
 */

import { AuthError, readAuthConfig, verifyIdToken } from "./auth.js";
import { MembershipError, isHouseholdMember, readMembershipConfig } from "./membership.js";
import {
  ALLOWED_TYPES,
  MAX_BYTES,
  buildMediaRef,
  householdOf,
  matchesDeclaredType,
  parseMediaRef,
  servedTypeFor,
} from "./media.js";
import { json, refuse } from "./http.js";

/** Where the upload form puts the file. The Android client writes exactly this field. */
const FILE_FIELD = "file";

/** The household the caller says they are acting in. Checked, never trusted. */
const HOUSEHOLD_HEADER = "x-household-id";

/** Longest household id accepted. A Cognito sub is 36 characters; a household code is shorter. */
const MAX_HOUSEHOLD_LENGTH = 128;

/**
 * @typedef {object} WorkerEnv
 * @property {{get: Function, put: Function}} MEDIA_BUCKET
 */

/**
 * Dependencies a test can replace. Production passes nothing and gets the platform's own `fetch`.
 *
 * @param {object} [overrides]
 */
function dependencies(overrides = {}) {
  return {
    fetchImpl: overrides.fetchImpl ?? ((...args) => fetch(...args)),
    now: overrides.now ?? Date.now(),
  };
}

export default {
  /**
   * @param {Request} request
   * @param {WorkerEnv & Record<string, unknown>} env
   * @param {object} [ctx]
   * @param {object} [overrides] test-only seam; the platform never passes it
   * @returns {Promise<Response>}
   */
  async fetch(request, env, ctx, overrides) {
    return handle(request, env, dependencies(overrides));
  },
};

/**
 * The whole router. Exported so a test can call it with its own dependencies.
 *
 * @param {Request} request
 * @param {WorkerEnv & Record<string, unknown>} env
 * @param {{fetchImpl: typeof fetch, now: number}} deps
 * @returns {Promise<Response>}
 */
export async function handle(request, env, deps) {
  let url;
  try {
    url = new URL(request.url);
  } catch {
    return refuse("bad_request", 400);
  }

  if (request.method === "GET" && url.pathname === "/healthz") {
    return json({ ok: true }, 200);
  }

  if (request.method === "GET" && url.pathname.startsWith("/media/")) {
    return download(request, url, env, deps);
  }

  if (request.method === "POST" && (url.pathname === "/" || url.pathname === "")) {
    return upload(request, url, env, deps);
  }

  return refuse("not_found", 404);
}

/**
 * Authenticates the caller and returns either an identity or the response to send instead.
 *
 * @param {Request} request
 * @param {WorkerEnv & Record<string, unknown>} env
 * @param {{fetchImpl: typeof fetch, now: number}} deps
 * @returns {Promise<{identity?: {sub: string, idToken: string}, response?: Response}>}
 */
async function authenticate(request, env, deps) {
  const config = readAuthConfig(env);
  if (!config) {
    // Fail closed. A Worker with no pool configured cannot prove anything about anybody.
    return { response: refuse("auth_not_configured", 503) };
  }

  const header = request.headers.get("authorization") ?? "";
  const match = /^Bearer\s+(\S+)$/i.exec(header.trim());
  if (!match) {
    return { response: refuse("missing_token", 401, { hint: "send Authorization: Bearer <id token>" }) };
  }

  try {
    const verified = await verifyIdToken(match[1], config, {
      fetchImpl: deps.fetchImpl,
      now: deps.now,
    });
    return { identity: { sub: verified.sub, idToken: match[1] } };
  } catch (error) {
    if (error instanceof AuthError && error.code === "jwks_unavailable") {
      return { response: refuse("auth_unavailable", 503) };
    }
    if (error instanceof AuthError) {
      return { response: refuse(error.code, 401) };
    }
    return { response: refuse("invalid_token", 401) };
  }
}

/**
 * Confirms the caller belongs to the household, using the caller's own token.
 *
 * @param {object} args
 * @param {string} args.householdId
 * @param {{sub: string, idToken: string}} args.identity
 * @param {WorkerEnv & Record<string, unknown>} args.env
 * @param {{fetchImpl: typeof fetch, now: number}} args.deps
 * @returns {Promise<Response|null>} a refusal, or `null` when the caller is a member
 */
async function requireMembership({ householdId, identity, env, deps }) {
  const config = readMembershipConfig(env);
  if (!config) {
    // Not configured is not permission. Refuse, and say exactly what is missing.
    return refuse("membership_not_configured", 503, {
      hint: "set MEMBERSHIP_ENDPOINT so membership can be verified",
    });
  }
  try {
    const member = await isHouseholdMember({
      config,
      idToken: identity.idToken,
      householdId,
      sub: identity.sub,
      fetchImpl: deps.fetchImpl,
    });
    return member ? null : refuse("not_a_household_member", 403);
  } catch (error) {
    if (error instanceof MembershipError) {
      if (error.code === "membership_unavailable" || error.code === "membership_query_failed") {
        return refuse(error.code, 503);
      }
      return refuse(error.code, 403);
    }
    return refuse("membership_check_failed", 503);
  }
}

/**
 * POST / - stores one file and answers with its reference.
 *
 * @param {Request} request
 * @param {URL} url
 * @param {WorkerEnv & Record<string, unknown>} env
 * @param {{fetchImpl: typeof fetch, now: number}} deps
 * @returns {Promise<Response>}
 */
async function upload(request, url, env, deps) {
  const auth = await authenticate(request, env, deps);
  if (auth.response) return auth.response;
  const identity = auth.identity;

  const householdId = (request.headers.get(HOUSEHOLD_HEADER) ?? "").trim();
  if (!householdId) {
    return refuse("missing_household", 400, { hint: `send ${HOUSEHOLD_HEADER}` });
  }
  if (householdId.length > MAX_HOUSEHOLD_LENGTH) {
    return refuse("bad_household", 400);
  }

  // Membership is checked before a single byte is buffered: an unauthorised upload should cost the
  // Worker nothing, and should not be able to make it allocate 26 MB first.
  const membership = await requireMembership({ householdId, identity, env, deps });
  if (membership) return membership;

  const contentType = request.headers.get("content-type") ?? "";
  if (!contentType.toLowerCase().includes("multipart/form-data")) {
    return refuse("expected_multipart", 415);
  }

  const declaredLength = Number(request.headers.get("content-length") ?? "0");
  if (Number.isFinite(declaredLength) && declaredLength > MAX_BYTES) {
    return refuse("file_too_large", 413, { limit: MAX_BYTES });
  }

  let form;
  try {
    form = await request.formData();
  } catch {
    return refuse("unreadable_form", 400);
  }

  const file = form.get(FILE_FIELD);
  if (!file || typeof file === "string" || typeof file.arrayBuffer !== "function") {
    return refuse("missing_file", 400, { hint: `put the file in the field named "${FILE_FIELD}"` });
  }

  const declaredType = String(file.type ?? "").toLowerCase();
  if (!ALLOWED_TYPES.includes(declaredType)) {
    return refuse("unsupported_type", 415, { type: declaredType, allowed: ALLOWED_TYPES });
  }

  const bytes = new Uint8Array(await file.arrayBuffer());
  if (bytes.byteLength === 0) return refuse("empty_file", 400);
  if (bytes.byteLength > MAX_BYTES) return refuse("file_too_large", 413, { limit: MAX_BYTES });

  // The declared type is only a claim. A renamed executable with `image/jpeg` on it stops here.
  if (!matchesDeclaredType(declaredType, bytes)) {
    return refuse("content_type_mismatch", 415, { type: declaredType });
  }

  const ref = buildMediaRef(householdId, declaredType);
  const storedType = servedTypeFor(declaredType);

  try {
    await env.MEDIA_BUCKET.put(ref, bytes, {
      httpMetadata: {
        contentType: storedType,
        // Belt and braces: the Worker sets its own headers on every read, and this metadata is
        // what a direct bucket read would see. It must never say "public".
        cacheControl: "private, no-store",
      },
      customMetadata: {
        // Who owns it, recorded with the object as well as in the key, so an audit can answer
        // "whose is this" from the bucket alone.
        householdId,
        uploadedBy: identity.sub,
      },
    });
  } catch {
    return refuse("storage_failed", 502);
  }

  return json(
    {
      id: ref,
      // Absolute, so a client that only understands `url` still works. The app stores `id`.
      url: `${url.origin}/media/${ref}`,
      mimeType: storedType,
      size: bytes.byteLength,
    },
    201,
  );
}

/**
 * GET /media/<ref> - streams one object to a member of the owning household.
 *
 * @param {Request} request
 * @param {URL} url
 * @param {WorkerEnv & Record<string, unknown>} env
 * @param {{fetchImpl: typeof fetch, now: number}} deps
 * @returns {Promise<Response>}
 */
async function download(request, url, env, deps) {
  const auth = await authenticate(request, env, deps);
  if (auth.response) return auth.response;
  const identity = auth.identity;

  const ref = parseMediaRef(url.pathname.slice("/media/".length));
  if (!ref) return refuse("bad_reference", 400);

  const householdId = householdOf(ref);
  if (householdId) {
    const membership = await requireMembership({ householdId, identity, env, deps });
    if (membership) return membership;
  }
  // A legacy key has no household in it, so ownership cannot be resolved. It is still gated on a
  // valid ID token, which is what stops the deployed behaviour (anyone with the URL, forever).
  // See worker/README.md, "Legacy media".

  let object;
  try {
    object = await env.MEDIA_BUCKET.get(ref);
  } catch {
    return refuse("storage_failed", 502);
  }
  if (!object) return refuse("not_found", 404);

  const headers = new Headers();
  if (typeof object.writeHttpMetadata === "function") object.writeHttpMetadata(headers);
  headers.set("content-type", headers.get("content-type") ?? "application/octet-stream");
  headers.set("etag", object.httpEtag ?? "");
  // The whole point: a private object must not be reusable by any cache, shared or on disk.
  headers.set("cache-control", "private, no-store, max-age=0");
  headers.set("vary", "Authorization");
  headers.set("x-content-type-options", "nosniff");
  headers.set("content-disposition", "inline");
  if (typeof object.size === "number") headers.set("content-length", String(object.size));

  return new Response(object.body, { status: 200, headers });
}
