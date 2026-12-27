// Asks Apple whether the App Store Connect key can sign and upload the iPhone app, in seconds and
// before a build is made. Nothing is changed at Apple, and neither the key nor its issuer printed.
//
//   node scripts/appStoreKeyCheck.mjs <key file> <key id> <issuer id>
//
// Without arguments it reads ASC_KEY_PATH, ASC_KEY_ID and ASC_ISSUER_ID, as on GitHub.

import { readFile } from "node:fs/promises";
import { pathToFileURL } from "node:url";
import { appId, appStoreConnect } from "./appStoreSubmit.mjs";

const uuid = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i;

/** Throws with what to do when the key cannot be used; `call` is a client of appStoreConnect. */
export async function checkKey(call, { keyId, issuerId }) {
  if (!uuid.test(issuerId)) {
    throw new Error("The issuer ID is not like 12345678-1234-1234-1234-123456789012 (no spaces, not the key ID or the team ID)");
  }
  const refused = (status, advice) => (error) => {
    throw error.message.includes(`HTTP ${status}:`) ? new Error(`${advice} (${error.message})`) : error;
  };
  await call("ask for the app", "GET", `/apps/${appId}`).catch(
    refused(401, `Apple does not know key ${keyId} with this issuer ID and key file: one of the three is wrong, or the key was revoked`),
  );
  // Only an Admin may list the people of the team, and only an Admin's key may sign in the cloud.
  await call("ask for the team", "GET", "/users?limit=1").catch(
    refused(403, `Key ${keyId} works, but it has no Admin access, which signing needs: make a new team key with Admin`),
  );
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [keyPath = process.env.ASC_KEY_PATH, keyId = process.env.ASC_KEY_ID, issuerId = process.env.ASC_ISSUER_ID] =
    process.argv.slice(2);
  try {
    if (!keyPath || !keyId || !issuerId) throw new Error("Needed: the key file, the key ID and the issuer ID");
    const privateKey = await readFile(keyPath, "utf8");
    await checkKey(appStoreConnect({ keyId, issuerId, privateKey }), { keyId, issuerId });
    console.log(`Key ${keyId} works and may sign`);
  } catch (error) {
    console.error(error.message);
    process.exitCode = 1;
  }
}
