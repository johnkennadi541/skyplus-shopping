# A-01 — Media security remediation

Branch `fix/a01-media-worker-security`, based on `f1bffb42d38f630aa25cec8d245bc4d9e11a6775`.

Status labels used here are honest about evidence: **VERIFIED** means a command was run in this
session and its output is quoted; **WRITTEN, NOT EXECUTED** means the code or test exists but was
not run; **BLOCKED** means a dependency outside this repository is missing.

---

## 1. Security design and data flow

### Upload

```
Android                        Worker                          Cognito        AppSync
  │  POST /  + Bearer <id token>   │                                │              │
  │  X-Household-Id: hh-4f2a       │                                │              │
  ├───────────────────────────────►│                                │              │
  │                                │ 1. verify RS256 signature ─────►│ JWKS        │
  │                                │ 2. iss / aud / token_use / exp  │              │
  │                                │ 3. sub must be a member ────────┼─────────────►│
  │                                │ 4. sniff the bytes (magic)      │              │
  │                                │ 5. put hh-4f2a/<uuid>.jpg       │              │
  │◄───────────────────────────────┤ 201 { id, url, mimeType, size } │              │
  │  message.mediaUrl = id         │                                │              │
```

The chat row stores `id` - `hh-4f2a/9f1c....jpg` - not the URL. That is what removes the permanent
public address from the app and from the synced database.

### Download

```
Android                        Worker                          AppSync
  │  GET /media/hh-4f2a/<uuid>     │                              │
  │  Authorization: Bearer <tok>   │                              │
  ├───────────────────────────────►│ verify token                 │
  │                                │ household = first path segment│
  │                                │ sub ∈ household? ───────────►│
  │                                │ R2 get                       │
  │◄───────────────────────────────┤ 200, cache-control: private, │
  │                                │      no-store, vary: Auth    │
```

A legacy key has no household segment, so ownership cannot be resolved; it is served to any caller
with a valid token. This is a documented residual risk, not an oversight - see
`worker/README.md`, "Legacy media".

### Why not signed URLs

A signed URL needs a signing secret: a new secret binding on a production Worker, outside this
brief's scope. It is also the credential itself, so forwarding it works for anyone. Streaming keeps
the credential as the user's own one-hour ID token.

### How membership is checked

Membership is already enforced inside AppSync. `backend/appsync/functions/checkMembership.js` is
pipeline function 1 of 2 for all six household operations and refuses a caller with no membership
row for the named household. No `listMemberships` field exists, so the Worker does not query the
membership table and does not invent a query.

It uses one of those six guarded operations as an oracle, with the caller's own token:

| AppSync answers | Meaning | Worker |
|---|---|---|
| `data.listChatMessages`, even `[]` | the caller passed `checkMembership` | allow |
| `errors[].errorType = Unauthorized` | no membership row | 403 |
| HTTP 401 / 403 | token not accepted | 403 |
| anything else | cannot tell | 503 |

An empty list is **success**, so a household that has not yet sent a message is not locked out of
its own media.

---

## 2. Files changed

### Added

| File | Purpose |
|---|---|
| `worker/src/worker.js` | the remediated Worker: upload, download, health |
| `worker/src/auth.js` | Cognito ID-token verification, JWKS cache with rotation |
| `worker/src/membership.js` | server-side household membership check |
| `worker/src/media.js` | key building, magic-byte sniffing, limits |
| `worker/src/http.js` | JSON helpers |
| `worker/baseline/skyplus-media.deployed-2026-12-09.js` | the previously deployed Worker, verbatim |
| `worker/wrangler.toml` | bindings for review; deploy is forbidden from here |
| `worker/package.json` | `node --test` entry point, no dependencies |
| `worker/test/helpers.js` | fixtures: real RS256 keys, fake R2, fake AppSync |
| `worker/test/authentication.test.js` | requirements 1-7 |
| `worker/test/upload.test.js` | requirements 8, 9, 13, 14 |
| `worker/test/download.test.js` | requirements 10, 11, 12, 15 |
| `worker/test/membership.test.js` | the membership oracle: empty household, Unauthorized, outages |
| `worker/README.md` | design, trade-offs, required configuration, blocker |
| `app/.../data/media/MediaAccess.kt` | the single authenticated read path |
| `app/src/test/.../data/media/MediaAccessTest.kt` | reference rules, fail-closed read |
| `app/src/test/.../data/media/MediaUploaderAuthTest.kt` | requirement 17 |
| `docs/a01-media-security-remediation.md` | this report |

### Modified

| File | Change |
|---|---|
| `app/.../data/media/MediaUploader.kt` | returns a `MediaUpload(id, url)`; refuses without a token or household; sends `Authorization` and `X-Household-Id` |
| `app/.../data/media/MultipartBody.kt` | `parseId`, with `parseUrl` reusing the same reader |
| `app/.../data/media/VoicePlayer.kt` | `setDataSource(url, headers)` so a private note can play |
| `app/.../ui/ShoppingViewModel.kt` | installs `MediaAccess`; passes the household; stores the reference; new `toggleVoice` |
| `app/.../ui/screens/ChatScreen.kt` | thumbnail, full-size viewer and video player all read through `MediaAccess` |
| `app/.../MainActivity.kt` | voice toggle goes through the ViewModel |
| `app/.../data/ShoppingDatabase.kt` | `exportSchema = true`; **`fallbackToDestructiveMigration()` removed**; `ALL_MIGRATIONS` exposed |
| `app/build.gradle.kts` | `MEDIA_BASE_URL` derived from the upload URL; Room schema export path |
| `gradle/libs.versions.toml` | no net change (test dependencies were added then withdrawn; see §5) |

---

## 3. Room migration details

**Database version stays at 10. No new column was added, and no migration was written.**

This is a deliberate decision, not an omission:

- A chat row already has `mediaUrl` and `thumbnailUrl`. The private-media change alters **what is
  stored in them** - an opaque reference instead of an absolute URL - not their shape. A relative
  reference is distinguishable from a legacy absolute URL by its prefix (`http`), so no discriminator
  column is needed.
- Adding a `mediaId` column would have meant adding a field to the AppSync `ChatMessage` type to keep
  it synced. That is a production schema change and is out of scope.
- Existing records are untouched: old rows keep their absolute URL and keep working through the same
  authenticated read path.

What did change, and it is the important part:

`fallbackToDestructiveMigration()` has been **removed**. It meant that any future version bump
without a written migration would silently delete every chat message, photo reference and list on
the device. A missing migration now fails loudly instead.

**Flagged as potentially breaking:** a device holding a database older than version 3 has no
migration path and will now throw on open instead of being wiped. In practice that means a build
from before the members table existed. Verify on a real device before release; if such installs
exist, the fix is to add the missing migration, not to restore the destructive fallback.

`exportSchema` is now `true`, so `app/schemas/` starts recording the schema from version 10. That is
what makes a migration test possible from the next version bump onward.

---

## 4. Legacy media compatibility

| Case | Behaviour |
|---|---|
| Row written before A-01, absolute URL | resolved unchanged, fetched with the user's token |
| Row written after A-01, reference | resolved against `MEDIA_BASE_URL`, fetched with the token |
| Object stored by the old Worker (no household in key) | served to any caller with a valid ID token |
| Object stored by the new Worker (`<household>/<uuid>`) | served only to a member of that household |
| No token at all | refused, nothing requested |

Nothing is rewritten on disk and nothing is deleted.

---

## 5. Tests

### Worker — EXECUTED

```
cd worker && node --test test/
```

```
1..47
# tests 47
# pass 47
# fail 0
# skipped 0
```

Full mapping of the 18 approved requirements to test names is in `worker/README.md`.

### Android — WRITTEN, NOT EXECUTED

```
./gradlew :app:testDebugUnitTest
```

was **not run**. This environment has no JDK, no Gradle and no Android SDK:

```
binary:java     → available: false
binary:gradle   → available: false
binary:sdkmanager → available: false
```

So `MediaAccessTest`, `MediaUploaderAuthTest` and the new `MultipartBodyTest` cases exist but have
never been compiled. CI runs `:app:testDebugUnitTest` on every push to `main`.

### Requirements 16 and 18 — NOT COVERED

| # | Requirement | Status |
|---|---|---|
| 16 | Room migration preserves all existing records | **NOT COVERED.** There is no schema change to migrate, and the historical schema files (`9.json`, `8.json`, …) were never exported, so `MigrationTestHelper` cannot create a version-9 database. Writing those files by hand would be inventing schema. With `exportSchema = true` in place, the test becomes possible at the next version bump. |
| 18 | Retry/offline creates no duplicate messages or media | **PARTIALLY COVERED.** Message identity is by primary key and is already exercised by `SyncMergeTest`; nothing new can create a second message for one send. The genuine new risk is an **orphan R2 object**: if the upload succeeds and the message write then fails, the object stays in the bucket with no row pointing at it. It costs storage, leaks nothing, and is not cleaned up by this change. The fix is an idempotency key per send attempt, which needs a decision on retention. |

---

## 6. Remaining blockers and risks

1. **DEPLOYMENT UNVERIFIED — the membership pipelines.** `checkMembership.js` exists in
   `backend/appsync/` and the Worker's membership check depends on it being attached, with Cognito as
   the default authorization mode and `skyplus-memberships` populated. If it is not attached, the old
   unit resolvers answer any signed-in caller, the oracle sees data, and a stranger would be treated
   as a member. This branch has no AWS access and could not check. Confirm in the order given in
   `backend/appsync/README.md` before deploying the Worker.
2. **BLOCKED — Worker configuration.** `COGNITO_REGION`, `COGNITO_USER_POOL_ID`, `COGNITO_CLIENT_ID`
   and `MEMBERSHIP_ENDPOINT` are not set. The Worker answers `503` until they are.
3. **Breaking for installed builds.** The new Worker requires `Authorization` on downloads and
   `X-Household-Id` on uploads. Any APK built before this change reads media anonymously and will
   stop showing photos once the Worker is deployed. Deploy the Worker only after the matching APK is
   distributed, or keep the old behaviour behind a short-lived compatibility window.
4. **Legacy objects are not household-scoped.** See §4. Closing it needs a one-off backfill on
   production R2, which is out of scope.
5. **Orphan objects on a failed message write.** See §5, requirement 18.
6. **No CI evidence for this branch.** `.github/workflows/phase1-tests.yml` lists four `fix/phase1-*`
   branches explicitly and `build-apk.yml` triggers on `main` only, so no CI ran for this branch.
   Adding `fix/a01-media-worker-security` to the `phase1-tests.yml` list is a workflow edit and needs
   approval; until then, run `./gradlew :app:testDebugUnitTest` locally or dispatch the workflow by
   hand.
7. **`app/schemas/` is new.** The first build will create it. Commit it, so the next migration can be
   tested.

---

## 7. Confirmation of what was not touched

- `main` was not modified, and no commit was made to it.
- No pull request was created.
- The Cloudflare Worker `skyplus-media` was **not** deployed, and no binding, secret, route, R2
  configuration or bucket content was changed. The only Cloudflare calls made were reads: the script
  source, its settings, the bucket list, and the bucket's domain configuration.
- No secret value was read, printed or committed.
- No Firebase, Supabase or new paid service was introduced.
- No legacy media or database record was deleted.
