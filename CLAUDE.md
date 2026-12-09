# Bible by Heart — session protocol

Hobby project of Fedir. The app is being rebuilt as a native Android app in Kotlin in
`native/`; the React Native app in `src/` is frozen and is only the behaviour reference.
The API lives in `c:/Code/bbh-api`, the contract package in `c:/Code/bbh-shared`.

**One session = one task.** A session starts fresh, does the top task of the plan, commits
it through the script, writes the diary, and ends.

## Start of a session

1. If `.claude/state/QUESTION.md` exists, read it. For each question with an `Answer:` line
   from Fedir: drop ` — waits for Fedir` from the task it unblocks (reword the task if the
   answer changes it) and delete the question from the file; delete the file when it is empty.
   Unanswered questions do not stop the session (see "Asking Fedir").
2. If `.claude/state/RUNNING` exists, find the last file change made by anything other than the
   current session: the newest modification time of any file in the three repos, ignoring
   `.git`, `.claude/state`, `native/build`, `node_modules` and this session's own edits. If that
   change is no more than 15 minutes old, another session is working: end immediately. If it
   is more than 15 minutes old, the session that made `RUNNING` is stuck or was cut off: delete
   it, say so in the report. Then create it (contents: the current time).
3. Read `docs/VISION.md` and `docs/CODING_RULES.md` in full.
4. Read only the **last 5 entries** of `docs/DIARY.md`.
5. Run `git status` in all three repos. Uncommitted changes mean the previous session was cut
   off (usually by the usage limit): check them against the top task and finish that task.
   If they do not match the top task, ask (below).
6. If the top task of `docs/PLAN.md` starts with `STOP`, the queue is stopped: delete
   `RUNNING`, report that it is stopped, and end. Never move tasks past a `STOP` line.
7. Take the **top task** of `docs/PLAN.md`. A task ending in ` — waits for Fedir` is never
   taken: if one is on top, move it down below the first task that does not wait and does not
   depend on its answer, then take the new top. If every task left waits or depends on an
   answer, delete `RUNNING`, report that the queue is blocked, and end.

## During the task

- **Fix the idea, not the screen.** Fedir reports what he saw on one screen ("tag hello still
  shows in the editor"). Before coding, name the rule behind it in one sentence ("a tag no
  passage carries shows nowhere"), grep every place that concept is listed, read, counted or
  offered, and change them all through one shared function. List those places in the report.
  If the rule clashes with something else (a feature that needs the opposite), ask, with the
  clash in one line.
- "Checked by reading only" is not done for a bug Fedir reported: write the test that fails
  without the fix, and run the flow on the emulator when it is a UI flow.
- Stay inside the task. Anything else you notice: report it to Fedir, don't fix it, don't add
  it to the plan silently.
- If the task is too big for one session, replace it at the top of the plan with several
  smaller one-line tasks, then do the first one.
- If you are unsure about intent, behaviour, UX, or anything in VISION.md's open decisions:
  **ask** (below). Never guess.
- Look and feel: propose, Fedir decides. Technical and security: decide within the docs and
  say what you chose and why.

## Asking Fedir

A question never stops the queue: Fedir may be asleep, and the work that does not need him
goes on while he is away. He answers in the morning, all questions at once.

1. Add the question to `.claude/state/QUESTION.md` (a list, one `## ` heading per question):
   the question in plain words, the options with your recommendation, what is already done,
   and which plan task waits for it. Fedir answers by adding an `Answer:` line under it, or in
   the session.
2. Do everything that can be done without the answer (for a proposal: the demo and the
   screenshots). Then replace the top task with two lines: on top, the part that is done; and,
   below the first task that does not depend on the answer, the rest, ending in
   ` — waits for Fedir`. Finish the session normally: the commit takes the done part's line.
3. If nothing can be done without the answer, only move the task down with the marker, and end
   without a commit.
4. **Ask ahead.** Whenever a session asks, it also reads the next tasks of the plan and adds
   every question they will need (an `Ask Fedir` task, a proposal to approve, an unclear
   intent), so one round of answers unblocks as much as possible. Mark those tasks too.
5. If Fedir answers in the session, apply the answer at once as in "Start of a session".

## End of a session

1. Run the tests, then review your own change with `/code-review` when there is code to
   review, and fix what it finds inside the task.
2. All checks green (the commit script runs them; you can run it with `-DryRun` first).
3. Append one entry to `docs/DIARY.md`: `### YYYY-MM-DD HH:MM`, then at most 600 characters —
   what was done, what was not, what was found out, friction.
4. Run `powershell -ExecutionPolicy Bypass -File scripts/commit-task.ps1`. It commits every
   repo with the top task line as the message, deletes that line from the plan, archives old
   diary entries, and never pushes. If it refuses, fix the cause; never work around it.
5. Install the committed app on Fedir's phone by hand with wireless adb, every session: build
   `native/app/build/outputs/apk/debug`, then `adb -s <phone serial> install -r <apk>` with the
   phone's serial from `adb devices -l` (the Pixel 9 Pro, not `emulator-5554`). Do not use
   `scripts/install-phone.ps1` for this. No phone connected is fine, say so; a failed install
   goes under Problems. Never uninstall, clear or change anything else on the phone.
6. Delete `.claude/state/RUNNING`.
7. **Report to Fedir** as the session's final reply (also when the session stops to ask, or
   fails). Fedir reads little, so it opens with at most three lines, most important first:
   **Need from you:** the one question or decision, or "nothing"; **Check on the phone:**
   what to tap; **Done:** one line. If the session stopped or asks, the first line says why in
   plain words and what answer unblocks it. If Fedir's request is wrong or clashes with the
   docs, say so plainly there. Then the details, under these headings, "none" where empty:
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
8. End. Do not start a second task in this session, and do not try to start the next
   session: a session cannot do that. The `bbh-next-task` schedule starts it.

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
- `docs/DESIGNS.md` records what Fedir approved in each proposed screen; open it before
  building or revising one, and add to it when he answers a proposal.
