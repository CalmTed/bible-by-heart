import assert from "node:assert/strict";
import { generateKeyPairSync, createVerify } from "node:crypto";
import { afterEach, test } from "node:test";
import { signedJwt, uploadBundle } from "./playUpload.mjs";

const { privateKey, publicKey } = generateKeyPairSync("rsa", { modulusLength: 2048 });
const account = {
  client_email: "uploader@example.iam.gserviceaccount.com",
  private_key: privateKey.export({ type: "pkcs8", format: "pem" }),
};
const realFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = realFetch;
});

function fakePlay(failAt) {
  const calls = [];
  globalThis.fetch = async (url, init) => {
    calls.push({ url: String(url), init });
    const respond = (status, body) => new Response(JSON.stringify(body), { status });
    if (failAt && String(url).includes(failAt)) {
      return respond(403, { error: { message: "The caller does not have permission" } });
    }
    if (url.endsWith("/token")) return respond(200, { access_token: "token-1" });
    if (url.endsWith("/edits")) return respond(200, { id: "edit-7" });
    if (url.includes("/bundles")) return respond(200, { versionCode: 261204213 });
    return respond(200, {});
  };
  return calls;
}

test("the JWT is signed with the service account key and asks for the Play publisher scope", () => {
  const [header, claims, signature] = signedJwt(account, 1000).split(".");
  const verified = createVerify("RSA-SHA256")
    .update(`${header}.${claims}`)
    .verify(publicKey, Buffer.from(signature, "base64url"));
  assert.equal(verified, true);
  assert.deepEqual(JSON.parse(Buffer.from(claims, "base64url")), {
    iss: account.client_email,
    scope: "https://www.googleapis.com/auth/androidpublisher",
    aud: "https://oauth2.googleapis.com/token",
    iat: 1000,
    exp: 1600,
  });
});

test("a bundle is uploaded into one edit, released on the track and committed", async () => {
  const calls = fakePlay();
  const bundle = Buffer.from("aab bytes");
  const versionCode = await uploadBundle({
    account,
    packageName: "com.CalmTed.bibleByHeart",
    track: "internal",
    bundle,
    nowSeconds: 1000,
  });

  assert.equal(versionCode, 261204213);
  const app = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/com.CalmTed.bibleByHeart";
  assert.deepEqual(
    calls.map((c) => `${c.init.method} ${c.url}`),
    [
      "POST https://oauth2.googleapis.com/token",
      `POST ${app}/edits`,
      "POST https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/com.CalmTed.bibleByHeart/edits/edit-7/bundles?uploadType=media",
      `PUT ${app}/edits/edit-7/tracks/internal`,
      `POST ${app}/edits/edit-7:commit`,
    ],
  );
  assert.equal(calls[2].init.body, bundle);
  for (const call of calls.slice(1)) {
    assert.equal(call.init.headers.Authorization, "Bearer token-1");
  }
  assert.deepEqual(JSON.parse(calls[3].init.body), {
    track: "internal",
    releases: [{ versionCodes: ["261204213"], status: "completed" }],
  });
});

test("a refused step stops the upload before the edit is committed and names the step", async () => {
  const calls = fakePlay("/bundles");
  await assert.rejects(
    uploadBundle({
      account,
      packageName: "com.CalmTed.bibleByHeart",
      track: "internal",
      bundle: Buffer.from("aab"),
      nowSeconds: 1000,
    }),
    { message: "upload bundle failed: HTTP 403: The caller does not have permission" },
  );
  assert.equal(calls.some((c) => c.url.endsWith(":commit")), false);
});
