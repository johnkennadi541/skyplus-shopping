/**
 * Pipeline function 1 of 2 — checkMembership.
 * Data source: skyplus-memberships
 * Runtime: APPSYNC_JS
 *
 * Reads the membership row for { householdId, memberSub: <token sub> } and refuses the request when
 * there is no row.
 *
 * THE ONE RULE THIS FILE EXISTS TO ENFORCE: a caller with no `sub` is REFUSED, never skipped.
 * The earlier version of this function returned `__skip: true` for an API-key caller and a comment
 * claimed writes were still blocked - nothing enforced that, and every operation passed straight
 * through. A check that skips itself is worse than no check, because it reads like one.
 */
import { util } from "@aws-appsync/utils";

export function request(ctx) {
  const sub = ctx.identity?.sub;

  // No identity means no household. Not "a limited household" - none.
  if (!sub) {
    util.unauthorized();
  }

  const householdId =
    ctx.args?.householdId ?? ctx.args?.input?.householdId ?? ctx.stash?.householdId;

  if (!householdId) {
    util.error("householdId is required", "BadRequest");
  }

  // The validated id goes in the stash, and the operation function reads it from there. This is
  // what stops a caller changing the household between the check and the query.
  ctx.stash.householdId = householdId;
  ctx.stash.sub = sub;

  return {
    operation: "GetItem",
    key: util.dynamodb.toMapValues({ householdid: householdId, membersub: sub }),
  };
}

export function response(ctx) {
  if (ctx.error) {
    util.error(ctx.error.message, ctx.error.type);
  }
  if (!ctx.result) {
    util.unauthorized();
  }
  return ctx.result;
}
