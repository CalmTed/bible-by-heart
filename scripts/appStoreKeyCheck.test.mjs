import assert from "node:assert/strict";
import { test } from "node:test";
import { checkKey } from "./appStoreKeyCheck.mjs";

const key = { keyId: "KEY", issuerId: "12345678-1234-1234-1234-123456789012" };
/** A client Apple answers with the status of `refusals` whose path the call starts with. */
const apple = (refusals, asked = []) => async (step, method, url) => {
  asked.push(`${method} ${url}`);
  const status = Object.entries(refusals).find(([start]) => url.startsWith(start))?.[1];
  if (status) throw new Error(`${step} failed: HTTP ${status}: no`);
  return {};
};

test("an Admin key of the app's team passes, and only reads", async () => {
  const asked = [];
  await checkKey(apple({}, asked), key);
  assert.equal(asked.length, 2);
  assert.ok(asked.every((call) => call.startsWith("GET ")));
});

test("a key, issuer and file that do not belong together are named", async () => {
  await assert.rejects(checkKey(apple({ "/apps": 401 }), key), /one of the three is wrong/);
});

test("a key without Admin access is named", async () => {
  await assert.rejects(checkKey(apple({ "/users": 403 }), key), /no Admin access/);
});

test("another failure keeps its own words", async () => {
  await assert.rejects(checkKey(apple({ "/apps": 500 }), key), /^Error: ask for the app failed: HTTP 500: no$/);
});

test("an issuer ID of another shape is refused before Apple is asked", async () => {
  const asked = [];
  for (const issuerId of ["78UUZH378R", `${key.issuerId} `, `${key.issuerId}\n`]) {
    await assert.rejects(checkKey(apple({}, asked), { ...key, issuerId }), /issuer ID is not like/);
  }
  assert.equal(asked.length, 0);
});
