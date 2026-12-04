# Bible by Heart — session protocol

Hobby project of Fedir. The app is being rebuilt as a native Android app in Kotlin in
`native/`; the React Native app in `src/` is frozen and is only the behaviour reference.
The API lives in `c:/Code/bbh-api`, the contract package in `c:/Code/bbh-shared`.

**One session = one task.** A session starts fresh, does the top task of the plan, commits
it through the script, writes the diary, and ends.

## Start of a session

1. If `.claude/state/QUESTION.md` exists, an earlier session is waiting for Fedir.
   - If it has an `Answer:` line from Fedir, read it, delete the file, and go on.
   - Otherwise end the session immediately without doing anything.
2. If `.claude/state/RUNNING` exists and is younger than 6 hours, another session is working:
   end immediately. Otherwise create it (contents: the current time).
3. Read `docs/VISION.md` and `docs/CODING_RULES.md` in full.
4. Read only the **last 5 entries** of `docs/DIARY.md`.
5. Run `git status` in all three repos. Uncommitted changes mean the previous session was cut
   off (usually by the usage limit): check them against the top task and finish that task.
   If they do not match the top task, ask (below).
6. Take the **top task** of `docs/PLAN.md`.

## During the task

- Stay inside the task. Anything else you notice: report it to Fedir, don't fix it, don't add
  it to the plan silently.
- If the task is too big for one session, replace it at the top of the plan with several
  smaller one-line tasks, then do the first one.
- If you are unsure about intent, behaviour, UX, or anything in VISION.md's open decisions:
  **ask and stop.** Never guess.
- Look and feel: propose, Fedir decides. Technical and security: decide within the docs and
  say what you chose and why.

## Asking Fedir

Write `.claude/state/QUESTION.md`: the question in plain words, the options with your
recommendation, and what is already done. Say the same in the session's reply, delete
`.claude/state/RUNNING`, and stop. Fedir answers in this session (from his phone through
Remote Control) or by adding an `Answer:` line to the file. If he answers in the session,
delete the question file and continue.

## End of a session

1. All checks green (the commit script runs them; you can run it with `-DryRun` first).
2. Append one entry to `docs/DIARY.md`: `### YYYY-MM-DD HH:MM`, then at most 600 characters —
   what was done, what was not, what was found out, friction.
3. Run `powershell -ExecutionPolicy Bypass -File scripts/commit-task.ps1`. It commits every
   repo with the top task line as the message, deletes that line from the plan, archives old
   diary entries, and never pushes. If it refuses, fix the cause; never work around it.
4. Delete `.claude/state/RUNNING`.
5. **Report to Fedir** as the session's final reply (also when the session stops to ask, or
   fails). Plain words, these headings, "none" where empty:
   - **Planned** — the task, and what result was expected.
   - **Done** — what was completed, and the commit.
   - **Not done** — what is left or was skipped, and why.
   - **Decisions I made** — choices too small to ask about but worth knowing, so Fedir
     understands how things work (a library, a naming, a behaviour, a trade-off).
   - **Problems** — everything that went wrong or was hard: errors, failed checks, redos,
     misunderstandings, tool trouble. Never hidden, never softened.
   - **Security** — anything security-related touched or noticed.
   - **For Fedir** — questions, and what to check on a phone.
   The diary entry is the short version of this report.
6. If the task was committed and nothing waits on Fedir, start the next session: run the
   scheduled task `bbh-next-task` now (a fresh session with the default setup, Opus). If that
   is refused (for example because this session is that task's run), the hourly schedule
   starts it instead; the schedule exists only to resume after a usage limit.
7. End. Do not start a second task in this session.

## Hard rules

- **Never run `git commit` or `git push` yourself** (a hook blocks it). Never push at all:
  Fedir pushes when he wants a build.
- Never edit `projectdiary.md` (nor `codingdiary.md` in bbh-api): Fedir's personal diaries.
- No task numbers, step IDs or `§` references in code, comments, tests or commit messages.
- Error counts are never shown to the user. Offline-first: nothing in the core app needs the
  network or an account.
- UI strings in both English and Ukrainian.

## Commands

- Native app (in `native/`): `.\gradlew.bat assembleDebug`, `.\gradlew.bat lintDebug testDebugUnitTest`
- Frozen React Native app: `npm run lint`, `npm test`
- `docs/FILEMAP.md` maps the React Native app, bbh-api and bbh-shared; open it when porting.
