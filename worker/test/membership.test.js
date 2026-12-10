/**
 * Phase 2: the membership oracle.
 *
 * Membership is enforced by AppSync's `checkMembership` pipeline, so the Worker's question is not
 * "give me the membership rows" but "will AppSync let this caller touch this household?". These
 * tests pin down the four answers that question can produce, because the difference between
 * "empty household" and "not a member" is the difference between a working app and a locked-out
 * family.
 */

import test from "node:test";
import assert from "node:assert/strict";

import {
  DEFAULT_MEMBERSHIP_QUERY,
  fieldNameFrom,
  isAuthorizationError,
  isHouseholdMember,
  readMembershipConfig,
} from "../src/membership.js";

const CONFIG = {
  endpoint: "https://test.appsync-api.ap-south-1.amazonaws.com/graphql",
  region: "ap-south-1",
  query: DEFAULT_MEMBERSHIP_QUERY,
};

/** @param {any} body @param {number} [status] */
function reply(body, status = 200) {
  return async () => new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json" },
  });
}

const ARGS = {
  config: CONFIG,
  idToken: "a.b.c",
  householdId: "hh-4f2a",
  sub: "user-sub-1",
};

test("an empty household is still a member", async () => {
  const member = await isHouseholdMember({
    ...ARGS,
    fetchImpl: reply({ data: { listChatMessages: [] } }),
  });
  assert.equal(member, true, "no messages yet must not mean no membership");
});

test("rows returned means a member", async () => {
  const member = await isHouseholdMember({
    ...ARGS,
    fetchImpl: reply({ data: { listChatMessages: [{ id: "m1" }] } }),
  });
  assert.equal(member, true);
});

test("an Unauthorized error means not a member", async () => {
  const member = await isHouseholdMember({
    ...ARGS,
    fetchImpl: reply({
      errors: [{ errorType: "Unauthorized", message: "Not Authorized to access listChatMessages" }],
      data: null,
    }),
  });
  assert.equal(member, false);
});

test("an HTTP 401 or 403 means not a member", async () => {
  for (const status of [401, 403]) {
    const member = await isHouseholdMember({ ...ARGS, fetchImpl: reply({}, status) });
    assert.equal(member, false, `expected not-a-member for ${status}`);
  }
});

test("a broken membership source refuses the request rather than guessing", async () => {
  await assert.rejects(
    () => isHouseholdMember({ ...ARGS, fetchImpl: reply({}, 500) }),
    (error) => error.code === "membership_unavailable",
  );
  await assert.rejects(
    () => isHouseholdMember({ ...ARGS, fetchImpl: reply({ errors: [{ message: "Internal failure" }] }) }),
    (error) => error.code === "membership_query_failed",
  );
  await assert.rejects(
    () => isHouseholdMember({ ...ARGS, fetchImpl: reply({ data: {} }) }),
    (error) => error.code === "membership_query_failed",
  );
  await assert.rejects(
    () => isHouseholdMember({ ...ARGS, fetchImpl: async () => { throw new Error("offline"); } }),
    (error) => error.code === "membership_unavailable",
  );
});

test("an unconfigured membership source refuses rather than allowing", async () => {
  await assert.rejects(
    () => isHouseholdMember({ ...ARGS, config: null, fetchImpl: reply({ data: {} }) }),
    (error) => error.code === "membership_not_configured",
  );
});

test("the caller's own token is what is sent to AppSync", async () => {
  let seen = null;
  await isHouseholdMember({
    ...ARGS,
    fetchImpl: async (_url, init) => {
      seen = init;
      return new Response(JSON.stringify({ data: { listChatMessages: [] } }), {
        status: 200,
        headers: { "content-type": "application/json" },
      });
    },
  });
  assert.equal(seen.headers.authorization, "a.b.c", "no Bearer prefix in Cognito mode");
  assert.equal(JSON.parse(String(seen.body)).variables.householdId, "hh-4f2a");
});

test("configuration is read from the environment, and a missing endpoint is null", () => {
  assert.equal(readMembershipConfig({}), null);
  const config = readMembershipConfig({ MEMBERSHIP_ENDPOINT: "https://x/graphql" });
  assert.equal(config.region, "ap-south-1");
  assert.equal(config.query, DEFAULT_MEMBERSHIP_QUERY);
  const custom = readMembershipConfig({
    MEMBERSHIP_ENDPOINT: "https://x/graphql",
    MEMBERSHIP_QUERY: "query Q($householdId: ID!) { listStapleItems(householdId: $householdId) { id } }",
  });
  assert.equal(fieldNameFrom(custom.query), "listStapleItems");
});

test("authorization errors are told apart from failures", () => {
  assert.equal(isAuthorizationError({ errorType: "Unauthorized" }), true);
  assert.equal(isAuthorizationError({ errorType: "UnauthorizedException" }), true);
  assert.equal(isAuthorizationError({ message: "Not Authorized to access listChatMessages" }), true);
  assert.equal(isAuthorizationError({ message: "Internal failure" }), false);
  assert.equal(isAuthorizationError(null), false);
});
