# Mac mini setup (Fedir, once, about an hour)

> The Mac mini builds the iPhone app. Sessions reach it from the Windows PC over SSH through
> `scripts/mac.ps1`; a GitHub Actions runner on it uploads to TestFlight and the App Store when
> you push. When everything below works, write `Answer: done` under the Mac question in
> `.claude/state/QUESTION.md` (or the step that failed).

## 1. macOS and Xcode (on the Mac)

1. macOS Sequoia 15.6 or newer (an Intel Mac mini 2018 runs Sequoia; it cannot run macOS 26,
   so a future Xcode that needs 26 would move store builds to GitHub's hosted Macs).
2. Xcode 26.3, the last Xcode that runs on Sequoia (26.4 and later need macOS 26, which the
   2018 Mac mini cannot run, so the App Store does not offer Xcode at all): `Xcode_26.3.xip`
   from developer.apple.com/download/all, signed in with the developer Apple ID. Expand it,
   move `Xcode.app` to `/Applications` in place of the old one, open it once and let it
   install its components. When the App Store starts asking for an iOS 27 SDK (likely spring
   2027), store builds move to GitHub's hosted Macs; this Mac still builds and tests.
3. In Terminal:
   ```sh
   sudo xcode-select -s /Applications/Xcode.app
   sudo xcodebuild -license accept
   xcodebuild -downloadPlatform iOS
   sudo DevToolsSecurity -enable
   ```
   The last line lets UI tests started over SSH attach to the simulator without asking for a
   password on the Mac's screen.
4. Xcode → Settings → Accounts: sign in with the developer Apple ID (team `78UUZH378R`).
5. System Settings → Energy: "Prevent automatic sleeping when the display is off" on, "Start
   up automatically after a power failure" on.

## 2. SSH from the PC

1. On the Mac: System Settings → General → Sharing → **Remote Login** on, "Only these users":
   your own user. Note the Mac's local hostname shown there (like `Fedirs-Mac-mini.local`).
2. On the PC, in PowerShell, make a key for the Mac only (empty passphrase, so sessions run
   unattended):
   ```powershell
   ssh-keygen -t ed25519 -f $HOME\.ssh\id_ed25519_bbh_mac -N '""' -C bbh-pc
   ```
3. Add an entry to `C:\Users\fedir\.ssh\config` (create the file if missing):
   ```
   Host bbh-mac
     HostName Fedirs-Mac-mini.local
     User <your Mac user name>
     IdentityFile ~/.ssh/id_ed25519_bbh_mac
     IdentitiesOnly yes
     ServerAliveInterval 30
   ```
4. Copy the key over (asks the Mac password once):
   ```powershell
   Get-Content $HOME\.ssh\id_ed25519_bbh_mac.pub | ssh bbh-mac "mkdir -p ~/.ssh && chmod 700 ~/.ssh && cat >> ~/.ssh/authorized_keys && chmod 600 ~/.ssh/authorized_keys"
   ```
5. Check, which must print Xcode's version without a password:
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts/mac.ps1 ping
   ```
   If `.local` names do not resolve, reserve the Mac's address in the router and put the IP
   in `HostName`.

## 3. The GitHub Actions runner (on the Mac)

The runner builds, signs and uploads on push. It gets its own macOS user, so a workflow never
touches your files or your keychain.

1. System Settings → Users & Groups: add a **Standard** user `bbhrunner`. Log in as it once,
   open Xcode once, and sign in to the developer Apple ID in Xcode → Settings → Accounts.
2. The App Store Connect key: from the PC copy `C:\Code\bible-by-heart\AuthKey_PF576JZ6Z3.p8`
   to the Mac (AirDrop or a USB stick, not a cloud drive) into
   `/Users/bbhrunner/.appstoreconnect/private_keys/`, then in Terminal as `bbhrunner`:
   `chmod 600 ~/.appstoreconnect/private_keys/AuthKey_PF576JZ6Z3.p8`. Delete it from the PC
   and from the Mac's Downloads. Put the Issuer ID (App Store Connect → Users and Access →
   Integrations) into GitHub → the repo → Settings → Secrets and variables → Actions as the
   secret `APP_STORE_CONNECT_ISSUER_ID`.
3. GitHub → the bible-by-heart repo → Settings → Actions → Runners → **New self-hosted runner**
   → macOS, x64. Run the shown commands in Terminal as `bbhrunner`, in `~/actions-runner`;
   at the labels prompt add `bbh-mac`. Then `./svc.sh install` and `./svc.sh start`.
4. Keep `bbhrunner` logged in in the background (fast user switching back to your user), so
   the runner keeps running.
5. GitHub → Settings → Actions → General → "Fork pull request workflows": **Require approval
   for all external contributors**. Our iOS workflows run only on push to `staging` and
   `production`, never on pull requests.

## 4. In App Store Connect (once, any computer)

- Apple's **Small Business Program** (Apple keeps 15% instead of 30%): enrol in App Store
  Connect → Agreements, Tax, and Banking, if not done for the Expo app.
- TestFlight → Internal Testing: add your friends as testers (they need to be users of the
  App Store Connect team with any role), so staging builds reach them.
