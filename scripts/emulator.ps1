<#
  Drives the headless emulator for visual checks. Everything stays inside the emulated phone:
  input goes through `adb shell input`, screenshots through `screencap` on the device.

  Usage: powershell -ExecutionPolicy Bypass -File scripts/emulator.ps1 <command> [arguments]

    start                      Boot the `bbh` emulator headless on the host GPU, unless one is
                               running; wait for boot.
    stop                       Shut the emulator down.
    install                    Build the debug APK and install it.
    launch                     Restart the app and print the launch time reported by the system.
    run                        start, install, launch.
    size                       Print the screen size in pixels (tap coordinates use it).
    tap <x> <y>                Tap at a pixel position.
    swipe <x1> <y1> <x2> <y2> [ms]
                               Swipe between two positions, 300 ms unless given.
    type <text>                Type text into the focused field (ASCII only: `adb input` limit).
    key <name>                 Press a key: BACK, HOME, ENTER, DEL, TAB, or any KEYCODE_ name.
    shot <name>                Save a screenshot to native/build/screenshots/<name>.png.
    devicetest [class]         Build and install the debug app and its device tests
                               (native/app/src/androidTest), run them on the emulator and
                               print JUnit's report; exit code 1 unless every test passed.
                               Given a class's full name, runs only that class, also one whose
                               name does not end in Test (data.LongUseSimulation).
    fixtures                   Run backup.BackupFixtures of the device tests and copy the backup
                               it writes to fixtures/backup-android.db, which the iPhone app's
                               tests restore.
    seed <months> [translation] [percent]
                               Replace the debug app's data on the emulator with sample use:
                               suggested passages and their history over the last <months>
                               months up to now, their text from bbh-api (online), in any shipped
                               translation but the ESV (ukr-turk unless given), training on
                               <percent> of the days (80 unless given).
                               Written by data.SampleSeed of the device tests, so no release
                               build carries it. Then restarts the app.
    bench [runs]               Build and install the release-like `benchmark` build. Swipe up,
                               down, left and right in the Settings app as the reference, then
                               cold-start the app 10 times unless given (after one uncounted
                               warm-up) and make the same gestures in it. Prints the cold start
                               against its budget and the app's janky (dropped) frames against
                               the reference's share; exit code 2 when the cold start is over
                               budget or the app's share is over 8 points larger. The emulator
                               must be running. The benchmark build has the store's package id,
                               so it is installed beside the debug build.

    pair                       Two phones syncing against bbh-api on this PC: build bbh-api and
                               start it on port 3901 with databases and keys of its own, kept in
                               native/build/local-api across restarts (no env file read, sign-in
                               codes written to its log; delete the folder to begin empty), boot a
                               second emulator beside the first (AVD `bbh2`,
                               made once like `bbh`; emulator-5556), install a debug build that talks to it
                               on both, and open the app on both.
    code                       Print the last sign-in code the local server wrote to its log.
    unpair                     Stop the local server and the second emulator. The first keeps the
                               local build until the next install.

  Every command acts on the first emulator (emulator-5554); with $env:BBH_PHONE = '2' it acts on
  the second one that `pair` starts.

  Text with double quotes loses them when it passes through `powershell -File` from another
  PowerShell; call the script in-process instead: & .\scripts\emulator.ps1 type 'say "amen"'
#>
param(
  [Parameter(Position = 0, Mandatory = $true)][string]$Command,
  [Parameter(Position = 1, ValueFromRemainingArguments = $true)][string[]]$Arguments = @()
)

$ErrorActionPreference = 'Stop'

$appRepo = Split-Path -Parent $PSScriptRoot
$nativeDir = Join-Path $appRepo 'native'
$buildDir = Join-Path $nativeDir 'build'
$screenshotDir = Join-Path $buildDir 'screenshots'
$avdName = 'bbh'
$bootTimeoutSeconds = 180
# The host GPU draws frames at a phone's pace; a software renderer drops frames on its own.
$gpuMode = 'host'
$coldStartBudgetMs = 500
$referencePackage = 'com.android.settings'
$frameRounds = 10
# How much larger the app's share of janky frames may be than the reference's. The Settings
# app measured against itself this way differs by a few points from run to run, now and then by
# 7, so a smaller margin fails on noise alone.
$jankyShareTolerance = 0.08

if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = Join-Path $env:LOCALAPPDATA 'Java\jdk-21' }
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
$emulator = Join-Path $env:ANDROID_HOME 'emulator\emulator.exe'

function Fail([string]$why) {
  Write-Host "EMULATOR: $why" -ForegroundColor Red
  exit 1
}

function Invoke-Adb {
  $output = & $adb @args
  if ($LASTEXITCODE -ne 0) { Fail "adb $($args -join ' ') failed: $output" }
  $output
}

# Runs a command in the device shell. adb joins its arguments into one shell line, so the
# caller passes that line already quoted for the device shell.
function Invoke-DeviceShell([string]$line) {
  # Windows command-line parsing drops bare double quotes; escape them for the adb process.
  Invoke-Adb shell ($line -replace '"', '\"')
}

# Wraps a value in single quotes for the device shell, where nothing inside is special.
function ConvertTo-DeviceQuoted([string]$value) {
  "'" + ($value -replace "'", "'\''") + "'"
}

# The package id of a build type: debug builds carry the suffix that keeps them beside the
# store build.
function Get-ApplicationId([string]$buildType = 'debug') {
  $gradle = [System.IO.File]::ReadAllText((Join-Path $nativeDir 'app\build.gradle.kts'))
  $match = [regex]::Match($gradle, 'applicationId\s*=\s*"([^"]+)"')
  if (-not $match.Success) { Fail 'applicationId not found in native/app/build.gradle.kts' }
  if ($buildType -ne 'debug') { return $match.Groups[1].Value }
  $suffix = [regex]::Match($gradle, 'applicationIdSuffix\s*=\s*"([^"]+)"')
  if (-not $suffix.Success) { Fail 'applicationIdSuffix not found in native/app/build.gradle.kts' }
  $match.Groups[1].Value + $suffix.Groups[1].Value
}

# The emulator a command acts on: the first, or the second that `pair` starts.
function Get-EmulatorPort {
  if ($env:BBH_PHONE -eq '2') { return 5556 }
  if ($env:BBH_PHONE -and $env:BBH_PHONE -ne '1') { Fail "BBH_PHONE is 1 or 2, not $($env:BBH_PHONE)" }
  5554
}

# Also points every later adb call at that emulator: a phone on wireless debugging, or the
# other emulator, may be connected too, and nothing here is meant for them.
function Test-Running {
  $serial = "emulator-$(Get-EmulatorPort)"
  $env:ANDROID_SERIAL = $serial
  $devices = & $adb devices
  @($devices | Where-Object { $_ -match "^$serial\s+device$" }).Count -gt 0
}

function Assert-Running {
  if (-not (Test-Running)) { Fail 'no emulator is running; start it first' }
}

function Assert-Integers([string[]]$values, [int]$count, [string]$usage) {
  if ($values.Count -lt $count) { Fail "usage: $usage" }
  foreach ($value in $values) { if ($value -notmatch '^\d+$') { Fail "not a whole number: $value; usage: $usage" } }
}

# The second phone's AVD, made once like the first: the same system image and device.
function Get-SecondAvd {
  $name = "${avdName}2"
  if (@(& $emulator -list-avds) -contains $name) { return $name }
  $config = Join-Path $env:USERPROFILE ".android\avd\$avdName.avd\config.ini"
  if (-not (Test-Path $config)) { Fail "no AVD $avdName to copy at $config" }
  $settings = @{}
  foreach ($line in Get-Content $config) {
    $pair = $line -split '=', 2
    if ($pair.Count -eq 2) { $settings[$pair[0].Trim()] = $pair[1].Trim() }
  }
  $image = ($settings['image.sysdir.1'].TrimEnd('\', '/') -replace '[\\/]', ';')
  $avdManager = Join-Path $env:ANDROID_HOME 'cmdline-tools\latest\bin\avdmanager.bat'
  'no' | & $avdManager -s create avd -n $name -k $image -d $settings['hw.device.name'] | Out-Host
  if ($LASTEXITCODE -ne 0) { Fail "could not make the AVD $name" }
  Write-Host "Made the AVD $name."
  $name
}

function Start-Emulator {
  if (Test-Running) { Write-Host 'Emulator already running.'; return }
  New-Item -ItemType Directory -Force $buildDir | Out-Null
  $port = Get-EmulatorPort
  $log = Join-Path $buildDir "emulator-$port.log"
  $avd = $avdName
  # One AVD runs twice only with both read-only, so the second phone is an AVD of its own.
  if ($port -ne 5554) { $avd = Get-SecondAvd }
  $emulatorArguments = @('-avd', $avd, '-port', $port, '-no-window', '-no-audio', '-no-boot-anim', '-gpu', $gpuMode)
  Start-Process -FilePath $emulator -WindowStyle Hidden -RedirectStandardOutput $log `
    -RedirectStandardError (Join-Path $buildDir "emulator-$port-error.log") `
    -ArgumentList $emulatorArguments | Out-Null
  Write-Host 'Booting the emulator...'
  $watch = [System.Diagnostics.Stopwatch]::StartNew()
  while ($watch.Elapsed.TotalSeconds -lt $bootTimeoutSeconds) {
    if (Test-Running) {
      $booted = (& $adb shell getprop sys.boot_completed 2>$null | Out-String).Trim()
      if ($booted -eq '1') {
        Write-Host ("Booted in {0:N0} s." -f $watch.Elapsed.TotalSeconds)
        return
      }
    }
    Start-Sleep -Seconds 2
  }
  Fail "the emulator did not boot in $bootTimeoutSeconds s; see $log"
}

function Stop-Emulator {
  if (-not (Test-Running)) { Write-Host 'No emulator running.'; return }
  Invoke-Adb emu kill | Out-Null
  Write-Host 'Emulator stopped.'
}

# Builds one build type (debug or benchmark) and installs it over the earlier build of that type.
function Install-App([string]$buildType = 'debug', [string[]]$gradleArguments = @()) {
  Assert-Running
  $task = 'assemble' + $buildType.Substring(0, 1).ToUpperInvariant() + $buildType.Substring(1)
  Push-Location $nativeDir
  try {
    & .\gradlew.bat -q $task @gradleArguments | Out-Host
    if ($LASTEXITCODE -ne 0) { Fail "$task failed" }
  } finally { Pop-Location }
  Invoke-Adb install -r (Join-Path $nativeDir "app\build\outputs\apk\$buildType\app-$buildType.apk") | Out-Null
  Write-Host "Installed the $buildType build."
}

# The activity the launcher opens for a package, as package/activity.
function Get-LaunchComponent([string]$package) {
  $component = @(Invoke-DeviceShell "cmd package resolve-activity --brief -c android.intent.category.LAUNCHER $package" |
    Where-Object { $_ -match '/' }) | Select-Object -Last 1
  if (-not $component) { Fail "$package is not installed; install it first" }
  $component.Trim()
}

# Stops the app and starts it again from nothing; returns the launch time in ms that the
# system reports (process start to the first frame drawn).
function Measure-ColdStart([string]$id) {
  $component = Get-LaunchComponent $id
  Invoke-DeviceShell "am force-stop $id" | Out-Null
  # Started as the launcher starts it, so a later launcher start brings this task back instead
  # of stacking a second copy of the app on it.
  $result = Invoke-DeviceShell "am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $component"
  if ($result -match '^Error') { Fail ($result -join "`n") }
  $state = @($result | Where-Object { $_ -match '^LaunchState:' })
  if ($state.Count -gt 0 -and $state[0] -notmatch 'COLD') { Fail "not a cold start: $($state[0])" }
  $total = @($result | Where-Object { $_ -match '^TotalTime:\s*(\d+)' })
  if ($total.Count -eq 0) { Fail "no launch time reported: $($result -join ' ')" }
  [int]($total[0] -replace '\D', '')
}

function Start-App {
  Assert-Running
  $id = Get-ApplicationId
  $ms = Measure-ColdStart $id
  Write-Host "Launched $id. TotalTime: $ms"
}

function Get-ScreenSize {
  $lines = @(Invoke-DeviceShell 'wm size' | Where-Object { $_ -match '(\d+)x(\d+)' })
  if ($lines.Count -eq 0) { Fail 'screen size not reported' }
  $match = [regex]::Match($lines[-1], '(\d+)x(\d+)')
  @{ Width = [int]$match.Groups[1].Value; Height = [int]$match.Groups[2].Value }
}

function Get-Median([int[]]$values) {
  $sorted = @($values | Sort-Object)
  $middle = [math]::Floor($sorted.Count / 2)
  if ($sorted.Count % 2 -eq 1) { return $sorted[$middle] }
  [int][math]::Round(($sorted[$middle - 1] + $sorted[$middle]) / 2)
}

function Format-Verdict([bool]$withinBudget) {
  if ($withinBudget) { 'OK' } else { 'OVER' }
}

# Resets the frame statistics of a package whose screen is in front, swipes up, down, left and
# right, and returns the frames drawn during those gestures and how many of them were janky
# (missed their display deadline, so the user saw a dropped frame).
function Measure-GestureFrames([string]$package) {
  Invoke-DeviceShell "dumpsys gfxinfo $package reset" | Out-Null
  $screen = Get-ScreenSize
  $x = [int]($screen.Width / 2); $y = [int]($screen.Height / 2)
  $top = [int]($screen.Height / 4); $bottom = [int]($screen.Height * 3 / 4)
  $left = [int]($screen.Width / 5); $right = [int]($screen.Width * 4 / 5)
  foreach ($gesture in @("$x $bottom $x $top", "$x $top $x $bottom", "$right $y $left $y", "$left $y $right $y")) {
    Invoke-DeviceShell "input swipe $gesture 300" | Out-Null
    Start-Sleep -Milliseconds 500
  }
  $stats = (Invoke-DeviceShell "dumpsys gfxinfo $package") -join "`n"

  $frames = [regex]::Match($stats, 'Total frames rendered:\s*(\d+)')
  $janky = [regex]::Match($stats, '(?m)^Janky frames:\s*(\d+)')
  if (-not $frames.Success -or -not $janky.Success) { Fail "frame statistics of $package not reported by dumpsys gfxinfo" }
  @{ Total = [int]$frames.Groups[1].Value; Janky = [int]$janky.Groups[1].Value }
}

function Format-Frames($frames) {
  "{0} drawn, {1} janky ({2:P1})" -f $frames.Total, $frames.Janky, ($frames.Janky / $frames.Total)
}

function Invoke-Benchmark([int]$runs) {
  Assert-Running
  Install-App 'benchmark'
  $id = Get-ApplicationId 'benchmark'

  # The first start after an install also verifies and compiles the code, so it is not counted.
  Measure-ColdStart $id | Out-Null
  $times = @()
  for ($i = 0; $i -lt $runs; $i++) {
    Start-Sleep -Seconds 1
    $times += Measure-ColdStart $id
  }
  $median = Get-Median $times
  $startOk = $median -le $coldStartBudgetMs
  Write-Host ("Cold start, {0} runs: median {1} ms, min {2}, max {3}. Budget {4} ms: {5}" -f `
      $runs, $median, ($times | Measure-Object -Minimum).Minimum, ($times | Measure-Object -Maximum).Maximum,
      $coldStartBudgetMs, (Format-Verdict $startOk))
  Write-Host "  runs: $($times -join ' ')"

  # The Settings app is a polished system app: the share of frames it drops under the same
  # gestures is what this emulator on this machine can do, and the app is held to that. The
  # load on the machine drifts, so the two take turns over several rounds, each going first in
  # every other round, and their frames are summed.
  $reference = @{ Total = 0; Janky = 0 }
  $frames = @{ Total = 0; Janky = 0 }
  $turns = @(@((Get-LaunchComponent $referencePackage), $referencePackage, $reference),
    @((Get-LaunchComponent $id), $id, $frames))
  for ($round = 0; $round -lt $frameRounds; $round++) {
    [array]::Reverse($turns)
    foreach ($turn in $turns) {
      Invoke-DeviceShell "am start -W -n $($turn[0])" | Out-Null
      Start-Sleep -Seconds 1
      $measured = Measure-GestureFrames $turn[1]
      $turn[2].Total += $measured.Total
      $turn[2].Janky += $measured.Janky
    }
  }
  Invoke-DeviceShell "am force-stop $referencePackage" | Out-Null
  if ($reference.Total -eq 0) { Fail 'the Settings app drew no frames during the gestures; no reference' }

  Write-Host "Settings app under the same gestures, $frameRounds rounds (reference): $(Format-Frames $reference)"
  if ($frames.Total -eq 0) {
    Write-Host 'Frames during gestures: none drawn (nothing on screen reacts to them).'
    return $startOk
  }
  # Compared as shares, since the two screens draw different numbers of frames.
  $framesOk = $frames.Janky / $frames.Total -le $reference.Janky / $reference.Total + $jankyShareTolerance
  Write-Host ("Frames during gestures: {0}. Within {1:P0} of the reference: {2}" -f `
      (Format-Frames $frames), $jankyShareTolerance, (Format-Verdict $framesOk))
  $startOk -and $framesOk
}

# Device tests need the phone's own sqlite and Android classes, so they run on the emulator
# through the app's DeviceTestRunner instead of on the JVM.
# Builds and installs the debug app and its device tests, then runs the runner with the
# arguments given as name, value pairs (-e name value); prints and returns JUnit's report.
function Invoke-DeviceRunner([string[]]$runnerArguments = @()) {
  Assert-Running
  Push-Location $nativeDir
  try {
    & .\gradlew.bat -q assembleDebug assembleDebugAndroidTest | Out-Host
    if ($LASTEXITCODE -ne 0) { Fail 'building the device tests failed' }
  } finally { Pop-Location }
  $apkDir = Join-Path $nativeDir 'app\build\outputs\apk'
  Invoke-Adb install -r (Join-Path $apkDir 'debug\app-debug.apk') | Out-Null
  Invoke-Adb install -r (Join-Path $apkDir 'androidTest\debug\app-debug-androidTest.apk') | Out-Null
  # The reminder's device test reads the notification the app posts.
  if ([int](@(Invoke-DeviceShell 'getprop ro.build.version.sdk')[0]) -ge 33) {
    Invoke-DeviceShell "pm grant $(Get-ApplicationId) android.permission.POST_NOTIFICATIONS" | Out-Null
  }
  $extras = ''
  for ($i = 0; $i + 1 -lt $runnerArguments.Count; $i += 2) {
    $extras += " -e $($runnerArguments[$i]) $(ConvertTo-DeviceQuoted $runnerArguments[$i + 1])"
  }
  $report = @(Invoke-DeviceShell "am instrument -w$extras $(Get-ApplicationId).test/com.calmted.biblebyheart.DeviceTestRunner")
  $report | Out-Host
  $report
}

function Test-ReportPassed([string[]]$report) {
  [bool]($report | Where-Object { $_ -match '^OK \(\d+ tests?\)' })
}

function Invoke-DeviceTests([string[]]$values) {
  $runnerArguments = @()
  if ($values.Count -ge 1) {
    if ($values[0] -notmatch '^[\w.]+$') { Fail 'usage: devicetest [class], a full class name' }
    $runnerArguments = @('class', $values[0])
  }
  $report = Invoke-DeviceRunner $runnerArguments
  if (-not (Test-ReportPassed $report)) { Fail 'device tests failed' }
}

function Invoke-Seed([string[]]$values) {
  Assert-Integers @($values | Select-Object -First 1) 1 'seed <months> [translation] [percent]'
  $runnerArguments = @('class', 'com.calmted.biblebyheart.data.SampleSeed', 'months', $values[0])
  if ($values.Count -ge 2) {
    if ($values[1] -notmatch '^[a-z-]+$') { Fail 'usage: seed <months> [translation], a translation id' }
    $runnerArguments += @('translation', $values[1])
  }
  if ($values.Count -ge 3) {
    Assert-Integers @($values[2]) 1 'seed <months> [translation] [percent]'
    $runnerArguments += @('percent', $values[2])
  }
  $report = Invoke-DeviceRunner $runnerArguments
  if (-not (Test-ReportPassed $report)) { Fail 'seeding failed' }
  Start-App
}

# Writes the Android app's backup of the shared sample and copies it into the repo's fixtures/.
function Update-Fixtures {
  $report = Invoke-DeviceRunner @('class', 'com.calmted.biblebyheart.backup.BackupFixtures')
  if (-not (Test-ReportPassed $report)) { Fail 'writing the fixtures failed' }
  $name = 'backup-android.db'
  $devicePath = "/data/local/tmp/$name"
  # Only the app reads its cache; run-as reads it, and the device shell writes the copy adb pulls.
  Invoke-DeviceShell "run-as $(Get-ApplicationId) cat cache/fixtures/$name > $devicePath" | Out-Null
  $target = Join-Path $appRepo "fixtures\$name"
  Invoke-Adb pull $devicePath $target | Out-Null
  Invoke-DeviceShell "rm $devicePath" | Out-Null
  Write-Host "Saved $target"
}

$localApiPort = 3901
$localApiDir = Join-Path $buildDir 'local-api'
$localApiLog = Join-Path $localApiDir 'server.log'
$localApiPidFile = Join-Path $localApiDir 'server.pid'
$apiRepo = Join-Path (Split-Path -Parent $appRepo) 'bbh-api'

function Test-LocalApi {
  try {
    (Invoke-WebRequest -UseBasicParsing -TimeoutSec 2 "http://localhost:$localApiPort/api/healthcheck").StatusCode -eq 200
  } catch { $false }
}

# A fresh hex key of 32 random bytes, for this local server alone; never printed.
function New-LocalKey {
  $bytes = New-Object byte[] 32
  [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
  -join ($bytes | ForEach-Object { $_.ToString('x2') })
}

# The local server's signing keys, made once and kept beside its databases (in the build folder,
# which git ignores), so a restarted server keeps both phones signed in.
function Get-LocalKeys {
  $file = Join-Path $localApiDir 'keys.json'
  if (Test-Path $file) { return Get-Content -Raw $file | ConvertFrom-Json }
  $keys = [pscustomobject]@{ jwt = (New-LocalKey); refresh = (New-LocalKey); emailConfirmation = (New-LocalKey) }
  $keys | ConvertTo-Json | Set-Content -Path $file
  $keys
}

# bbh-api built from its working tree and started in its own folder, so it reads no env file of
# the repo (dotenv looks in the working directory) and keeps its databases apart. It has no mail
# account: sign-in codes go to its log. Left running when it already answers.
function Start-LocalApi {
  if (Test-LocalApi) { Write-Host "Local bbh-api already answers on port $localApiPort."; return }
  Push-Location $apiRepo
  try {
    & npm run --silent build | Out-Null
    if ($LASTEXITCODE -ne 0) { Fail 'bbh-api did not build' }
  } finally { Pop-Location }
  New-Item -ItemType Directory -Force $localApiDir | Out-Null
  $keys = Get-LocalKeys
  $settings = @{
    PORT = "$localApiPort"
    DB_FILENAME = (Join-Path $localApiDir 'bbh.db')
    SYNC_DB_FILENAME = (Join-Path $localApiDir 'sync.db')
    JWT_SECRET_KEY = $keys.jwt
    JWT_REFRESH_KEY = $keys.refresh
    EMAIL_CONFIRMATION_KEY = $keys.emailConfirmation
    SIGN_IN_CODES_IN_LOG = 'true'
  }
  # The child takes this shell's environment; the keys leave it again once the server runs.
  foreach ($name in $settings.Keys) { Set-Item "env:$name" $settings[$name] }
  try {
    $server = Start-Process -FilePath 'node' -ArgumentList @((Join-Path $apiRepo 'dist\app.js')) `
      -WorkingDirectory $localApiDir -WindowStyle Hidden -PassThru `
      -RedirectStandardOutput $localApiLog -RedirectStandardError (Join-Path $localApiDir 'server-error.log')
  } finally {
    foreach ($name in $settings.Keys) { Remove-Item "env:$name" -ErrorAction SilentlyContinue }
  }
  Set-Content -Path $localApiPidFile -Value $server.Id
  $watch = [System.Diagnostics.Stopwatch]::StartNew()
  while (-not (Test-LocalApi)) {
    if ($server.HasExited -or $watch.Elapsed.TotalSeconds -gt 30) { Fail "local bbh-api did not start; see $localApiLog" }
    Start-Sleep -Milliseconds 500
  }
  Write-Host "Local bbh-api answers on port $localApiPort; its log: $localApiLog"
}

function Stop-LocalApi {
  if (-not (Test-Path $localApiPidFile)) { Write-Host 'No local bbh-api started here.'; return }
  $id = [int](Get-Content $localApiPidFile)
  $process = Get-Process -Id $id -ErrorAction SilentlyContinue
  if ($process -and $process.ProcessName -eq 'node') { Stop-Process -Id $id; Write-Host 'Local bbh-api stopped.' }
  Remove-Item $localApiPidFile
}

# Both emulators running the local build, each with the PC's port as its own localhost.
function Start-Pair {
  Start-LocalApi
  foreach ($phone in '1', '2') {
    $env:BBH_PHONE = $phone
    Start-Emulator
    Install-App 'debug' @('-Pbbh.debugServer=local')
    Invoke-Adb reverse "tcp:$localApiPort" "tcp:$localApiPort" | Out-Null
    $id = Get-ApplicationId
    Invoke-DeviceShell "am force-stop $id" | Out-Null
    Invoke-DeviceShell "am start -n $(Get-LaunchComponent $id)" | Out-Null
  }
  $env:BBH_PHONE = $null
  Write-Host "Two phones: emulator-5554 and emulator-5556 (`$env:BBH_PHONE = '2'). Sign-in codes: code"
}

function Stop-Pair {
  Stop-LocalApi
  $env:BBH_PHONE = '2'
  Stop-Emulator
  $env:BBH_PHONE = $null
}

function Show-LocalCode {
  if (-not (Test-Path $localApiLog)) { Fail 'no local bbh-api log; run pair first' }
  $lines = @(Get-Content $localApiLog | Where-Object { $_ -match 'Sign-in code, not emailed: (\d{6})' })
  if ($lines.Count -eq 0) { Fail 'no sign-in code asked for yet' }
  [regex]::Match($lines[-1], 'not emailed: (\d{6})').Groups[1].Value
}

function Save-Screenshot([string]$name) {
  Assert-Running
  if ($name -notmatch '^[\w.-]+$') { Fail 'usage: shot <name>, letters, digits, dot, dash, underscore' }
  New-Item -ItemType Directory -Force $screenshotDir | Out-Null
  $devicePath = '/data/local/tmp/bbh-shot.png'
  $target = Join-Path $screenshotDir "$name.png"
  Invoke-DeviceShell "screencap -p $devicePath" | Out-Null
  Invoke-Adb pull $devicePath $target | Out-Null
  Invoke-DeviceShell "rm $devicePath" | Out-Null
  Write-Host "Saved $target"
}

switch ($Command) {
  'start' { Start-Emulator }
  'stop' { Stop-Emulator }
  'install' { Install-App }
  'launch' { Start-App }
  'run' { Start-Emulator; Install-App; Start-App }
  'size' { Assert-Running; Invoke-DeviceShell 'wm size' }
  'tap' {
    Assert-Running
    Assert-Integers $Arguments 2 'tap <x> <y>'
    Invoke-DeviceShell "input tap $($Arguments[0]) $($Arguments[1])" | Out-Null
  }
  'swipe' {
    Assert-Running
    Assert-Integers $Arguments 4 'swipe <x1> <y1> <x2> <y2> [ms]'
    $ms = if ($Arguments.Count -ge 5) { $Arguments[4] } else { '300' }
    Invoke-DeviceShell "input swipe $($Arguments[0..3] -join ' ') $ms" | Out-Null
  }
  'type' {
    Assert-Running
    $text = $Arguments -join ' '
    if (-not $text) { Fail 'usage: type <text>' }
    if ($text -match '[^\x20-\x7E]') { Fail 'type accepts printable ASCII only (an adb input limit)' }
    # `input text` reads %s as a space; a literal space would end the argument on the device.
    Invoke-DeviceShell "input text $(ConvertTo-DeviceQuoted ($text -replace ' ', '%s'))" | Out-Null
  }
  'key' {
    Assert-Running
    if ($Arguments.Count -lt 1 -or $Arguments[0] -notmatch '^[A-Za-z0-9_]+$') { Fail 'usage: key <name>' }
    $name = $Arguments[0].ToUpperInvariant()
    if (-not $name.StartsWith('KEYCODE_')) { $name = "KEYCODE_$name" }
    Invoke-DeviceShell "input keyevent $name" | Out-Null
  }
  'shot' {
    if ($Arguments.Count -lt 1) { Fail 'usage: shot <name>' }
    Save-Screenshot $Arguments[0]
  }
  'devicetest' { Invoke-DeviceTests $Arguments }
  'seed' { Invoke-Seed $Arguments }
  'fixtures' { Update-Fixtures }
  'pair' { Start-Pair }
  'code' { Show-LocalCode }
  'unpair' { Stop-Pair }
  'bench' {
    $runs = 10
    if ($Arguments.Count -ge 1) {
      Assert-Integers $Arguments 1 'bench [runs]'
      $runs = [int]$Arguments[0]
      if ($runs -lt 1) { Fail 'usage: bench [runs], at least 1' }
    }
    if (-not (Invoke-Benchmark $runs)) { exit 2 }
  }
  default { Fail "unknown command '$Command'; see the top of scripts/emulator.ps1" }
}
