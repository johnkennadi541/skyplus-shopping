# AppSync authorization — Phase 1 (A-02, A-02c)

These files are the server-side half of A-02. They are **not deployed by this branch**: deploying is
a console action, and this branch changes no AWS resource.

## What is here

| File | Attach to | Pipeline position |
|---|---|---|
| `functions/checkMembership.js` | `skyplus-memberships` data source | **1 of 2**, for all six operations |
| `functions/listByHousehold.js` | the `items`, `chat` and `staples` data sources (three copies) | **2 of 2**, for the three reads |
| `functions/putItem.js` | the same three data sources (three copies) | **2 of 2**, for the three writes |

Six pipelines in total:

| Operation | Pipeline |
|---|---|
| `Query.listShoppingItems` | checkMembership → listByHousehold (items) |
| `Query.listChatMessages` | checkMembership → listByHousehold (chat) |
| `Query.listStapleItems` | checkMembership → listByHousehold (staples) |
| `Mutation.putShoppingItem` | checkMembership → putItem (items) |
| `Mutation.putChatMessage` | checkMembership → putItem (chat) |
| `Mutation.putStapleItem` | checkMembership → putItem (staples) |

`Mutation.joinHousehold` stays a **unit resolver** on `skyplus-memberships`. It is the one operation
that must work before a membership row exists, and it already takes `memberSub` from the token and
ignores whatever the client sends.

## The two defects these files fix

**A-02.** The six operations took `householdId` straight from `ctx.args` and queried DynamoDB with
it. Any signed-in caller could read or write any household by naming it. Now the id is validated
against a membership row first and carried to the operation in `ctx.stash`.

**A-02c.** The previous `checkMembership` returned `__skip: true` when `ctx.identity.sub` was absent,
and a comment claimed writes were still refused — no code enforced that. It now calls
`util.unauthorized()` immediately. A caller with no identity is refused, not waved through.

## Before deploying — in this order

1. **Confirm the deployed resolvers** are the seven unit resolvers this replaces (AppSync → Schema).
2. **Confirm `skyplus-memberships` has a row for every existing member.** Enforcing membership
   against an empty table locks every household out of its own list, and a locked-out user
   reinstalls rather than reads a changelog. Backfill first.
3. **Set Cognito as the default authorization mode.** Keep any other mode only until step 5 passes.
4. Attach the six pipelines as above.
5. Run the staging tests (below).
6. **Remove the API-key authorization mode.** The client no longer sends one — this branch removed
   it — so leaving the mode on only leaves a door open.

## Tests to run on staging, never on real household data

| # | Request | Expected |
|---|---|---|
| 1 | read household B with a token for household A | `Unauthorized` or empty — never B's rows |
| 2 | write into household B with a token for A | `Unauthorized` |
| 3 | read household A with a token for A | A's rows |
| 4 | write into A with a token for A | succeeds, `serverUpdatedAt` stamped |
| 5 | any request with no `Authorization` header | `Unauthorized` |
| 6 | `joinHousehold` for a new household, then read it | succeeds |

Test 5 is the one that proves A-02c is closed. Test 1 is the one that proves A-02 is.

## Rollback

Every step is reversible by re-attaching the previous unit resolvers. **No stored data is touched by
any of this** — the membership table is additive and the item, chat and staple tables are unchanged.
