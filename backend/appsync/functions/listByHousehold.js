/**
 * Pipeline function 2 of 2 for the three reads — listShoppingItems, listChatMessages,
 * listStapleItems. Attach one copy per table.
 *
 * The household id comes from `ctx.stash`, never from the arguments: checkMembership put it there
 * after proving the caller belongs to it. Reading it from `ctx.args` here would reopen the hole.
 */
import { util } from "@aws-appsync/utils";

export function request(ctx) {
  const householdid = ctx.stash?.householdId;
  if (!householdid) {
    // Reachable only if this function is attached without checkMembership in front of it.
    util.unauthorized();
  }

  return {
    operation: "Query",
    query: {
      expression: "householdid = :h",
      expressionValues: util.dynamodb.toMapValues({ ":h": householdid }),
    },
    scanIndexForward: false,
  };
}

export function response(ctx) {
  if (ctx.error) {
    util.error(ctx.error.message, ctx.error.type);
  }
  const items = ctx.result?.items ?? [];
  return items.map((item) => ({ ...item, householdId: item.householdId ?? item.householdid }));
}
