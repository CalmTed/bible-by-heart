// Submits an uploaded iPhone build for App Review through the App Store Connect API, with the
// "What's new" texts in English and Ukrainian, released by hand: Fedir presses "Release" in
// App Store Connect once Apple approves. Only Node's built-ins are used.
//
//   node scripts/appStoreSubmit.mjs <version> <build number>
//
// It waits until Apple has processed the build, makes or reuses the App Store version, sets its
// "What's new" from docs/store/whats-new/<locale>.txt, attaches the build and submits it.
// Environment: ASC_KEY_ID, ASC_ISSUER_ID and ASC_KEY_PATH (the App Store Connect key's .p8 file,
// which lives only on the Mac). Nothing secret is printed: errors carry the HTTP status and
// Apple's message only.

import { createPrivateKey, createSign } from "node:crypto";
import { readFile } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

export const apiUrl = "https://api.appstoreconnect.apple.com/v1";
/** The App Store record the Expo app made, which the native app updates. */
export const appId = "6751531075";
/** App Store locale → the file its "What's new" is read from. */
export const whatsNewLocales = { "en-US": "en-US.txt", uk: "uk.txt" };
/** Apple's limit for "What's new". */
const whatsNewLimit = 4000;

const repo = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const base64url = (data) => Buffer.from(data).toString("base64url");

/** A token for the App Store Connect API, good for 15 minutes (Apple allows 20). */
export function signedJwt({ keyId, issuerId, privateKey }, nowSeconds) {
  const header = base64url(JSON.stringify({ alg: "ES256", kid: keyId, typ: "JWT" }));
  const claims = base64url(
    JSON.stringify({ iss: issuerId, iat: nowSeconds, exp: nowSeconds + 900, aud: "appstoreconnect-v1" }),
  );
  const signature = createSign("SHA256")
    .update(`${header}.${claims}`)
    .sign({ key: createPrivateKey(privateKey), dsaEncoding: "ieee-p1363" }, "base64url");
  return `${header}.${claims}.${signature}`;
}

/** The "What's new" texts by locale, refused when one is missing, empty or too long. */
export async function readWhatsNew(dir = path.join(repo, "docs", "store", "whats-new")) {
  const texts = {};
  for (const [locale, file] of Object.entries(whatsNewLocales)) {
    let text;
    try {
      text = (await readFile(path.join(dir, file), "utf8")).trim();
    } catch {
      throw new Error(`What's new for ${locale} is missing: docs/store/whats-new/${file}`);
    }
    if (text.length === 0) throw new Error(`What's new for ${locale} is empty`);
    if (text.length > whatsNewLimit) throw new Error(`What's new for ${locale} is over ${whatsNewLimit} characters`);
    texts[locale] = text;
  }
  return texts;
}

/** One API client: every call signs a fresh token, as waiting for a build outlives one. */
export function appStoreConnect(key, now = () => Math.floor(Date.now() / 1000)) {
  return async function call(step, method, url, body) {
    const response = await fetch(url.startsWith("http") ? url : `${apiUrl}${url}`, {
      method,
      headers: {
        Authorization: `Bearer ${signedJwt(key, now())}`,
        ...(body ? { "Content-Type": "application/json" } : {}),
      },
      body: body ? JSON.stringify(body) : undefined,
    });
    const text = await response.text();
    if (!response.ok) {
      let message = text;
      try {
        const errors = JSON.parse(text).errors ?? [];
        message = errors.map((e) => e.detail ?? e.title).join("; ") || text;
      } catch {
        // the body is not JSON; its text is the message
      }
      throw new Error(`${step} failed: HTTP ${response.status}: ${message}`);
    }
    return text ? JSON.parse(text) : {};
  };
}

/** The processed build of `version` (`buildNumber`), asked again every `pollMs` until `waitMs` ran out. */
export async function waitForBuild(call, { version, buildNumber, pollMs, waitMs, sleep }) {
  const query = new URLSearchParams({
    "filter[app]": appId,
    "filter[version]": buildNumber,
    "filter[preReleaseVersion.version]": version,
  });
  for (let waited = 0; ; waited += pollMs) {
    const { data } = await call("find the build", "GET", `/builds?${query}`);
    const state = data?.[0]?.attributes?.processingState;
    if (state === "VALID") return data[0].id;
    if (state === "FAILED" || state === "INVALID") {
      throw new Error(`Apple could not process build ${buildNumber}: ${state}`);
    }
    if (waited >= waitMs) throw new Error(`Build ${buildNumber} was not processed within ${waitMs / 60000} minutes`);
    await sleep(pollMs);
  }
}

/** The App Store version `version`, made when there is none; released by hand either way. */
export async function appStoreVersion(call, version) {
  const query = new URLSearchParams({ "filter[versionString]": version, "filter[platform]": "IOS" });
  const { data } = await call("find the version", "GET", `/apps/${appId}/appStoreVersions?${query}`);
  const found = data?.[0];
  if (found) {
    await call("release it by hand", "PATCH", `/appStoreVersions/${found.id}`, {
      data: { type: "appStoreVersions", id: found.id, attributes: { releaseType: "MANUAL" } },
    });
    return found.id;
  }
  const made = await call("make the version", "POST", "/appStoreVersions", {
    data: {
      type: "appStoreVersions",
      attributes: { platform: "IOS", versionString: version, releaseType: "MANUAL" },
      relationships: { app: { data: { type: "apps", id: appId } } },
    },
  });
  return made.data.id;
}

/** Sets "What's new" in every locale of `texts`, making a locale the version lacks. */
export async function setWhatsNew(call, versionId, texts) {
  const { data } = await call(
    "read the version's texts",
    "GET",
    `/appStoreVersions/${versionId}/appStoreVersionLocalizations`,
  );
  for (const [locale, whatsNew] of Object.entries(texts)) {
    const found = (data ?? []).find((l) => l.attributes?.locale === locale);
    if (found) {
      await call(`set What's new (${locale})`, "PATCH", `/appStoreVersionLocalizations/${found.id}`, {
        data: { type: "appStoreVersionLocalizations", id: found.id, attributes: { whatsNew } },
      });
    } else {
      await call(`add What's new (${locale})`, "POST", "/appStoreVersionLocalizations", {
        data: {
          type: "appStoreVersionLocalizations",
          attributes: { locale, whatsNew },
          relationships: { appStoreVersion: { data: { type: "appStoreVersions", id: versionId } } },
        },
      });
    }
  }
}

/** Puts the version up for review: in the submission not yet sent, or a new one. */
export async function submitForReview(call, versionId) {
  const query = new URLSearchParams({
    "filter[app]": appId,
    "filter[platform]": "IOS",
    "filter[state]": "READY_FOR_REVIEW",
  });
  const { data } = await call("find an open submission", "GET", `/reviewSubmissions?${query}`);
  let submissionId = data?.[0]?.id;
  if (!submissionId) {
    const made = await call("open a submission", "POST", "/reviewSubmissions", {
      data: {
        type: "reviewSubmissions",
        attributes: { platform: "IOS" },
        relationships: { app: { data: { type: "apps", id: appId } } },
      },
    });
    submissionId = made.data.id;
  }
  await call("add the version to the submission", "POST", "/reviewSubmissionItems", {
    data: {
      type: "reviewSubmissionItems",
      relationships: {
        reviewSubmission: { data: { type: "reviewSubmissions", id: submissionId } },
        appStoreVersion: { data: { type: "appStoreVersions", id: versionId } },
      },
    },
  });
  await call("submit for review", "PATCH", `/reviewSubmissions/${submissionId}`, {
    data: { type: "reviewSubmissions", id: submissionId, attributes: { submitted: true } },
  });
  return submissionId;
}

export async function submit({ call, version, buildNumber, texts, pollMs = 30000, waitMs = 45 * 60000, sleep }) {
  const buildId = await waitForBuild(call, {
    version,
    buildNumber,
    pollMs,
    waitMs,
    sleep: sleep ?? ((ms) => new Promise((resolve) => setTimeout(resolve, ms))),
  });
  const versionId = await appStoreVersion(call, version);
  await setWhatsNew(call, versionId, texts);
  await call("attach the build", "PATCH", `/appStoreVersions/${versionId}/relationships/build`, {
    data: { type: "builds", id: buildId },
  });
  return submitForReview(call, versionId);
}

async function main([version, buildNumber]) {
  if (!version || !buildNumber) {
    throw new Error("usage: node scripts/appStoreSubmit.mjs <version> <build number>");
  }
  const { ASC_KEY_ID: keyId, ASC_ISSUER_ID: issuerId, ASC_KEY_PATH: keyPath } = process.env;
  if (!keyId || !issuerId || !keyPath) throw new Error("ASC_KEY_ID, ASC_ISSUER_ID and ASC_KEY_PATH must be set");
  let privateKey;
  try {
    privateKey = await readFile(keyPath, "utf8");
  } catch {
    throw new Error("The App Store Connect key file cannot be read at ASC_KEY_PATH");
  }
  const texts = await readWhatsNew();
  const call = appStoreConnect({ keyId, issuerId, privateKey });
  await submit({ call, version, buildNumber, texts });
  console.log(`Version ${version} (${buildNumber}) is submitted for review; press Release once Apple approves it.`);
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? "").href) {
  main(process.argv.slice(2)).catch((error) => {
    console.error(error.message);
    process.exit(1);
  });
}
