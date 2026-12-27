<#
  Drives the Mac mini, which builds and tests the iPhone app, over SSH (host `bbh-mac` in
  ~/.ssh/config). The sources go over as a tar file, never
  through git. The simulator runs headless: no window on the Mac's screen.

  Usage: powershell -ExecutionPolicy Bypass -File scripts/mac.ps1 <command> [arguments]

    ping                 Print Xcode's version on the Mac. Exit code 2 when the Mac does not
                         answer (the commit script then skips the Mac's tests).
    sync                 Replace ios/ and fixtures/ in ~/bbh on the Mac with this PC's copy
                         (build folders left out), with the Android files and bbh-shared/src
                         (in ~/bbh-shared) the Swift tests compare against. Builds stay in
                         ~/bbh/build, so the next one is incremental.
    format               sync, then `swift format format` over ios/ (ios/.swift-format), and the
                         changed Swift files back into this PC's ios/.
    build                sync, then a debug build of the app for the simulator.
    test                 sync, then the Core package's tests, `swift format lint` over ios/
                         and a build of the app with its UI tests for the simulator (the app
                         has no unit tests of its own: those live in Core).
    run                  build, boot the `bbh` simulator (made on first use), install and
                         launch the app.
    uitest <class>       sync, then one XCUITest class on the `bbh` simulator; exit code 1
                         unless every test passed.
    tour [class] [lang]  sync, then the Tour UI test (or another that saves screenshots, such as
                         StatsTour, in English or with "uk" in Ukrainian) on the `bbh` simulator,
                         which walks through the screens; their screenshots go to
                         ios/build/screenshots/tour/.
    shot <name>          Save the simulator's screen to ios/build/screenshots/<name>.png.
    seed <months> [lang] [percent]
                         Replace the app's data on the simulator with sample use over the last
                         <months> months, written by the Core package's SampleSeed test (English
                         passages, or with "uk" Ukrainian ones), training on <percent> of the
                         days (80 unless given), then relaunch it (the app must be
                         installed: run it once first). With $env:SEED_MESSAGES = '1', home
                         has three sample messages from Fedir too.
    store                The App Store screenshots: the StoreShots UI test in English and in
                         Ukrainian over six months of sample use, on an iPhone of the size App
                         Store Connect asks for (the `bbh-store` simulator, made on first use);
                         unedited, into docs/store/ios/<language>/.
#>
param(
  [Parameter(Position = 0, Mandatory = $true)][string]$Command,
  [Parameter(Position = 1, ValueFromRemainingArguments = $true)][string[]]$Arguments = @()
)

$ErrorActionPreference = 'Stop'

$appRepo = Split-Path -Parent $PSScriptRoot
$sshHost = 'bbh-mac'
$remoteRoot = '~/bbh'
$project = 'ios/App/BibleByHeart.xcodeproj'
$scheme = 'BibleByHeart'
$uiTestTarget = 'BibleByHeartUITests'
$bundleId = 'com.CalmTed.bibleByHeart'
$simulatorName = 'bbh'
$simulatorType = 'com.apple.CoreSimulator.SimDeviceType.iPhone-16'
$screenshotDir = Join-Path $appRepo 'ios\build\screenshots'
# The version of package.json and the build time in UTC as the build number, as in scripts/iosRelease.sh.
$appVersion = [regex]::Match([System.IO.File]::ReadAllText((Join-Path $appRepo 'package.json')), '"version"\s*:\s*"([^"]+)"').Groups[1].Value
$buildNumber = (Get-Date).ToUniversalTime().ToString('yyMMddHHmm').Substring(0, 9)
$sshOptions = @('-o', 'BatchMode=yes', '-o', 'ConnectTimeout=5')

function Invoke-Mac([string]$script) {
  # Sent as base64, because Windows PowerShell passes quotes to ssh altered; a login shell
  # gives the script Xcode's PATH.
  $encoded = [Convert]::ToBase64String([System.Text.Encoding]::UTF8.GetBytes("set -e`n$($script.Replace("`r", ''))`n"))
  & ssh @sshOptions $sshHost "echo $encoded | base64 -D | bash -l"
  if ($LASTEXITCODE -ne 0) { throw "the Mac command failed ($LASTEXITCODE): $script" }
}

function Test-Mac {
  # Windows PowerShell turns a native command's error output into a terminating error under Stop.
  $ErrorActionPreference = 'Continue'
  & ssh @sshOptions $sshHost 'xcodebuild -version' 2>$null | Out-Host
  return $LASTEXITCODE -eq 0
}

function Send-Tar([string]$from, [string[]]$parts, [string]$remoteDir, [string]$replace) {
  $archive = Join-Path ([System.IO.Path]::GetTempPath()) "bbh-ios-$PID.tar"
  # Windows' own tar; the file goes by scp because a PowerShell pipe would alter its bytes.
  & "$env:SystemRoot\System32\tar.exe" -cf $archive -C $from --exclude 'build' --exclude '.build' --exclude 'DerivedData' --exclude 'xcuserdata' @parts
  if ($LASTEXITCODE -ne 0) { throw 'tar failed' }
  try {
    Invoke-Mac "mkdir -p $remoteDir"
    & scp @sshOptions -q $archive "${sshHost}:bbh-ios.tar"
    if ($LASTEXITCODE -ne 0) { throw 'scp failed' }
    Invoke-Mac "cd $remoteDir && rm -rf $replace && tar -xf ~/bbh-ios.tar && rm ~/bbh-ios.tar"
  } finally {
    Remove-Item $archive -ErrorAction SilentlyContinue
  }
}

function Sync-Sources {
  # Besides ios/ and fixtures/, the Android files and the contract package the Swift tests
  # compare against.
  $parts = @(@('ios', 'fixtures', 'native/app/src/main/assets/suggestions.json', 'native/app/src/main/res/values/strings.xml') |
    Where-Object { Test-Path (Join-Path $appRepo $_) })
  if ($parts -notcontains 'ios') { throw 'there is no ios/ folder to send' }
  Send-Tar $appRepo $parts $remoteRoot 'ios fixtures native'
  $shared = Join-Path (Split-Path -Parent $appRepo) 'bbh-shared'
  if (Test-Path (Join-Path $shared 'src')) { Send-Tar $shared @('src') "$remoteRoot-shared" 'src' } else { Invoke-Mac "rm -rf $remoteRoot-shared" }
}

function Get-SimulatorScript {
  # Makes the `bbh` simulator from the newest iOS runtime when it is missing, then boots it.
  @"
id=`$(xcrun simctl list devices | grep -m1 ' $simulatorName (' | grep -oE '[0-9A-F-]{36}' || true)
if [ -z "`$id" ]; then
  rt=`$(xcrun simctl list runtimes | grep -oE 'com.apple.CoreSimulator.SimRuntime.iOS-[0-9-]+' | tail -1)
  id=`$(xcrun simctl create $simulatorName $simulatorType "`$rt")
fi
xcrun simctl bootstatus "`$id" -b >/dev/null
"@
}

function Get-XcodeArgs {
  "-project $project -scheme $scheme -destination 'platform=iOS Simulator,name=$simulatorName' -derivedDataPath build/DerivedData -quiet MARKETING_VERSION=$appVersion CURRENT_PROJECT_VERSION=$buildNumber"
}

function Get-FailuresScript {
  # Prints what failed in the last test run (xcodebuild -quiet keeps it to itself), then fails.
  '{ r=$(ls -td build/DerivedData/Logs/Test/*.xcresult | head -1); xcrun xcresulttool get test-results summary --path "$r" | grep -E ''failureText|testName''; exit 1; }'
}

function Set-SampleData([string]$months, [string]$language, [string]$percent = '80') {
  Invoke-Mac "cd $remoteRoot/ios/Core && SEED_MESSAGES=$env:SEED_MESSAGES SEED_PERCENT=$percent SEED_OUT=`$HOME/bbh/seed.db SEED_MONTHS=$months SEED_LANGUAGE=$language swift test --scratch-path ../../build/core --filter SampleSeed"
  # The app keeps its database in Application Support; the old one and its journal go first.
  Invoke-Mac "$(Get-SimulatorScript) && xcrun simctl terminate $simulatorName $bundleId || true; data=`$(xcrun simctl get_app_container $simulatorName $bundleId data) && mkdir -p `"`$data/Library/Application Support`" && rm -f `"`$data/Library/Application Support/bible-by-heart.db`"* && cp $remoteRoot/seed.db `"`$data/Library/Application Support/bible-by-heart.db`""
}

function Get-InstallScript {
  "xcrun simctl install $simulatorName `"`$(find build/DerivedData/Build/Products -maxdepth 2 -name '$scheme.app' | head -1)`""
}

function Build-App {
  Sync-Sources
  Invoke-Mac "$(Get-SimulatorScript) && cd $remoteRoot && xcodebuild $(Get-XcodeArgs) build"
}

switch ($Command) {
  'ping' {
    if (-not (Test-Mac)) { Write-Host "The Mac ($sshHost) does not answer."; exit 2 }
  }
  'sync' { Sync-Sources }
  'format' {
    Sync-Sources
    $archive = Join-Path ([System.IO.Path]::GetTempPath()) "bbh-format-$PID.tar"
    try {
      Invoke-Mac "cd $remoteRoot/ios && swift format format --in-place --recursive --parallel . && cd .. && find ios -name '*.swift' | tar -cf ~/bbh-format.tar -T -"
      & scp @sshOptions -q "${sshHost}:bbh-format.tar" $archive
      if ($LASTEXITCODE -ne 0) { throw 'scp failed' }
      & "$env:SystemRoot\System32\tar.exe" -xf $archive -C $appRepo
      if ($LASTEXITCODE -ne 0) { throw 'tar failed' }
    } finally {
      Remove-Item $archive -ErrorAction SilentlyContinue
      Invoke-Mac 'rm -f ~/bbh-format.tar'
    }
  }
  'build' { Build-App }
  'test' {
    Sync-Sources
    Invoke-Mac "cd $remoteRoot/ios && swift format lint --recursive --strict . && if [ -f Core/Package.swift ]; then cd Core && swift test --scratch-path ../../build/core; fi"
    Invoke-Mac "cd $remoteRoot && if [ -d $project ]; then $(Get-SimulatorScript) && xcodebuild $(Get-XcodeArgs) build-for-testing; fi"
  }
  'run' {
    Build-App
    Invoke-Mac "cd $remoteRoot && $(Get-InstallScript) && xcrun simctl launch --terminate-running-process $simulatorName $bundleId"
  }
  'uitest' {
    if ($Arguments.Count -ne 1) { throw 'usage: mac.ps1 uitest <class>' }
    Sync-Sources
    Invoke-Mac "$(Get-SimulatorScript) && cd $remoteRoot && xcodebuild $(Get-XcodeArgs) -only-testing:$uiTestTarget/$($Arguments[0]) test || $(Get-FailuresScript)"
  }
  'tour' {
    $tourClass = if ($Arguments.Count -gt 0) { $Arguments[0] } else { 'Tour' }
    $tourLanguage = if ($Arguments.Count -gt 1) { $Arguments[1] } else { 'en' }
    Sync-Sources
    $tourDir = Join-Path $screenshotDir 'tour'
    New-Item -ItemType Directory -Force $tourDir | Out-Null
    Get-ChildItem $tourDir -Filter *.png | Remove-Item
    # xcodebuild hands variables named TEST_RUNNER_* to the test process without the prefix.
    try {
      Invoke-Mac "rm -rf $remoteRoot/tour && mkdir -p $remoteRoot/tour && $(Get-SimulatorScript) && cd $remoteRoot && TEST_RUNNER_SHOT_DIR=`$HOME/bbh/tour TEST_RUNNER_TOUR_LANGUAGE=$tourLanguage xcodebuild $(Get-XcodeArgs) -only-testing:$uiTestTarget/$tourClass test || $(Get-FailuresScript)"
    } finally {
      & scp @sshOptions -q "${sshHost}:bbh/tour/*.png" $tourDir
      Write-Host 'Saved the tour into ios/build/screenshots/tour'
    }
  }
  'shot' {
    if ($Arguments.Count -ne 1) { throw 'usage: mac.ps1 shot <name>' }
    $name = $Arguments[0]
    New-Item -ItemType Directory -Force $screenshotDir | Out-Null
    Invoke-Mac "xcrun simctl io $simulatorName screenshot --type=png $remoteRoot/shot.png"
    & scp @sshOptions -q "${sshHost}:bbh/shot.png" (Join-Path $screenshotDir "$name.png")
    if ($LASTEXITCODE -ne 0) { throw 'scp failed' }
    Write-Host "Saved ios/build/screenshots/$name.png"
  }
  'seed' {
    $seedLanguage = if ($Arguments.Count -gt 1) { $Arguments[1] } else { 'en' }
    $seedPercent = if ($Arguments.Count -gt 2) { $Arguments[2] } else { '80' }
    if ($Arguments.Count -notin 1, 2, 3 -or $Arguments[0] -notmatch '^\d+$' -or $seedLanguage -notin 'en', 'uk' -or $seedPercent -notmatch '^\d+$') { throw 'usage: mac.ps1 seed <months> [en|uk] [percent]' }
    Sync-Sources
    Set-SampleData $Arguments[0] $seedLanguage $seedPercent
    Invoke-Mac "xcrun simctl launch $simulatorName $bundleId"
  }
  'store' {
    $simulatorName = 'bbh-store'
    $simulatorType = 'com.apple.CoreSimulator.SimDeviceType.iPhone-17-Pro-Max'
    Sync-Sources
    Invoke-Mac "$(Get-SimulatorScript) && cd $remoteRoot && xcodebuild $(Get-XcodeArgs) build-for-testing && $(Get-InstallScript) && xcrun simctl ui $simulatorName appearance dark && xcrun simctl status_bar $simulatorName override --time 9:41 --dataNetwork wifi --wifiBars 3 --cellularMode active --cellularBars 4 --batteryState charged --batteryLevel 100"
    foreach ($storeLanguage in 'en', 'uk') {
      $storeDir = Join-Path $appRepo "docs\store\ios\$storeLanguage"
      New-Item -ItemType Directory -Force $storeDir | Out-Null
      Set-SampleData 6 $storeLanguage
      try {
        Invoke-Mac "rm -rf $remoteRoot/tour && mkdir -p $remoteRoot/tour && cd $remoteRoot && TEST_RUNNER_SHOT_DIR=`$HOME/bbh/tour TEST_RUNNER_TOUR_LANGUAGE=$storeLanguage xcodebuild $(Get-XcodeArgs) -only-testing:$uiTestTarget/StoreShots test-without-building || $(Get-FailuresScript)"
      } finally {
        & scp @sshOptions -q "${sshHost}:bbh/tour/*.png" $storeDir
      }
      Write-Host "Saved docs/store/ios/$storeLanguage"
    }
    Invoke-Mac "xcrun simctl shutdown $simulatorName"
  }
  default { throw "unknown command '$Command'; the header of scripts/mac.ps1 lists them" }
}
