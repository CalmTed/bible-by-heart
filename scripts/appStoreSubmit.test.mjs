import assert from "node:assert/strict";
import { createVerify, generateKeyPairSync } from "node:crypto";
import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import path from "node:path";
import { afterEach, test } from "node:test";
import { appStoreConnect, readWhatsNew, signedJwt, submit } from "./appStoreSubmit.mjs";

const { privateKey, publicKey } = generateKeyPairSync("ec", { namedCurve: "P-256" });
const key = {
  keyId: "KEY123",
  issuerId: "issuer-1",
  privateKey: privateKey.export({ type: "pkcs8", format: "pem" }),
};
const texts = { "en-US": "Sign in with Apple.", uk: "Вхід через Apple." };
const realFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = realFetch;
});

/** A fake App Store Connect: `states` are the build's processing states in turn; `failAt` refuses a path. */
function fakeApple({ states = ["VALID"], version = null, localizations = [], openSubmission = null, failAt } = {}) {
  const calls = [];
  globalThis.fetch = async (url, init) => {
    const u = new URL(String(url));
    const body = init.body ? JSON.parse(init.body) : undefined;
    calls.push({ method: init.method, path: u.pathname, query: Object.fromEntries(u.searchParams), body });
    const respond = (status, json) => new Response(JSON.stringify(json), { status });
    if (failAt && u.pathname.includes(failAt)) {
      return respond(409, { errors: [{ title: "Conflict", detail: "The version is not editable" }] });
    }
    if (u.pathname === "/v1/builds") {
      const state = states.length > 1 ? states.shift() : states[0];
      return respond(200, { data: [{ id: "build-9", attributes: { processingState: state } }] });
    }
    if (u.pathname.endsWith("/appStoreVersions") && init.method === "GET") {
      return respond(200, { data: version ? [{ id: version }] : [] });
    }
    if (u.pathname === "/v1/appStoreVersions" && init.method === "POST") return respond(201, { data: { id: "ver-new" } });
    if (u.pathname.endsWith("/appStoreVersionLocalizations") && init.method === "GET") {
      return respond(200, { data: localizations });
    }
    if (u.pathname === "/v1/reviewSubmissions" && init.method === "GET") {
      return respond(200, { data: openSubmission ? [{ id: openSubmission }] : [] });
    }
    if (u.pathname === "/v1/reviewSubmissions" && init.method === "POST") return respond(201, { data: { id: "sub-new" } });
    return respond(200, {});
  };
  return calls;
}

const run = (options = {}) =>
  submit({
    call: appStoreConnect(key, () => 1000),
    version: "0.3.31",
    buildNumber: "261217081",
    texts,
    pollMs: 1,
    waitMs: 5,
    sleep: async () => {},
    ...options,
  });

test("the token is ES256-signed with the key and addressed to App Store Connect", () => {
  const [header, claims, signature] = signedJwt(key, 1000).split(".");
  assert.deepEqual(JSON.parse(Buffer.from(header, "base64url")), { alg: "ES256", kid: "KEY123", typ: "JWT" });
  assert.deepEqual(JSON.parse(Buffer.from(claims, "base64url")), {
    iss: "issuer-1",
    iat: 1000,
    exp: 1900,
    aud: "appstoreconnect-v1",
  });
  const verified = createVerify("SHA256")
    .update(`${header}.${claims}`)
    .verify({ key: publicKey, dsaEncoding: "ieee-p1363" }, Buffer.from(signature, "base64url"));
  assert.equal(verified, true);
});

test("a new version is made, released by hand, given both texts and the build, and submitted", async () => {
  const calls = fakeApple();
  assert.equal(await run(), "sub-new");

  const made = calls.find((c) => c.method === "POST" && c.path === "/v1/appStoreVersions");
  assert.deepEqual(made.body.data.attributes, { platform: "IOS", versionString: "0.3.31", releaseType: "MANUAL" });
  const added = calls.filter((c) => c.path === "/v1/appStoreVersionLocalizations").map((c) => c.body.data.attributes);
  assert.deepEqual(added, [
    { locale: "en-US", whatsNew: "Sign in with Apple." },
    { locale: "uk", whatsNew: "Вхід через Apple." },
  ]);
  const attached = calls.find((c) => c.path === "/v1/appStoreVersions/ver-new/relationships/build");
  assert.deepEqual(attached.body, { data: { type: "builds", id: "build-9" } });
  const last = calls.at(-1);
  assert.equal(last.path, "/v1/reviewSubmissions/sub-new");
  assert.deepEqual(last.body.data.attributes, { submitted: true });
});

test("the build is asked for by its number and version until Apple has processed it", async () => {
  const calls = fakeApple({ states: ["PROCESSING", "PROCESSING", "VALID"] });
  await run();
  const asked = calls.filter((c) => c.path === "/v1/builds");
  assert.equal(asked.length, 3);
  assert.deepEqual(asked[0].query, {
    "filter[app]": "6751531075",
    "filter[version]": "261217081",
    "filter[preReleaseVersion.version]": "0.3.31",
  });
});

test("a build Apple never finishes stops before anything is changed", async () => {
  const calls = fakeApple({ states: ["PROCESSING"] });
  await assert.rejects(run(), /was not processed/);
  assert.equal(calls.some((c) => c.method !== "GET"), false);
});

test("a build Apple refused stops at once", async () => {
  fakeApple({ states: ["INVALID"] });
  await assert.rejects(run(), { message: "Apple could not process build 261217081: INVALID" });
});

test("an existing version, its texts and an open submission are reused", async () => {
  const calls = fakeApple({
    version: "ver-1",
    localizations: [{ id: "loc-en", attributes: { locale: "en-US" } }],
    openSubmission: "sub-1",
  });
  assert.equal(await run(), "sub-1");
  assert.equal(calls.some((c) => c.method === "POST" && c.path === "/v1/appStoreVersions"), false);
  const manual = calls.find((c) => c.method === "PATCH" && c.path === "/v1/appStoreVersions/ver-1");
  assert.deepEqual(manual.body.data.attributes, { releaseType: "MANUAL" });
  const patched = calls.find((c) => c.path === "/v1/appStoreVersionLocalizations/loc-en");
  assert.deepEqual(patched.body.data.attributes, { whatsNew: "Sign in with Apple." });
  const posted = calls.find((c) => c.method === "POST" && c.path === "/v1/appStoreVersionLocalizations");
  assert.equal(posted.body.data.attributes.locale, "uk");
  assert.equal(calls.some((c) => c.method === "POST" && c.path === "/v1/reviewSubmissions"), false);
});

test("a refused step names it and Apple's words, and nothing is submitted", async () => {
  const calls = fakeApple({ failAt: "/relationships/build" });
  await assert.rejects(run(), { message: "attach the build failed: HTTP 409: The version is not editable" });
  assert.equal(calls.some((c) => c.path.startsWith("/v1/reviewSubmissions")), false);
});

test("What's new is read per locale and refused when missing, empty or too long", async () => {
  const dir = mkdtempSync(path.join(tmpdir(), "whats-new-"));
  try {
    writeFileSync(path.join(dir, "en-US.txt"), "  Faster.\n");
    await assert.rejects(readWhatsNew(dir), /What's new for uk is missing/);
    writeFileSync(path.join(dir, "uk.txt"), "\n");
    await assert.rejects(readWhatsNew(dir), /What's new for uk is empty/);
    writeFileSync(path.join(dir, "uk.txt"), "x".repeat(4001));
    await assert.rejects(readWhatsNew(dir), /over 4000/);
    writeFileSync(path.join(dir, "uk.txt"), "Швидше.");
    assert.deepEqual(await readWhatsNew(dir), { "en-US": "Faster.", uk: "Швидше." });
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
});

test("the repository's own What's new texts can be submitted", async () => {
  const own = await readWhatsNew();
  assert.deepEqual(Object.keys(own), ["en-US", "uk"]);
});
