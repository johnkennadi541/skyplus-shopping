/**
 * Pipeline function 2 of 2 for the three writes — putShoppingItem, putChatMessage, putStapleItem.
 * Attach one copy per table.
 *
 * Two protections live here:
 * - the partition key is taken from the stash, so a caller cannot write into a household they were
 *   not checked against;
 * - `serverUpdatedAt` is stamped by the server, so two phones with drifting clocks cannot disagree
 *   about which write is newer.
 */
import { util } from "@aws-appsync/utils";

export function request(ctx) {
  const householdid = ctx.stash?.householdId;
  if (!householdid) {
    util.unauthorized();
  }

  const input = ctx.args?.input ?? {};
  if (!input.id) {
    util.error("id is required", "BadRequest");
  }

  const now = util.time.nowEpochSeconds();

  return {
    operation: "PutItem",
    key: util.dynamodb.toMapValues({ householdid, id: input.id }),
    attributeValues: util.dynamodb.toMapValues({
      ...input,
      householdid,
      householdId: householdid,
      serverUpdatedAt: now,
    }),
  };
}

export function response(ctx) {
  if (ctx.error) {
    util.error(ctx.error.message, ctx.error.type);
  }
  return ctx.result;
}
