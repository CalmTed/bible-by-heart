// PreToolUse hook: commits and pushes go only through scripts/commit-task.ps1.
// Exit code 2 blocks the tool call and shows the message to Claude.
let input = '';
process.stdin.on('data', (chunk) => (input += chunk));
process.stdin.on('end', () => {
  let command = '';
  try {
    command = JSON.parse(input).tool_input?.command ?? '';
  } catch {
    process.exit(0);
  }
  const gitWrite = /\bgit\b[^|;&\n]*\s(commit|push|merge|rebase|reset\s+--hard|tag)\b/;
  const noVerify = /--no-verify\b/;
  if (gitWrite.test(command) || noVerify.test(command)) {
    process.stderr.write(
      'Blocked: never run git commit/push/merge/rebase/reset --hard/tag yourself. ' +
        'When the task is finished, run scripts/commit-task.ps1 (it commits with the top PLAN line and never pushes).',
    );
    process.exit(2);
  }
  process.exit(0);
});
