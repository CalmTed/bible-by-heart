# Hand-over: what Fedir does next (2026-12-17)

The scheduled sessions are switched off: `bbh-next-task-2` (every 15 minutes) and
`bbh-resume-queue` (the one-time 02:20 restart) are deleted. Their prompts are kept in
`C:\Users\fedir\.claude\scheduled-tasks\<name>\SKILL.md`, so the queue can be restarted from
the app's Scheduled page with that prompt when you want it again. The "Щодня" schedule of the
other project (`daily-next-task`) was already paused and is left as it was.

Done and committed in this session: **iOS sign in with Apple and Google**, **iOS delivery**
(the TestFlight and App Store workflows) and an **open-source tidy**. Everything else above
`STOP WAIT FOR PUBLICATION` waits for you, and nothing below `STOP` was touched: only you
delete that line.

## 1. Push

Nothing is pushed. Push all three repos when you are ready:

```powershell
git -C C:\Code\bible-by-heart push
```
```powershell
git -C C:\Code\bbh-api push
```
```powershell
git -C C:\Code\bbh-shared push
```

The server must be deployed with the new bbh-api before an iPhone build signs in with Apple:
the `appleGrant` column is added to `users` by itself on start (as the other added columns).

## 2. Apple and Google sign-in on the iPhone (about 20 minutes)

### 2a. Sign in with Apple: the capability

developer.apple.com → Certificates, Identifiers & Profiles → Identifiers →
`com.CalmTed.bibleByHeart` → tick **Sign in with Apple** → Save. (Xcode's automatic signing
may already have done it on the Mac's first build; then it is ticked.)

### 2b. Sign in with Apple: the key (for revoking at account deletion)

1. Keys → **+** → name `BBH Sign in with Apple` → tick **Sign in with Apple** → Configure →
   primary App ID `com.CalmTed.bibleByHeart` → Save → Continue → Register.
2. Download the `.p8` (only once possible) and note its **Key ID**.
3. Put the file on the server beside the database (never in git), readable only by the
   server's user.
4. Add to the server's `.staging.env` and `.production.env`:

```
APPLE_OAUTH_CLIENT_IDS=com.CalmTed.bibleByHeart
APPLE_TEAM_ID=78UUZH378R
APPLE_SIGN_IN_KEY_ID=<the Key ID>
APPLE_SIGN_IN_KEY_FILE=<full path of the .p8 on the server>
```

Without `APPLE_OAUTH_CLIENT_IDS` the server refuses Apple sign-ins ("not configured").
Without the three key lines Apple sign-in still works, but deleting an account cannot revoke
its Apple grant, which Apple's review asks for.

### 2c. Sign in with Apple: emails to Apple's relay addresses

A person who hides their email gets an `@privaterelay.appleid.com` address; Apple forwards
only mail from registered senders. Certificates, Identifiers & Profiles → Services →
**Sign in with Apple for Email Communication** → Configure → add the domain
`biblebyheart.app` and the address the server mails from (`MAIL_LOGIN` in the env file).
The domain needs SPF passing (Apple shows the check).

### 2d. Google on the iPhone: the iOS client id

1. console.cloud.google.com → the project that has the Android and Web clients → APIs &
   Services → Credentials → **Create credentials → OAuth client ID** → type **iOS** →
   bundle ID `com.CalmTed.bibleByHeart` → Create.
2. Copy its **client ID** (`…apps.googleusercontent.com`).
3. Add it to `GOOGLE_OAUTH_CLIENT_IDS` in the server's env files (comma after the ones there).
4. Write it as an `Answer:` under "iOS: three small things…" in `.claude/state/QUESTION.md`.
   A session then puts it into `GoogleWebSignIn.iphoneClientId` (one line); until then the
   iPhone's sign-in form shows Apple and the email code only, no Google button.

## 3. The Mac mini's GitHub runner (about 30 minutes)

Section 3 of `docs/MAC_SETUP.md`: the `bbhrunner` user, the App Store Connect key
`AuthKey_PF576JZ6Z3.p8` (move it off the PC afterwards), the self-hosted runner with label
`bbh-mac`. The Mac has 13 GB free; the iOS 18.2 and 18.3 simulators (16 GB) can go:
Xcode → Settings → Components. Then write `Answer: done` under the Mac question. This
unblocks "MILESTONE iOS: first build on the Mac" (TestFlight for your friend).

Also in GitHub → bible-by-heart → Settings → Secrets and variables → Actions: the secret
`APP_STORE_CONNECT_ISSUER_ID` (App Store Connect → Users and Access → Integrations →
Issuer ID). Then a push to `staging` uploads to TestFlight by itself.

Also section 4 there: the Small Business Program and the TestFlight testers.

### Before the first push to `production` for the iPhone

- Read and edit `docs/store/whats-new/en-US.txt` and `uk.txt`: the push submits them as
  "What's new". They mention Google sign-in, so do section 2d first or drop it from the text.
- Paste the texts and privacy answers from `docs/store/APP_STORE.md` into App Store Connect
  (a draft: the Ukrainian name is a proposal). Screenshots come after the first Mac build.
- After Apple approves, press **Release** in App Store Connect.

## 4. Swift on the PC (optional, about 10 minutes, needs admin)

In an admin PowerShell, one after the other:

```powershell
winget install --id Microsoft.VisualStudio.2022.BuildTools --override "--passive --wait --add Microsoft.VisualStudio.Component.VC.Tools.x86.x64 --add Microsoft.VisualStudio.Component.Windows11SDK.22621"
```
```powershell
winget install --id Swift.Toolchain -e
```

Sessions compile `ios/Core` on the Mac meanwhile, so this only matters when the Mac is off.

## 5. Questions waiting in `.claude/state/QUESTION.md`

Answer with an `Answer:` line under each; recommendation first in each one.

- **Premium**: what it unlocks and the price (blocks the two Premium tasks).
- **Suggestion topic names**: interface or translation language (blocks nothing).
- **Psalm titles in verse 1**: drop or keep (blocks nothing).
- **Proposal: the store's top picture** redrawn without «граючи».
- **Proposal: close the public /stats page** of the server.
- **iPhone iCloud backup** of the app's data: keep (default) or opt out.
- **iOS universal links**: drop until there is something to open, or open home
  (blocks the "iOS universal links" task).
- **Open source: which license** (none yet, so nobody may legally reuse the code), and
  whether `projectdiary.md` stays public.

## 6. The queue after this

Top of `docs/PLAN.md`, in order:

1. iOS universal links: waits for your answer (section 5).
2. MILESTONE iOS: first build on the Mac: waits for the runner (section 3).
3. `STOP WAIT FOR PUBLICATION`: only you delete it. Below it: account screen fixes, motion,
   level 32, admin panel, sync, premium, hardening, 1.0. Delete the line when you want
   sessions to go on with those.

To restart the queue: in the app's Scheduled page make a task from the kept prompt in
`C:\Users\fedir\.claude\scheduled-tasks\bbh-next-task-2\SKILL.md`, or start one session by
hand with "do the top task of docs/PLAN.md".

## 7. The open-source tidy

- Removed: `scripts/turkonyakPage.mjs` and `turkonyak-photos.json` (the one-time Турконяк
  photo reader; every photo was done; it held paths of your PC), `docs/GOOGLE_SIGNIN_SETUP.md`
  (Android's Google setup, done). Both stay in git history if ever needed.
- Out of git but kept on this PC: `docs/diary-archive/` (old session diary weeks).
- `.gitignore` grouped, with the React Native part marked to go with it.
- `readme.md` rewritten for the public: what the app is, the folders, how to build.
- The list of what deleting the React Native app removes and keeps is at the top of the
  "Repo 1" section in `docs/FILEMAP.md`.
- Not in git, but on this PC, worth your look: `AuthKey_PF576JZ6Z3.p8` in the repo root (the
  App Store Connect key; move it to the Mac, then delete it here) and old pictures in
  `.claude/state/` (`image.png`, `image-1.png`, the vecteezy phone frame).
- Delete this file once you have done what is in it.
