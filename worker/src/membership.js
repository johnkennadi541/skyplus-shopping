/**
 * "Does this signed-in user belong to this household?" - asked on the server, never answered by the
 * client.
 *
 * The phone cannot be the authority. It holds a local Room copy of the membership table, and a
 * modified app can put whatever it likes in it. So the answer has to come from the system that owns
 * the membership rows.
 *
 * ## What that system actually is
 *
 * `backend/appsync/functions/checkMembership.js` (present in this repository) is pipeline function
 * 1 of 2 for all six household operations. It reads the membership row
 * `{ householdid, membersub: <token sub> }` from the `skyplus-memberships` table and calls
 * `util.unauthorized()` when there is no row. `backend/appsync/README.md` documents the attachment
 * order and warns, correctly, that enforcing against an empty table locks every household out.
 *
 * So membership is **already enforced inside AppSync**, on every read and write, keyed on the same
 * Cognito `sub` this Worker has just verified. The Worker therefore does not need a membership query
 * of its own - and must not invent one, because no `listMemberships` field exists in the schema.
 *
 * ## How the check is made: an authorised operation as the oracle
 *
 * The Worker runs one of those six already-guarded operations with **the caller's own ID token**,
 * and reads the answer:
 *
 *   - AppSync answers with data (even an empty list) -> the caller passed `checkMembership`.
 *   - AppSync answers with an `Unauthorized` error  -> there is no membership row -> not a member.
 *   - Anything else (network, 5xx, a malformed reply) -> cannot tell -> refuse.
 *
 * Using an empty list as *success* rather than as *failure* matters: a household that has not yet
 * sent a chat message must not be told its own members are strangers.
 *
 * ## The dependency, stated plainly
 *
 * This is sound only while the pipelines in `backend/appsync/README.md` are attached and Cognito is
 * the default authorization mode. If they are not deployed, the old unit resolvers answer any
 * signed-in caller for any `householdId`, the oracle sees data, and the Worker would treat a
 * stranger as a member. **Deployment state was not verified** - this branch has no AWS access - and
 * `worker/README.md` records it as the one blocker that must be confirmed before the Worker is
 * deployed.
 */

/**
 * The default oracle.
 *
 * `listChatMessages` is one of the six operations guarded by `checkMembership`, and `id` is the
 * cheapest field it can return. Overridable, because a deployment may want a narrower field or a
 * different guarded operation.
 */
export const DEFAULT_MEMBERSHIP_QUERY =
  "query SkyplusMembership($householdId: ID!) { listChatMessages(householdId: $householdId) { id } }";

/** A refusal the caller can branch on. */
export class MembershipError extends Error {
  /**
   * @param {string} code
   * @param {string} [message]
   */
  constructor(code, message) {
    super(message ?? code);
    this.name = "MembershipError";
    this.code = code;
  }
}

/**
 * Reads the membership-check configuration.
 *
 * @param {Record<string, unknown>} env
 * @returns {{endpoint: string, region: string, query: string} | null} `null` when not configured
 */
export function readMembershipConfig(env) {
  const endpoint = String(env.MEMBERSHIP_ENDPOINT ?? "").trim();
  if (!endpoint) return null;
  return {
    endpoint,
    region: String(env.MEMBERSHIP_REGION ?? "").trim() || "ap-south-1",
    query: String(env.MEMBERSHIP_QUERY ?? "").trim() || DEFAULT_MEMBERSHIP_QUERY,
  };
}

/**
 * Whether a GraphQL error means "you are not allowed", as opposed to "something broke".
 *
 * AppSync's `util.unauthorized()` surfaces as `errorType: "Unauthorized"`; a Cognito-mode rejection
 * surfaces as `UnauthorizedException` or a message containing "Not Authorized".
 *
 * @param {any} error
 * @returns {boolean}
 */
export function isAuthorizationError(error) {
  if (!error || typeof error !== "object") return false;
  const type = String(error.errorType ?? "");
  const message = String(error.message ?? "");
  return (
    /unauthori[sz]ed/i.test(type) ||
    /not authori[sz]ed/i.test(message) ||
    /unauthori[sz]ed/i.test(message)
  );
}

/**
 * The root field of the configured query, so the reply is read from the right key.
 *
 * @param {string} query
 * @returns {string}
 */
export function fieldNameFrom(query) {
  const match = /\{[\s\S]*?([A-Za-z_][A-Za-z0-9_]*)\s*\(/.exec(query);
  return match ? match[1] : "listChatMessages";
}

/**
 * Verifies that `sub` is a member of `householdId`, using the caller's own token.
 *
 * @param {object} args
 * @param {ReturnType<typeof readMembershipConfig>} args.config
 * @param {string} args.idToken the caller's own verified ID token
 * @param {string} args.householdId
 * @param {string} args.sub the subject taken from the verified token, never from the request body
 * @param {typeof fetch} [args.fetchImpl]
 * @param {number} [args.timeoutMs]
 * @returns {Promise<boolean>}
 */
export async function isHouseholdMember({
  config,
  idToken,
  householdId,
  sub,
  fetchImpl,
  timeoutMs = 5000,
}) {
  if (!config) {
    throw new MembershipError(
      "membership_not_configured",
      "no membership source is configured, so membership cannot be verified",
    );
  }
  if (!householdId) throw new MembershipError("missing_household", "no household was named");
  if (!sub) throw new MembershipError("missing_subject", "no subject to check");

  const doFetch = fetchImpl ?? ((...args) => fetch(...args));
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  let response;
  try {
    response = await doFetch(config.endpoint, {
      method: "POST",
      headers: {
        // AppSync in Cognito User Pool mode takes the raw JWT here, with no `Bearer` prefix.
        authorization: idToken,
        "content-type": "application/json",
      },
      body: JSON.stringify({
        query: config.query,
        variables: { householdId },
      }),
      signal: controller.signal,
    });
  } catch {
    throw new MembershipError("membership_unavailable", "the membership source could not be reached");
  } finally {
    clearTimeout(timer);
  }

  if (!response) {
    throw new MembershipError("membership_unavailable", "the membership source did not answer");
  }
  // AppSync answers 401/403 for a token it will not accept at all.
  if (response.status === 401 || response.status === 403) return false;
  if (!response.ok) {
    throw new MembershipError("membership_unavailable", "the membership source refused the query");
  }

  const body = await response.json().catch(() => null);
  if (!body) {
    throw new MembershipError("membership_query_failed", "the membership reply was not JSON");
  }

  if (Array.isArray(body.errors) && body.errors.length > 0) {
    if (body.errors.some(isAuthorizationError)) return false;
    throw new MembershipError("membership_query_failed", "the membership query returned errors");
  }

  const field = fieldNameFrom(config.query);
  const value = body.data ? body.data[field] : undefined;
  // An empty list is a member with nothing yet, which is not the same as a stranger.
  if (Array.isArray(value)) return true;
  if (value && Array.isArray(value.items)) return true;

  throw new MembershipError("membership_query_failed", "the membership reply had no result");
}
