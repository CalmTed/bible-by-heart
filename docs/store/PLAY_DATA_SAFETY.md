# Play Console: Data safety, ready to enter

> Drafts for Fedir to enter in Play Console › App content › Data safety, after sync is on
> production. The App Store's answers are in `APP_STORE.md`; the policy pages are in bbh-api's
> `static/`. What a lawyer is worth asking is in `PRIVACY_LEGAL.md`.

## Overview

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | Yes |
| Is all of the user data collected by your app encrypted in transit? | Yes (HTTPS only) |
| Which of the following methods of account creation does your app support? | Username and other authentication (email code), OAuth (Google) |
| Do you provide a way for users to request that their data is deleted? | Yes |
| Delete account URL | https://biblebyheart.app/static/bible-by-heart-account-deletion.html |
| Privacy policy URL | https://biblebyheart.app/static/bible-by-heart-privacy-policy.html |

Nothing is **shared** (passed to a third party) in Play's sense: Google and Apple sign-in, Gmail
for the codes and the hosting company act for us, which Play counts as service providers, not
sharing. Nothing is processed **ephemerally** only. Every type below is **optional**: the app
works without an account, sync and reports.

## Data types collected

| Category › type | Collected | Shared | Optional | Purposes | What it is |
|---|---|---|---|---|---|
| Personal info › Email address | Yes | No | Yes | Account management, App functionality | The account's email; the sign-in code goes to it |
| Personal info › Name | Yes | No | Yes | Account management | The name the person chose, else one the server made |
| Personal info › User IDs | Yes | No | Yes | Account management | The account's id, and the Google account id when signing in with Google |
| App activity › Other user-generated content | Yes | No | Yes | App functionality, Analytics | With sync agreed: passages and their texts, tags, train modes, settings, the history of tests; the admin page counts, over all accounts, how many learn each day (totals only), and which passages at least three accounts saved, to recommend them |
| App activity › App interactions | Yes | No | Yes | Analytics | Only with anonymous statistics turned on (off at first): once a day, how many tests, trainings and passages at their goal level; no id |
| Messages › Other in-app messages | Yes | No | Yes | App functionality | A report's text, and an email for the reply when given |
| App info and performance › Diagnostics | Yes | No | Yes | App functionality | A report's screen name and the app and Android versions |

**Religious or philosophical beliefs:** not declared, Fedir's decision (2026-12-23): the app
does not ask about beliefs or analyse them. The synced passages are user-generated content above.

Not collected: location, contacts, photos, files, device ids, health, financial info (until
the supporters' purchases exist: then "Financial info › Purchase history" is added), web
history, crash logs (the app has no crash reporting). The internet address in the server's
access log (kept two weeks, for security only) is not a data type Play lists unless it is used
to tell a location; it is not.

## Security practices section

- Data is encrypted in transit: yes.
- Users can request deletion: yes, in the app (Settings › name › Delete account) and by email.
- Independent security review: no.
- Committed to Play Families policy: no (not made for children).
