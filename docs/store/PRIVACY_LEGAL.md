# Privacy: where a lawyer is worth asking

> The AI is no lawyer. The policy pages (bbh-api `static/`) and the store answers
> (`PLAY_DATA_SAFETY.md`, `APP_STORE.md`) are honest descriptions of what the code does; these
> are the points where the law, not the code, decides. Most worth one paid hour first: 1 and 2.

1. **Faith is a special category (GDPR art. 9).** Data revealing religious beliefs may be
   processed only on explicit consent (or another art. 9 ground). The sync question is meant to
   be that consent: it names faith and that the server can read it, and "Not now" sends
   nothing. Ask whether its wording is enough, and whether withdrawing it must be possible
   without deleting the account (today the account's deletion is the way).
2. **The policy names no legal basis per purpose** (consent for sync, contract for the account,
   legitimate interest for security logs and reports). The GDPR asks for them; a lawyer can
   word them in one short section. Also whether Ukraine's law on personal data asks for more.
3. **The hosting company is a processor.** It needs a data processing agreement (most VPS
   providers offer one to accept online), and if the server is outside the EU, the policy must
   say where and on what basis the data goes there.
4. **Age.** The policy says 13; several EU countries set 16 for consent to online services.
   The app asks no age.
5. **Backups.** "Deleted within 16 days from backups" is honest; ask whether the policy should
   also say that a restore from a backup never brings a deleted account back (a restore from a
   copy made before the deletion would bring it back, unless it is deleted again by hand).
6. **Server access logs** keep the internet address two weeks for security: legitimate interest,
   probably no store declaration; worth one sentence of confirmation.
7. **Crossway (ESV)**: the server asks for texts by address only; their terms of use for the
   API are worth reading again before production, apart from privacy.
