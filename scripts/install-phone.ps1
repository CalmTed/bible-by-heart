<#
  Builds the debug app and installs it on Fedir's phone over wireless debugging, beside the
  store build (the debug build has its own package id). It installs over the earlier debug
  build and keeps its data; it never uninstalls, clears or changes anything else on the phone.

  Usage: powershell -ExecutionPolicy Bypass -File scripts/install-phone.ps1

  Exit codes: 0 installed; 2 no phone connected (nothing done); 1 the build or the install failed.
#>
# adb writes its errors to stderr; exit codes are checked instead, so stderr never stops the script.
$ErrorActionPreference = 'Continue'

$appRepo = Split-Path -Parent $PSScriptRoot
$nativeDir = Join-Path $appRepo 'native'
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = Join-Path $env:LOCALAPPDATA 'Java\jdk-21' }
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'

function Fail([string]$why, [int]$code = 1) {
  Write-Host "PHONE: $why" -ForegroundColor Red
  exit $code
}

# Connected devices that are not an emulator.
function Get-Phones {
  @(& $adb devices | Where-Object { $_ -match '^\S+\s+device$' -and $_ -notmatch '^emulator-' } |
      ForEach-Object { ($_ -split '\s+')[0] })
}

$phones = @(Get-Phones)
if ($phones.Count -eq 0) {
  # A phone paired before shows up as an mDNS service while wireless debugging is on.
  $services = @(& $adb mdns services | Where-Object { $_ -match '_adb-tls-connect' } |
      ForEach-Object { ($_ -split '\s+')[0] })
  foreach ($service in $services) { & $adb connect $service | Out-Null }
  $phones = @(Get-Phones)
}
if ($phones.Count -eq 0) { Fail 'no phone connected: turn on wireless debugging on the phone' 2 }
if ($phones.Count -gt 1) { Fail "more than one phone connected: $($phones -join ', ')" }
$phone = $phones[0]

Push-Location $nativeDir
try {
  & .\gradlew.bat -q assembleDebug | Out-Host
  if ($LASTEXITCODE -ne 0) { Fail 'assembleDebug failed' }
} finally { Pop-Location }

$apk = Join-Path $nativeDir 'app\build\outputs\apk\debug\app-debug.apk'
$output = & $adb -s $phone install -r $apk 2>&1
if ($LASTEXITCODE -ne 0) { Fail "install failed: $output" }
$gradle = [System.IO.File]::ReadAllText((Join-Path $nativeDir 'app\build.gradle.kts'))
$id = [regex]::Match($gradle, 'applicationId\s*=\s*"([^"]+)"').Groups[1].Value +
  [regex]::Match($gradle, 'applicationIdSuffix\s*=\s*"([^"]+)"').Groups[1].Value
$version = @(& $adb -s $phone shell dumpsys package $id |
    Where-Object { $_ -match 'versionName=' } | Select-Object -First 1)
Write-Host "Installed the debug build on the phone ($($version -replace '^\s+', ''))."
