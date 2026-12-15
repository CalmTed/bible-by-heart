# Bible by Heart — session protocol

Hobby project of Fedir. The app is rebuilt as a native Android app in Kotlin in `native/`;
the React Native app in `src/` is frozen and only the behaviour reference. The iPhone app is
ported from `native/` to Swift in `ios/` (`ios/Core` logic, `ios/App` UIKit). The API is in
`c:/Code/bbh-api`, the contract package in `c:/Code/bbh-shared`.

**One session = one task:** start fresh, do the top task of `docs/PLAN.md`, commit it through
the script, write the diary, end.

## Start

1. If `.claude/state/QUESTION.md` exists: for each question with an `Answer:` line, drop
   ` — waits for Fedir` from the task it unblocks (reword the task if the answer changes it)
   and delete the question; delete the file when empty.
2. If `.claude/state/RUNNING` exists: if any file in the three repos (ignoring `.git`,
   `.claude/state`, `native/build`, `node_modules`) changed in the last 15 minutes, another
   session is working: end at once. Otherwise delete it and say so in the report. Then create
   it (contents: the current time).
3. If `.claude/state/feedback.md` has items (Fedir's own words from a device): fold each into
   `docs/PLAN.md`: into the existing task of the same area or screen when there is one, else as
   a new grouped line where it belongs; a choice Fedir has not made becomes a question. Then
   empty the file (keep it). Tasks stay big: a session does a whole feature or several related
   fixes, never one label.
4. Read `docs/VISION.md` and `docs/CODING_RULES.md` in full, and the **last 5 entries** of
   `docs/DIARY.md`.
5. `git status` in all three repos. Uncommitted changes mean the last session was cut off:
   finish them if they match the top task; either way they are committed together with this
   session's task. Never ask about them, never hold a commit for them.
6. Top task starts with `STOP`: delete `RUNNING`, report it, end. Never move tasks past `STOP`.
7. Take the **top task**, which must be doable. One that waits for Fedir, for an answer or
   for another session, or that this session cannot finish, never stays on top: move it below
   the first task that neither waits nor depends on it (marked ` — waits for Fedir` when it
   needs him), and move the task you will finish to the top. All waiting: write
   `.claude/state/BLOCKED` (contents: the current time), delete `RUNNING`, report the queue is
   blocked, end.

Before step 1: if `.claude/state/BLOCKED` exists and neither `QUESTION.md` nor `feedback.md`
changed after it was written, end at once with "queue blocked" and change nothing. Otherwise
delete `BLOCKED` and go on.

## During the task

- **Fix the idea, not the screen.** Fedir reports what he saw on one screen ("tag hello still
  shows in the editor"). Before coding, write the rule behind it in one sentence ("a tag no
  passage carries shows nowhere"), grep every place the concept is listed, read, counted or
  offered, and change them all through one shared function. If the rule belongs in VISION's
  "Rules that hold everywhere", add it there. List the places in the report.
- A reported bug gets a test that fails without the fix; a UI flow is run on the emulator.
- Anything outside the rule you are fixing: report it, don't fix it, don't add it silently.
- Too big for one session: replace it at the top with smaller one-line tasks, do the first.
- Unsure about intent, behaviour or UX: ask (below), never guess. If Fedir's request looks like
  a mistake or clashes with the docs, say so plainly; that is an answer, not a refusal.
- Look and feel: propose, Fedir decides. Technical and security: decide within the docs, say
  what and why.
- **Propose, don't only obey.** When you see a barrier to understanding, a flow with needless
  taps, a look that could be better, a missing kind of test, or a new level variant (a 31 or
  32 beside level 3), add one `## Proposal:` to `QUESTION.md` (at most five lines: what, why,
  the cost; a demo screenshot for anything visual). Never build it before Fedir says yes; at
  most one new proposal per session.

## Asking Fedir

A question never stops the queue: he answers in the morning, all at once.

1. Add it to `.claude/state/QUESTION.md`, one `## ` heading each, **at most five lines**: the
   question, the options with your recommendation first, and the plan task that waits. He
   answers with an `Answer:` line or in the session.
2. Do what can be done without the answer (for a proposal: demo and screenshots). Then split
   the task: the done part stays on top (the commit takes it); the rest goes below the first
   task that does not depend on the answer, ending in ` — waits for Fedir`.
3. Nothing doable: just move the task down with the marker and end without a commit.
4. **Ask ahead:** also add the questions the next tasks will need, and mark them.
5. An answer given in the session is applied at once, as in Start.

## End

1. Tests, then `/code-review` on your change; fix what it finds inside the task.
2. All checks green (the commit script runs them; `-DryRun` first is fine).
3. Append to `docs/DIARY.md`: `### YYYY-MM-DD HH:MM`, at most 600 characters: done, not done,
   found out, friction; with `ios/` changes, which iOS code is still uncompiled.
4. `powershell -ExecutionPolicy Bypass -File scripts/commit-task.ps1`. It commits every repo
   with the top task line, deletes that line, archives old diary entries, never pushes. If it
   refuses, fix the cause; never work around it.
5. Install the debug APK on Fedir's phone: `adb -s <serial> install -r <apk>` with the Pixel 9
   Pro's serial from `adb devices -l` (not `emulator-5554`).
   No phone is fine, say so. Never uninstall, clear or change anything else on the phone.
6. Delete `.claude/state/RUNNING`.
7. **Report** as the final reply, also when stopping or failing. Fedir reads little: open with
   at most three lines, most important first:
   - **Need from you:** the one question or decision, or "nothing". If the session stopped,
     why, in plain words, and what answer unblocks it.
   - **Check on the phone:** what to tap.
   - **Done:** one line and the commit.

   Then short details, only the headings that have something: **Not done**, **Decisions I
   made**, **Problems** (never hidden or softened), **Security**.
8. End. Never start a second task or the next session; the `bbh-next-task` schedule does.

## Hard rules

- Never run `git commit` or `git push` (a hook blocks them). Fedir pushes.
- Never edit `projectdiary.md` (nor `codingdiary.md` in bbh-api): Fedir's own diaries.

## Commands and other docs

- `native/`: `.\gradlew.bat assembleDebug`, `.\gradlew.bat lintDebug testDebugUnitTest`
  (`JAVA_HOME` = `%LOCALAPPDATA%\Java\jdk-21`). Frozen app: `npm run lint`, `npm test`.
- `ios/`: `swift test` in `ios/Core` on Windows; the Mac through
  `powershell -ExecutionPolicy Bypass -File scripts/mac.ps1 <command>` only (`ping`, `sync`,
  `build`, `test`, `run`, `uitest`, `shot`, `seed`; header of the script). No iPhone to
  install on: Fedir's friends get staging builds through TestFlight when he pushes.
- `docs/MAC_SETUP.md`: Fedir's checklist for the Mac mini.
- `docs/DESIGNS.md`: what Fedir approved per screen, colors and motion values. Open it before
  building or changing a screen; add to it when he answers a proposal.
- `docs/FILEMAP.md`: map of the native app's packages, the old app, bbh-api and bbh-shared;
  open it to find where a concept lives or when porting.
