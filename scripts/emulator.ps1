<#
  Drives the headless emulator for visual checks. Everything stays inside the emulated phone:
  input goes through `adb shell input`, screenshots through `screencap` on the device.

  Usage: powershell -ExecutionPolicy Bypass -File scripts/emulator.ps1 <command> [arguments]

    start                      Boot the `bbh` emulator headless, unless one is running; wait for boot.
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
$apkPath = Join-Path $nativeDir 'app\build\outputs\apk\debug\app-debug.apk'
$avdName = 'bbh'
$bootTimeoutSeconds = 180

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

function Get-ApplicationId {
  $gradle = [System.IO.File]::ReadAllText((Join-Path $nativeDir 'app\build.gradle.kts'))
  $match = [regex]::Match($gradle, 'applicationId\s*=\s*"([^"]+)"')
  if (-not $match.Success) { Fail 'applicationId not found in native/app/build.gradle.kts' }
  $match.Groups[1].Value
}

function Test-Running {
  $devices = & $adb devices
  @($devices | Where-Object { $_ -match '^emulator-\d+\s+device$' }).Count -gt 0
}

function Assert-Running {
  if (-not (Test-Running)) { Fail 'no emulator is running; start it first' }
}

function Assert-Integers([string[]]$values, [int]$count, [string]$usage) {
  if ($values.Count -lt $count) { Fail "usage: $usage" }
  foreach ($value in $values) { if ($value -notmatch '^\d+$') { Fail "not a whole number: $value; usage: $usage" } }
}

function Start-Emulator {
  if (Test-Running) { Write-Host 'Emulator already running.'; return }
  New-Item -ItemType Directory -Force $buildDir | Out-Null
  $log = Join-Path $buildDir 'emulator.log'
  Start-Process -FilePath $emulator -WindowStyle Hidden -RedirectStandardOutput $log `
    -RedirectStandardError (Join-Path $buildDir 'emulator-error.log') `
    -ArgumentList @('-avd', $avdName, '-no-window', '-no-audio', '-no-boot-anim', '-gpu', 'swiftshader_indirect') | Out-Null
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

function Install-App {
  Assert-Running
  Push-Location $nativeDir
  try {
    & .\gradlew.bat -q assembleDebug
    if ($LASTEXITCODE -ne 0) { Fail 'assembleDebug failed' }
  } finally { Pop-Location }
  Invoke-Adb install -r $apkPath | Out-Null
  Write-Host 'Installed the debug build.'
}

function Start-App {
  Assert-Running
  $id = Get-ApplicationId
  $component = @(Invoke-DeviceShell "cmd package resolve-activity --brief -c android.intent.category.LAUNCHER $id" |
    Where-Object { $_ -match '/' }) | Select-Object -Last 1
  if (-not $component) { Fail "$id is not installed; install it first" }
  Invoke-DeviceShell "am force-stop $id" | Out-Null
  $result = Invoke-DeviceShell "am start -W -n $($component.Trim())"
  $total = $result | Where-Object { $_ -match '^TotalTime:' }
  if ($result -match '^Error') { Fail ($result -join "`n") }
  Write-Host "Launched $id. $total"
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
  default { Fail "unknown command '$Command'; see the top of scripts/emulator.ps1" }
}
