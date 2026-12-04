# DIARY — one entry per session

> Newest at the bottom. Each session reads the last 5 entries, never the whole file.
> Entry = a `### YYYY-MM-DD HH:MM` header line, then at most **600 characters**: the task,
> what was done, what was not, what was found out, and friction (AI mistakes, redos, round
> trips; "none" if clean). Over the limit = rewrite shorter. No task numbers.
> `scripts/commit-task.ps1` refuses to commit without today's entry, and moves entries older
> than 7 days to `diary-archive/<year>-W<week>.md`.

---

### 2026-12-04 18:00
Workflow setup. Merged ARCHITECTURE + STRATEGY into VISION.md for the native Kotlin rebuild (Android only, new state, no migration). Rewrote CODING_RULES, PLAN as a linear queue with milestones, this diary format. Added commit script, git-blocking hook, scheduled runner. Old diary archived. Lost: the uncommitted additions in the old CODING_RULES (overwritten before backup). Friction: that overwrite.

### 2026-12-04 19:45
Android SDK installed (platform 36, build-tools 36.1.0, emulator, x86_64 image), AVD `bbh`. No JDK existed (PATH stale): Fedir approved portable OpenJDK 21 in %LOCALAPPDATA%\Java. Headless emulator boots in ~40 s; adb input and screencap work. Docs: no runtime libraries, own UI kit on Views, speed budgets, motion/design principles, screenshot limits. Plan reworked for that. Friction: `;` in sdkmanager ids broken by PowerShell; JDK path assumed, not checked.

### 2026-12-04 20:25
native/ Gradle project: Gradle 9.9.3 wrapper (checksum-verified), AGP 9.5.3 with built-in Kotlin, compile/target 36, min 26. Runtime deps: kotlin-stdlib only. Version name from package.json; version code = UTC yyMMddHH+tens-of-minute like the Expo build, so Play accepts it. One MainActivity with a TextView. Debug APK, lint, tests green. No icon yet; allowBackup=false. Friction: heredoc ate regex escapes; versionName shadowed in defaultConfig, built empty until renamed; lint rejected an unescaped local.properties.
