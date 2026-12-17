<#
  The only way the AI commits. It takes no message: the commit message is the top task line
  of docs/PLAN.md, copied exactly. It never pushes.

  Steps:
    1. Refuse unless bible-by-heart is on `staging`.
    2. Read the top task line of docs/PLAN.md.
    3. Require today's entry at the bottom of docs/DIARY.md, at most 600 characters.
    4. Run the checks of every repo with changes (native Gradle, iOS on Windows and on the Mac
       when it answers, React Native, bbh-api, bbh-shared).
    5. Move diary entries older than 7 days to docs/diary-archive/week-of-<monday>.md.
    6. Delete the task line from docs/PLAN.md.
    7. Commit every repo with changes, with the task line as the message. Refuse secrets.

  -DryRun runs steps 1-4 and prints what would be committed, changing nothing.
#>
param([switch]$DryRun)

$ErrorActionPreference = 'Stop'
$utf8 = New-Object System.Text.UTF8Encoding($false)

$appRepo = Split-Path -Parent $PSScriptRoot
$codeRoot = Split-Path -Parent $appRepo
$repos = @(
  @{ Name = 'bible-by-heart'; Path = $appRepo },
  @{ Name = 'bbh-api'; Path = (Join-Path $codeRoot 'bbh-api') },
  @{ Name = 'bbh-shared'; Path = (Join-Path $codeRoot 'bbh-shared') }
)
$planPath = Join-Path $appRepo 'docs\PLAN.md'
$diaryPath = Join-Path $appRepo 'docs\DIARY.md'
$archiveDir = Join-Path $appRepo 'docs\diary-archive'
$secretPattern = '(^|/)\.env|\.staging\.env$|\.production\.env$|\.jks$|\.keystore$|\.p8$|\.p12$|service-account.*\.json$|keystore\.properties$'

function Fail([string]$why) {
  Write-Host "COMMIT REFUSED: $why" -ForegroundColor Red
  exit 1
}

function Read-Text([string]$path) { [System.IO.File]::ReadAllText($path, $utf8) }
function Write-Text([string]$path, [string]$text) { [System.IO.File]::WriteAllText($path, $text, $utf8) }

function Get-ChangedFiles([string]$repoPath) {
  $out = & git -C $repoPath status --porcelain --untracked-files=all
  if ($LASTEXITCODE -ne 0) { Fail "git status failed in $repoPath" }
  @($out | Where-Object { $_ } | ForEach-Object { $_.Substring(3).Trim('"') })
}

function Invoke-Check([string]$dir, [string]$label, [scriptblock]$command) {
  Write-Host "--- check: $label" -ForegroundColor Cyan
  Push-Location $dir
  try {
    & $command
    if ($LASTEXITCODE -ne 0) { Fail "$label failed" }
  } finally { Pop-Location }
}

# 1. Branch
$branch = (& git -C $appRepo branch --show-current).Trim()
if ($branch -ne 'staging') { Fail "bible-by-heart is on '$branch'; commits happen only on 'staging'" }

# 2. Top task
$planLines = (Read-Text $planPath) -split "`n"
$separator = [Array]::IndexOf(($planLines | ForEach-Object { $_.TrimEnd("`r") }), '---')
if ($separator -lt 0) { Fail 'docs/PLAN.md has no --- separator' }
$taskIndex = -1
for ($i = $separator + 1; $i -lt $planLines.Length; $i++) {
  if ($planLines[$i].StartsWith('- ')) { $taskIndex = $i; break }
}
if ($taskIndex -lt 0) { Fail 'docs/PLAN.md has no task left' }
$message = $planLines[$taskIndex].TrimEnd("`r").Substring(2).Trim()
if (-not $message) { Fail 'the top task line is empty' }
if ($message.StartsWith('STOP')) { Fail 'the queue is stopped: only Fedir removes a STOP line' }
Write-Host "Task: $message"

# 3. Diary entry of today
$diary = Read-Text $diaryPath
$entries = [regex]::Matches($diary, '(?m)^### (\d{4}-\d{2}-\d{2}) \d{2}:\d{2}\r?\n([\s\S]*?)(?=^### |\z)')
if ($entries.Count -eq 0) { Fail 'docs/DIARY.md has no entry' }
$last = $entries[$entries.Count - 1]
$today = (Get-Date).ToString('yyyy-MM-dd')
if ($last.Groups[1].Value -ne $today) { Fail "the last diary entry is not dated today ($today)" }
$bodyLength = $last.Groups[2].Value.Trim().Length
if ($bodyLength -gt 600) { Fail "the last diary entry is $bodyLength characters; the limit is 600" }

# 4. Checks
$changed = @{}
foreach ($repo in $repos) {
  if (Test-Path $repo.Path) { $changed[$repo.Name] = Get-ChangedFiles $repo.Path } else { $changed[$repo.Name] = @() }
}
$appFiles = $changed['bible-by-heart']
$nativeChanged = @($appFiles | Where-Object { $_ -like 'native/*' }).Count -gt 0
$rnChanged = @($appFiles | Where-Object { $_ -notmatch '^(native|ios|fixtures|docs|scripts|\.claude)/' }).Count -gt 0
$iosChanged = @($appFiles | Where-Object { $_ -match '^(ios|fixtures)/' }).Count -gt 0

if ($nativeChanged -and (Test-Path (Join-Path $appRepo 'native\gradlew.bat'))) {
  # The JDK and the Android SDK are portable installs that the system PATH does not point to.
  if (-not $env:JAVA_HOME) { $env:JAVA_HOME = Join-Path $env:LOCALAPPDATA 'Java\jdk-21' }
  if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
  Invoke-Check (Join-Path $appRepo 'native') 'native: gradlew lintDebug testDebugUnitTest' { .\gradlew.bat lintDebug testDebugUnitTest }
}
$stringsChanged = @($appFiles | Where-Object { $_ -match '^(native/app/src/main/res/values|ios/App/BibleByHeart/\w+\.lproj/|scripts/iosStrings)' }).Count -gt 0
if ($stringsChanged) {
  Invoke-Check $appRepo 'ios: strings written from Android''s (node --test scripts/iosStrings.test.mjs)' { node --test scripts/iosStrings.test.mjs }
}
$scriptsChanged = @($appFiles | Where-Object { $_ -match '^scripts/\w+\.(test\.)?mjs$' }).Count -gt 0
if ($scriptsChanged) {
  Invoke-Check $appRepo 'scripts: node --test scripts/*.test.mjs' { node --test (Get-ChildItem scripts -Filter *.test.mjs | ForEach-Object { $_.FullName }) }
}
if ($iosChanged) {
  # ios/Core builds on Windows with Swift for Windows; the whole app only on the Mac. A missing
  # toolchain or a Mac that does not answer skips that check loudly, so the code
  # stays uncompiled until the check runs.
  $corePackage = Join-Path $appRepo 'ios\Core\Package.swift'
  $swift = Get-Command swift -ErrorAction SilentlyContinue
  if (-not $swift) {
    $swift = Get-ChildItem (Join-Path $env:LOCALAPPDATA 'Programs\Swift\Toolchains') -Filter swift.exe -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1
  }
  if (-not (Test-Path $corePackage)) {
    Write-Host 'ios/Core has no Package.swift yet: no Windows Swift tests.' -ForegroundColor Yellow
  } elseif ($swift) {
    $swiftExe = if ($swift.Source) { $swift.Source } else { $swift.FullName }
    Invoke-Check (Join-Path $appRepo 'ios\Core') 'ios/Core: swift test (Windows)' { & $swiftExe test }
  } else {
    Write-Host 'SWIFT FOR WINDOWS IS NOT INSTALLED: ios/Core was not built or tested here.' -ForegroundColor Yellow
  }
  $macScript = Join-Path $PSScriptRoot 'mac.ps1'
  & powershell -ExecutionPolicy Bypass -File $macScript ping
  if ($LASTEXITCODE -eq 0) {
    Invoke-Check $appRepo 'ios: mac.ps1 test' { & powershell -ExecutionPolicy Bypass -File $macScript test }
  } else {
    Write-Host 'THE MAC DOES NOT ANSWER: the iPhone app was not built or tested on it.' -ForegroundColor Yellow
  }
}
if ($rnChanged) {
  Invoke-Check $appRepo 'react native: npm run lint' { npm run lint }
  Invoke-Check $appRepo 'react native: npm test' { npm test }
}
if ($changed['bbh-api'].Count -gt 0) {
  $api = ($repos | Where-Object { $_.Name -eq 'bbh-api' }).Path
  Invoke-Check $api 'bbh-api: npm run lint' { npm run lint }
  Invoke-Check $api 'bbh-api: npm test' { npm test }
}
if ($changed['bbh-shared'].Count -gt 0) {
  $shared = ($repos | Where-Object { $_.Name -eq 'bbh-shared' }).Path
  Invoke-Check $shared 'bbh-shared: npm run lint' { npm run lint }
  Invoke-Check $shared 'bbh-shared: npm test' { npm test }
}

foreach ($repo in $repos) {
  $bad = @($changed[$repo.Name] | Where-Object { $_ -match $secretPattern })
  if ($bad.Count -gt 0) { Fail "$($repo.Name) has changes that look like secrets: $($bad -join ', ')" }
}

if ($DryRun) {
  foreach ($repo in $repos) {
    Write-Host "$($repo.Name): $($changed[$repo.Name].Count) changed file(s)"
  }
  Write-Host 'Dry run: nothing changed.' -ForegroundColor Yellow
  exit 0
}

# 5. Diary archive
$cutoff = (Get-Date).Date.AddDays(-7)
$keep = New-Object System.Text.StringBuilder
$archived = 0
$headerEnd = $entries[0].Index
[void]$keep.Append($diary.Substring(0, $headerEnd))
foreach ($entry in $entries) {
  $date = [datetime]::ParseExact($entry.Groups[1].Value, 'yyyy-MM-dd', $null)
  if ($date -lt $cutoff) {
    $offset = (([int]$date.DayOfWeek) + 6) % 7
    $monday = $date.AddDays(-$offset).ToString('yyyy-MM-dd')
    $archivePath = Join-Path $archiveDir "week-of-$monday.md"
    if (-not (Test-Path $archivePath)) { Write-Text $archivePath "# Diary, week of $monday`n`n" }
    $text = $entry.Value.TrimEnd() + "`n`n"
    [System.IO.File]::AppendAllText($archivePath, $text, $utf8)
    $archived++
  } else {
    [void]$keep.Append($entry.Value)
  }
}
if ($archived -gt 0) {
  Write-Text $diaryPath $keep.ToString()
  Write-Host "Archived $archived diary entr$(if ($archived -eq 1) { 'y' } else { 'ies' })."
}

# 6. Delete the task
$remaining = New-Object System.Collections.Generic.List[string]
for ($i = 0; $i -lt $planLines.Length; $i++) { if ($i -ne $taskIndex) { $remaining.Add($planLines[$i]) } }
Write-Text $planPath ($remaining -join "`n")

# 7. Commit
$messageFile = [System.IO.Path]::GetTempFileName()
Write-Text $messageFile $message
try {
  foreach ($repo in $repos) {
    if (-not (Test-Path $repo.Path)) { continue }
    if ((Get-ChangedFiles $repo.Path).Count -eq 0) { continue }
    & git -C $repo.Path add -A
    if ($LASTEXITCODE -ne 0) { Fail "git add failed in $($repo.Name)" }
    $staged = @(& git -C $repo.Path diff --cached --name-only | Where-Object { $_ -match $secretPattern })
    if ($staged.Count -gt 0) {
      & git -C $repo.Path reset -q
      Fail "$($repo.Name) would commit files that look like secrets: $($staged -join ', ')"
    }
    & git -C $repo.Path commit -q -F $messageFile
    if ($LASTEXITCODE -ne 0) { Fail "git commit failed in $($repo.Name)" }
    $sha = (& git -C $repo.Path rev-parse --short HEAD).Trim()
    Write-Host "Committed $($repo.Name) $sha" -ForegroundColor Green
  }
} finally {
  Remove-Item $messageFile -ErrorAction SilentlyContinue
}
Write-Host 'Done. Nothing was pushed.'
