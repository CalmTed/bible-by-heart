# Google sign-in: setting up Google Cloud

> For Fedir. What to create in Google Cloud so "Sign in with Google" works, why each step is
> needed, and where each value goes. About 30 minutes. The AI never touches Google Cloud, the
> Play Console or the server: you do these steps; a session does the code.

## How it fits together

1. On the phone, Google's sign-in sheet asks "continue as …?". Google lets only **our** app
   open that sheet: it checks the app's **package name** and the **SHA-1 fingerprint of the
   key that signed it**. That pair is an **Android client**.
2. The sheet hands the app an **ID token**: a short message signed by Google saying "this is
   account X, email Y, and this token is meant for client Z". Z is our **Web client**, whose
   id the app asks for the token with. It is called "web" only because servers are web
   clients in Google's words; no website is involved.
3. The app sends the token to bbh-api (`POST /api/user/oauth`). The server checks Google's
   signature and that the token is meant for our Web client id, then signs the person in.
   A token made for anyone else's app is refused.

So: **several Android clients** (one per package name and signing key), **one Web client**,
all in **one Google Cloud project**. Only the Web client id is ever written anywhere; the
Android clients work by existing.

## Step 1. The project

1. Open <https://console.cloud.google.com/> with the Google account that should own the app
   (the one that owns the Play Console account is simplest).
2. Top bar, project picker → **New project**, name `Bible by Heart`. If a project for the app
   already exists (Firebase or the old Expo app may have made one), use that one instead:
   its OAuth clients may already be there; check **Clients** in step 3 first.

*Why:* every client and the consent screen belong to a project; one project keeps staging and
production on the same clients, so one setup serves both servers.

## Step 2. The consent screen (Google Auth Platform)

Left menu → **Google Auth Platform** (older consoles: **APIs & Services → OAuth consent
screen**). Press **Get started** if asked.

1. **Branding:** app name `Bible by Heart`; support email: your address; developer contact:
   your address. App home page `https://biblebyheart.app`; privacy policy
   `https://biblebyheart.app/static/bible-by-heart-privacy-policy.html`; terms
   `https://biblebyheart.app/static/bible-by-heart-terms-of-service.html`; authorized domain
   `biblebyheart.app`. Skip the logo for now.
2. **Audience:** user type **External** (anyone with a Google account, not only one
   organisation).
3. **Data access:** add nothing. Sign-in asks only `openid`, `email`, `profile`, which need
   no review.

*Why:* this is what the person sees in the sheet ("Bible by Heart wants to know your name and
email"). A logo or extra scopes make Google review the app; without them it does not. Google
may still ask to verify that you own `biblebyheart.app` (through Search Console); follow its
steps if it does.

While the publishing status is **Testing**, only the **test users** you add under Audience
can sign in (up to 100): add your own Google account now. Press **Publish app** (status
**In production**) before the sign-in reaches people outside the test users.

## Step 3. The Web client (one)

**Clients → Create client** (older: **Credentials → Create credentials → OAuth client ID**).

- Application type: **Web application**; name `bbh-api`.
- Leave "Authorized JavaScript origins" and "redirect URIs" empty.
- Create. Copy the **Client ID** (ends in `.apps.googleusercontent.com`).
- It also shows a **client secret**: not needed anywhere. Don't download it, don't put it
  in a file or a message.

*Why:* the app names this id when it asks for a token, and the server accepts only tokens
addressed to it.

**Where it goes** (the client id is public, not a secret):

1. **Server:** in both env files on the VPS, `.staging.env` and `.production.env`, add a line
   `GOOGLE_OAUTH_CLIENT_IDS=<the Web client id>` and restart the containers. The server
   already reads it at each request; while it is missing the server answers "not
   configured".
2. **App:** write the id as the `Answer:` of the Google sign-in question in
   `.claude/state/QUESTION.md` (or just in a session). The session building the app side puts
   it into the build.

## Step 4. The Android clients (one per package and key)

Each is **Clients → Create client → Android**, with a package name and a SHA-1. Google allows
one client per pair, so make one for each row:

| Name | Package name | SHA-1 of | What it covers |
|---|---|---|---|
| `Play` | `com.CalmTed.bibleByHeart` | Play's **app signing key** | Everyone who installs from Google Play, internal track and production alike |
| `Upload` | `com.CalmTed.bibleByHeart` | your **upload key** | A release build you sign yourself and install by hand (optional) |
| `Debug` | `com.CalmTed.bibleByHeart.debug` | the **debug key** of this PC | The debug app a session installs on your phone and the emulator |
| `Benchmark` | `com.CalmTed.bibleByHeart` | the **debug key** of this PC | The speed-measuring build on the emulator (optional) |

Where each SHA-1 is:

- **App signing key** and **upload key:** Play Console → Bible by Heart → **Test and release →
  App integrity → App signing**. Both certificates are listed there with their SHA-1.
- **Debug key of this PC:** `17:C2:B6:16:CB:F8:E2:62:E6:43:26:26:43:B2:17:52:00:66:44:3F`
  (read from `%USERPROFILE%\.android\debug.keystore`). Another computer has its own debug key;
  print it there with

  ```powershell
  & "$env:LOCALAPPDATA\Java\jdk-21\bin\keytool.exe" -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android
  ```

  (`android` is the standard password every debug keystore has, not a secret.)

*Why:* Play re-signs every app it delivers with its own app signing key, so the store app's
fingerprint is Play's, not the upload key's. A debug build has its own package name (the
`.debug` suffix, so it sits beside the store app) and the PC's debug key, so it needs a client
of its own. A build whose pair has no client gets a sign-in sheet that fails at once.

Nothing from the Android clients is copied anywhere.

## Step 5. What to tell the session

Done when:

- the consent screen is filled and your account is a test user;
- the Web client exists and its id is in both env files on the VPS (containers restarted)
  and in `QUESTION.md`;
- the `Play` and `Debug` Android clients exist (the other two when you want them).

Changes take a few minutes, sometimes longer, to reach Google's sign-in.

## When something goes wrong

| What you see | Usually |
|---|---|
| The sheet closes at once, or "developer error" | No Android client for this package and SHA-1 pair (often the store app with only the upload key's SHA-1 registered) |
| "Access blocked: app has not completed verification" | The account is not a test user while the status is Testing |
| The sheet works, the app says the server refused | The env file lacks the Web client id, or lists a different one, or the container was not restarted |
| The server says "not configured" | `GOOGLE_OAUTH_CLIENT_IDS` is missing from that server's env file |
