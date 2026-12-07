<#
  Fedir's script: pushes the local `staging` branch of bible-by-heart to GitHub. The push starts
  the "Submit staging to Play Store" workflow, which builds the native app and releases it on
  the Play internal track. The AI never runs this script.

  Steps:
    1. Refuse while an AI session is working (.claude/state/RUNNING younger than 3 hours).
    2. Refuse unless bible-by-heart is on `staging` with nothing uncommitted.
    3. Show the commits that GitHub does not have yet.
    4. Run the native lint and unit tests (the workflow runs them too; here a failure shows in
       a minute instead of after the upload). -SkipChecks skips them.
    5. Ask, then push. -Yes pushes without asking.
#>
param([switch]$SkipChecks, [switch]$Yes)

$ErrorActionPreference = 'Stop'
$appRepo = Split-Path -Parent $PSScriptRoot

function Fail([string]$why) {
  Write-Host "PUSH REFUSED: $why" -ForegroundColor Red
  exit 1
}

function Invoke-Git {
  $out = & git -C $appRepo @args
  if ($LASTEXITCODE -ne 0) { Fail "git $($args -join ' ') failed" }
  $out
}

$running = Join-Path $appRepo '.claude\state\RUNNING'
if ((Test-Path $running) -and ((Get-Date) - (Get-Item $running).LastWriteTime).TotalHours -lt 3) {
  Fail "an AI session is working (.claude/state/RUNNING). Wait for it to end, or delete the file if it was cut off."
}

$branch = Invoke-Git rev-parse --abbrev-ref HEAD
if ($branch -ne 'staging') { Fail "bible-by-heart is on '$branch', not 'staging'." }

$dirty = Invoke-Git status --porcelain
if ($dirty) {
  Write-Host ($dirty -join "`n")
  Fail 'there are uncommitted changes (shown above).'
}

Invoke-Git fetch origin staging | Out-Null
$behind = Invoke-Git rev-list --count 'staging..origin/staging'
if ([int]$behind -gt 0) { Fail "GitHub has $behind commit(s) that are not here. Pull first." }

$ahead = @(Invoke-Git log --oneline 'origin/staging..staging')
if ($ahead.Count -eq 0) {
  Write-Host 'Nothing to push: GitHub already has this version.' -ForegroundColor Yellow
  exit 0
}
Write-Host "Commits to push ($($ahead.Count)):" -ForegroundColor Cyan
$ahead | ForEach-Object { Write-Host "  $_" }

if (-not $SkipChecks) {
  Write-Host 'Running native lint and unit tests...' -ForegroundColor Cyan
  Push-Location (Join-Path $appRepo 'native')
  try {
    & .\gradlew.bat lintDebug testDebugUnitTest --console=plain
    if ($LASTEXITCODE -ne 0) { Fail 'lint or tests failed (see above).' }
  } finally {
    Pop-Location
  }
}

if (-not $Yes) {
  $answer = Read-Host "Push $($ahead.Count) commit(s) to staging and release on the Play internal track? [y/N]"
  if ($answer -notmatch '^(y|yes)$') { Write-Host 'Not pushed.'; exit 0 }
}

& git -C $appRepo push origin staging
if ($LASTEXITCODE -ne 0) { Fail 'git push failed.' }

Write-Host 'Pushed. The build and upload take about 10 minutes:' -ForegroundColor Green
Write-Host '  https://github.com/CalmTed/bible-by-heart/actions/workflows/submitStagingToPlayMarket.yml'
Write-Host 'Then update the app from the Play Store (internal testing) on the phone.'
