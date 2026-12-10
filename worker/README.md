# SkyPlus media Worker (`skyplus-media`)

Private media storage and delivery for SkyPlus Shopping. Cloudflare Worker + R2.

This directory did not exist before the A-01 remediation: the deployed Worker was maintained in the
Cloudflare dashboard and its source was not in any repository. It is here now so the security
behaviour is reviewable, testable and diffable.

```
worker/
  wrangler.toml                                  bindings, for review only - never deployed from here
  src/worker.js                                  router: upload, download, health
  src/auth.js                                    Cognito ID-token verification and JWKS caching
  src/membership.js                              household membership, checked server-side
  src/media.js                                   keys, content sniffing, size and type limits
  src/http.js                                    JSON helpers
  baseline/skyplus-media.deployed-2026-12-09.js  the previous Worker, verbatim
  test/                                          38 Node tests, no dependencies
```

## What was wrong

The deployed Worker served `GET /media/<key>` to anyone, with
`cache-control: public, max-age=31536000, immutable` - one year, publicly cacheable. Upload was
gated on `REQUIRE_AUTH === "true"`, and the deployed binding was `REQUIRE_AUTH = "false"`, so
anyone could upload too. The only "authentication" was the presence of an `Authorization` header
that was never checked. Keys were `timestamp-random-original-filename.ext`, so the household was
unknowable and a family's own filename was published. The declared MIME type was trusted, so a
renamed file of any kind was stored and served back with that type.

## What this version does

| Concern | Behaviour |
|---|---|
| Upload | `POST /` with `Authorization: Bearer <Cognito ID token>` and `X-Household-Id` |
| Download | `GET /media/<ref>` with the same token; the household is read from `<ref>` |
| Identity | RS256 signature verified against the pool's JWKS; `iss`, `aud`, `token_use`, `exp`, `sub` all checked |
| Ownership | the token's `sub` must be a member of the household, checked against AppSync |
| Keys | `<householdId>/<random UUID><extension>` - opaque, no user filename |
| Delivery | streamed by the Worker, `cache-control: private, no-store`, `vary: Authorization` |
| Content | magic bytes sniffed; a PNG claiming to be a JPEG is refused |
| Limits | 26 MB per file; the same eight MIME types as before |
| Failure | always closed: 503 when a dependency is missing, 401 for a bad token, 403 for a stranger |

### Why streaming, and not short-lived signed URLs

The brief allowed either. Streaming was chosen because a signed URL needs a signing secret - a new
secret binding on a production Worker, which this change is not permitted to add - and because a
signed URL *is* the credential: once forwarded it works for anyone until it expires. Streaming costs
one Worker invocation and one R2 read per view, and the credential is the user's own ID token, which
expires in an hour and cannot be usefully forwarded.

The cost is that a video cannot be range-cached at the edge, so every seek is an invocation. If that
ever becomes the dominant cost, the fix is `Cache-Control: private` plus a signed-URL service in
front - a decision for later, with numbers.

### Why the household travels in a header

An ID token proves **who** the caller is; it does not say which household they are looking at. The
client names the household in `X-Household-Id`, and the Worker checks that the token's `sub` really
belongs to it. The header is a claim, never a grant: `9b` in `test/upload.test.js` sends a matching
`memberId` field in the body and is still refused.

### Legacy media

Objects written by the old Worker have keys like `1699999999-ab12cd34-photo.jpg` - no household in
the key, so **ownership cannot be resolved** for them. They are still served, but only to a caller
with a valid ID token, which is a large improvement over "anyone with the URL, forever". The
residual risk is recorded rather than hidden: a signed-in user of the same pool who knows a legacy
key can read it.

Closing that fully needs one of: a one-off backfill that moves legacy objects under a household
prefix, or a sidecar index mapping legacy key to household. Both are data operations on production
R2 and are therefore out of scope here.

## Configuration required before this Worker can serve a request

The Worker fails closed with `503 auth_not_configured` or `503 membership_not_configured` until all
of these are set. They are plain text, not secrets, but they are not committed.

| Variable | Value | Why |
|---|---|---|
| `COGNITO_REGION` | `ap-south-1` | builds the issuer and JWKS URL |
| `COGNITO_USER_POOL_ID` | the pool id | exact `iss` match |
| `COGNITO_CLIENT_ID` | `788s2lpvnh5dh7vkk9p5o5altm` (the app's client) | exact `aud` match |
| `MEMBERSHIP_ENDPOINT` | the AppSync GraphQL URL | where membership is asked |
| `MEMBERSHIP_REGION` | `ap-south-1` | reserved for SigV4 if the auth mode changes |
| `MEMBERSHIP_QUERY` | optional | overrides the default oracle query |

`REQUIRE_AUTH` is ignored on purpose. A switch that can turn authentication off is the bug.

## The membership dependency, stated plainly

Membership is **already enforced inside AppSync**. `backend/appsync/functions/checkMembership.js`
is pipeline function 1 of 2 for all six household operations: it reads the membership row
`{ householdid, membersub: <token sub> }` from `skyplus-memberships` and calls `util.unauthorized()`
when there is no row. There is no `listMemberships` field in the schema, so the Worker does not query
the table directly and does not invent a query.

Instead it uses one of those six already-guarded operations as an oracle, with the caller's own ID
token:

| AppSync answers | Meaning | Worker |
|---|---|---|
| `data.listChatMessages` (even `[]`) | the caller passed `checkMembership` | allow |
| `errors[].errorType = Unauthorized` | there is no membership row | 403 |
| HTTP 401 / 403 | the token is not accepted | 403 |
| anything else | cannot tell | 503 |

An empty list counts as **success**: a household that has not yet sent a chat message must not be
told its own members are strangers.

### The blocker

This is sound only while the pipelines in `backend/appsync/README.md` are attached and Cognito is the
default authorization mode. If they are not deployed, the old unit resolvers answer any signed-in
caller for any `householdId`, the oracle sees data, and a stranger would be treated as a member.

**Deployment state was not verified** - this branch has no AWS access, and the AppSync README says
the same. Confirm it before the Worker is deployed, in this order:

1. `skyplus-memberships` has a row for every existing member (an empty table locks every household
   out of its own list - the AppSync README's own warning).
2. The six pipelines are attached.
3. Cognito is the default authorization mode and the API-key mode is gone.
4. Run the six staging tests in `backend/appsync/README.md`.
5. Only then deploy this Worker.

If a different guarded operation is preferred as the oracle, set `MEMBERSHIP_QUERY` rather than
editing code.

## Tests

```
cd worker
node --test test/
```

47 tests, no dependencies, no network. They run the real Worker source with a real RS256 key pair
generated per run, a fake R2 bucket, and a fake AppSync endpoint that behaves like `checkMembership`
attached.

Mapping to the approved Phase 5 list:

| # | Requirement | Test |
|---|---|---|
| 1 | missing token → 401 | `authentication.test.js` "1." |
| 2 | malformed token → 401 | "2." |
| 3 | expired token → 401 | "3." |
| 4 | invalid signature → 401 | "4.", "4b", "4c" |
| 5 | wrong issuer → 401 | "5." |
| 6 | wrong client → 401 | "6." |
| 7 | access token instead of ID token → 401 | "7." |
| 8 | valid member upload → success | `upload.test.js` "8." |
| 9 | non-member upload → 403 | "9.", "9b" |
| 10 | cross-household download → 403 | `download.test.js` "10." |
| 11 | unauthenticated download → 401 | "11." |
| 12 | expired credential on download → denied | "12.", "12b" |
| 13 | oversized upload → 413 | `upload.test.js` "13." |
| 14 | fake MIME / bad signature → rejected | "14.", "14b", "14c", "14d" |
| 15 | legacy media still readable | `download.test.js` "15.", "15b" |
| — | membership oracle: empty household is a member | `membership.test.js` |
| — | membership oracle: Unauthorized is not a member | `membership.test.js` |
| — | membership oracle: a broken source is 503, never "allow" | `membership.test.js` |

Requirements 16, 17 and 18 are Android-side; see `docs/a01-media-security-remediation.md`.
