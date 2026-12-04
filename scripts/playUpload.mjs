// Uploads an Android App Bundle to a Google Play track through the Play Developer API.
// Only Node's built-ins are used: a JWT signed with the service account's key is traded for
// an access token, then an edit is opened, the bundle uploaded, the track set and the edit
// committed.
//
//   node scripts/playUpload.mjs <packageName> <track> <bundle.aab>
//
// The service account JSON comes from the PLAY_SERVICE_ACCOUNT_JSON environment variable.
// Nothing secret is printed: errors carry the HTTP status and Google's message only.

import { createSign } from "node:crypto";
import { readFile } from "node:fs/promises";
import { pathToFileURL } from "node:url";

const tokenUrl = "https://oauth2.googleapis.com/token";
const apiUrl = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications";
const uploadUrl = "https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications";
const scope = "https://www.googleapis.com/auth/androidpublisher";

const base64url = (data) => Buffer.from(data).toString("base64url");

export function signedJwt(account, nowSeconds) {
  const header = base64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claims = base64url(
    JSON.stringify({
      iss: account.client_email,
      scope,
      aud: tokenUrl,
      iat: nowSeconds,
      exp: nowSeconds + 600,
    }),
  );
  const signature = createSign("RSA-SHA256")
    .update(`${header}.${claims}`)
    .sign(account.private_key, "base64url");
  return `${header}.${claims}.${signature}`;
}

async function call(step, url, init) {
  const response = await fetch(url, init);
  const text = await response.text();
  if (!response.ok) {
    let message = text;
    try {
      message = JSON.parse(text).error?.message ?? text;
    } catch {
      // the body is not JSON; its text is the message
    }
    throw new Error(`${step} failed: HTTP ${response.status}: ${message}`);
  }
  return text ? JSON.parse(text) : {};
}

export async function uploadBundle({ account, packageName, track, bundle, nowSeconds }) {
  const { access_token: token } = await call("access token", tokenUrl, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: signedJwt(account, nowSeconds),
    }),
  });
  const auth = { Authorization: `Bearer ${token}` };
  const app = encodeURIComponent(packageName);

  const { id: edit } = await call("open edit", `${apiUrl}/${app}/edits`, {
    method: "POST",
    headers: auth,
  });
  const { versionCode } = await call(
    "upload bundle",
    `${uploadUrl}/${app}/edits/${edit}/bundles?uploadType=media`,
    {
      method: "POST",
      headers: { ...auth, "Content-Type": "application/octet-stream" },
      body: bundle,
    },
  );
  await call("set track", `${apiUrl}/${app}/edits/${edit}/tracks/${track}`, {
    method: "PUT",
    headers: { ...auth, "Content-Type": "application/json" },
    body: JSON.stringify({
      track,
      releases: [{ versionCodes: [String(versionCode)], status: "completed" }],
    }),
  });
  await call("commit edit", `${apiUrl}/${app}/edits/${edit}:commit`, {
    method: "POST",
    headers: auth,
  });
  return versionCode;
}

async function main([packageName, track, bundlePath]) {
  if (!packageName || !track || !bundlePath) {
    throw new Error("usage: node scripts/playUpload.mjs <packageName> <track> <bundle.aab>");
  }
  const json = process.env.PLAY_SERVICE_ACCOUNT_JSON;
  if (!json) throw new Error("PLAY_SERVICE_ACCOUNT_JSON is not set");
  let account;
  try {
    account = JSON.parse(json);
  } catch {
    // The parser's message quotes the input, which holds the private key.
    throw new Error("PLAY_SERVICE_ACCOUNT_JSON is not valid JSON");
  }
  const versionCode = await uploadBundle({
    account,
    packageName,
    track,
    bundle: await readFile(bundlePath),
    nowSeconds: Math.floor(Date.now() / 1000),
  });
  console.log(`Uploaded version code ${versionCode} of ${packageName} to the ${track} track.`);
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? "").href) {
  main(process.argv.slice(2)).catch((error) => {
    console.error(error.message);
    process.exit(1);
  });
}
