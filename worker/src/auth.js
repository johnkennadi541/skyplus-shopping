/**
 * Cognito ID-token verification for the media Worker.
 *
 * The rule this file exists to enforce: **no claim is trusted until the signature is checked.**
 * A decoded JWT is public information - anyone can write one. Only a signature made with the user
 * pool's private key proves the token came from Cognito.
 *
 * What is checked, in this order:
 *   1. the token is a three part JWT and its header is readable
 *   2. `alg` is RS256 (Cognito's only signing algorithm; `none` and HS* are refused outright)
 *   3. the `kid` resolves to a key in the pool's JWKS
 *   4. the RS256 signature over `header.payload` verifies against that key
 *   5. `iss` is exactly this pool's issuer
 *   6. `token_use` is `id` (an access token is refused - it has no `aud` and is not proof of identity)
 *   7. `aud` is exactly this app client
 *   8. `exp` is in the future, `iat`/`nbf` are not in the future beyond a small clock skew
 *   9. `sub` is a non-empty string
 *
 * Anything that fails any of those is refused. There is no "log and continue" path.
 */

/** How long a fetched JWKS is reused before it is fetched again. */
const JWKS_TTL_MS = 60 * 60 * 1000;

/**
 * The floor between two forced JWKS fetches.
 *
 * A `kid` we do not know triggers one refetch, so a key rotation is picked up immediately. This
 * floor is what stops a request with a made-up `kid` from turning into a fetch loop against Cognito.
 */
const JWKS_MIN_REFETCH_MS = 30 * 1000;

/** Tolerated clock difference for `iat` / `nbf`. `exp` gets no slack: expiry is expiry. */
const CLOCK_SKEW_SECONDS = 60;

/** @type {Map<string, {keys: any[], fetchedAt: number}>} */
const jwksCache = new Map();

/** A refusal with a stable code the caller can branch on. */
export class AuthError extends Error {
  /**
   * @param {string} code
   * @param {string} [message]
   */
  constructor(code, message) {
    super(message ?? code);
    this.name = "AuthError";
    this.code = code;
  }
}

/**
 * Reads the Cognito configuration out of the Worker environment.
 *
 * Returns `null` when any of the three values is missing. The caller must treat that as
 * "authentication cannot be performed" and refuse the request - never as "authentication passed".
 *
 * @param {Record<string, unknown>} env
 * @returns {{region: string, userPoolId: string, clientId: string, issuer: string, jwksUri: string} | null}
 */
export function readAuthConfig(env) {
  const region = String(env.COGNITO_REGION ?? "").trim();
  const userPoolId = String(env.COGNITO_USER_POOL_ID ?? "").trim();
  const clientId = String(env.COGNITO_CLIENT_ID ?? "").trim();
  if (!region || !userPoolId || !clientId) return null;
  const base = `https://cognito-idp.${region}.amazonaws.com/${userPoolId}`;
  return {
    region,
    userPoolId,
    clientId,
    issuer: base,
    jwksUri: `${base}/.well-known/jwks.json`,
  };
}

/**
 * base64url to bytes, without a dependency.
 *
 * @param {string} value
 * @returns {Uint8Array}
 */
function base64UrlToBytes(value) {
  const normalised = value.replace(/-/g, "+").replace(/_/g, "/");
  const padded = normalised + "=".repeat((4 - (normalised.length % 4)) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

/**
 * Decodes one JWT segment as JSON.
 *
 * @param {string} segment
 * @returns {Record<string, any>}
 */
function decodeSegment(segment) {
  const bytes = base64UrlToBytes(segment);
  const text = new TextDecoder().decode(bytes);
  const parsed = JSON.parse(text);
  if (parsed === null || typeof parsed !== "object" || Array.isArray(parsed)) {
    throw new AuthError("malformed_token", "a JWT segment was not an object");
  }
  return parsed;
}

/**
 * Fetches (or reuses) the pool's signing keys.
 *
 * @param {{jwksUri: string}} config
 * @param {{fetchImpl: typeof fetch, now: number, force?: boolean}} options
 * @returns {Promise<any[]>}
 */
async function signingKeys(config, options) {
  const cached = jwksCache.get(config.jwksUri);
  const age = cached ? options.now - cached.fetchedAt : Infinity;
  if (cached && !options.force && age < JWKS_TTL_MS) return cached.keys;
  if (cached && options.force && age < JWKS_MIN_REFETCH_MS) return cached.keys;

  let response;
  try {
    response = await options.fetchImpl(config.jwksUri, {
      headers: { accept: "application/json" },
    });
  } catch {
    throw new AuthError("jwks_unavailable", "could not reach the Cognito JWKS endpoint");
  }
  if (!response || !response.ok) {
    throw new AuthError("jwks_unavailable", "the Cognito JWKS endpoint refused the request");
  }
  const body = await response.json().catch(() => null);
  const keys = body && Array.isArray(body.keys) ? body.keys : [];
  if (keys.length === 0) {
    throw new AuthError("jwks_unavailable", "the Cognito JWKS endpoint returned no keys");
  }
  jwksCache.set(config.jwksUri, { keys, fetchedAt: options.now });
  return keys;
}

/**
 * Verifies an ID token end to end and returns the identity it proves.
 *
 * @param {string} token the raw JWT, without the `Bearer ` prefix
 * @param {ReturnType<typeof readAuthConfig>} config
 * @param {{fetchImpl?: typeof fetch, now?: number}} [options]
 * @returns {Promise<{sub: string, claims: Record<string, any>}>}
 */
export async function verifyIdToken(token, config, options = {}) {
  if (!config) throw new AuthError("auth_not_configured", "no Cognito configuration");
  const now = options.now ?? Date.now();
  const fetchImpl = options.fetchImpl ?? ((...args) => fetch(...args));

  if (typeof token !== "string" || token.trim() === "") {
    throw new AuthError("missing_token", "no token was supplied");
  }
  const parts = token.split(".");
  if (parts.length !== 3 || parts.some((part) => part.length === 0)) {
    throw new AuthError("malformed_token", "not a three part JWT");
  }

  let header;
  let claims;
  try {
    header = decodeSegment(parts[0]);
    claims = decodeSegment(parts[1]);
  } catch (error) {
    if (error instanceof AuthError) throw error;
    throw new AuthError("malformed_token", "a JWT segment could not be decoded");
  }

  if (header.alg !== "RS256") {
    throw new AuthError("unsupported_algorithm", "only RS256 tokens are accepted");
  }
  if (typeof header.kid !== "string" || header.kid === "") {
    throw new AuthError("malformed_token", "the token has no key id");
  }

  // The signature is checked before any claim is looked at, so a forged token cannot even learn
  // which of its claims we would have objected to.
  let keys = await signingKeys(config, { fetchImpl, now });
  let jwk = keys.find((key) => key && key.kid === header.kid);
  if (!jwk) {
    keys = await signingKeys(config, { fetchImpl, now, force: true });
    jwk = keys.find((key) => key && key.kid === header.kid);
  }
  if (!jwk) {
    throw new AuthError("unknown_key", "the token was signed by a key this pool does not publish");
  }

  let verified = false;
  try {
    const key = await crypto.subtle.importKey(
      "jwk",
      { kty: jwk.kty, n: jwk.n, e: jwk.e, alg: "RS256", ext: true },
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
      false,
      ["verify"],
    );
    verified = await crypto.subtle.verify(
      "RSASSA-PKCS1-v1_5",
      key,
      base64UrlToBytes(parts[2]),
      new TextEncoder().encode(`${parts[0]}.${parts[1]}`),
    );
  } catch {
    verified = false;
  }
  if (!verified) {
    throw new AuthError("invalid_signature", "the token signature did not verify");
  }

  if (claims.iss !== config.issuer) {
    throw new AuthError("wrong_issuer", "the token came from a different user pool");
  }
  if (claims.token_use !== "id") {
    throw new AuthError("wrong_token_use", "an ID token is required");
  }
  if (typeof claims.aud !== "string" || claims.aud !== config.clientId) {
    throw new AuthError("wrong_audience", "the token was issued for a different app client");
  }
  if (typeof claims.exp !== "number" || claims.exp * 1000 <= now) {
    throw new AuthError("expired_token", "the token has expired");
  }
  if (typeof claims.iat === "number" && claims.iat * 1000 > now + CLOCK_SKEW_SECONDS * 1000) {
    throw new AuthError("token_not_yet_valid", "the token is issued in the future");
  }
  if (typeof claims.nbf === "number" && claims.nbf * 1000 > now + CLOCK_SKEW_SECONDS * 1000) {
    throw new AuthError("token_not_yet_valid", "the token is not valid yet");
  }
  if (typeof claims.sub !== "string" || claims.sub.trim() === "") {
    throw new AuthError("missing_subject", "the token identifies nobody");
  }

  return { sub: claims.sub, claims };
}

/** Test hook: forget every cached JWKS so a test starts from a cold cache. */
export function resetJwksCache() {
  jwksCache.clear();
}
