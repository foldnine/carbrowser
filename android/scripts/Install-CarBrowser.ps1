<#
.SYNOPSIS
    Installs CarBrowser on an Android phone connected to this Windows PC.

.DESCRIPTION
    With -Apk: installs that file.
    Without -Apk: downloads the APK from the latest successful
    "Android POC Build" run on the given branch (needs the GitHub CLI,
    signed in with `gh auth login`), then installs it.

    Requires Android SDK Platform-Tools (adb) on PATH:
    https://developer.android.com/tools/releases/platform-tools

.EXAMPLE
    .\Install-CarBrowser.ps1
.EXAMPLE
    .\Install-CarBrowser.ps1 -Apk C:\Users\me\Downloads\CarBrowser-android-debug.apk
#>
param(
    [string]$Apk,
    [string]$Branch = 'feature/poc-0.1',
    [string]$Repo = 'foldnine/carbrowser'
)

$ErrorActionPreference = 'Stop'
$PackageName = 'dev.foldnine.carbrowser'

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    throw 'adb not found. Install Android SDK Platform-Tools and add its folder to PATH: https://developer.android.com/tools/releases/platform-tools'
}

if (-not $Apk) {
    if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
        throw 'Pass -Apk <path to the downloaded APK>, or install the GitHub CLI (winget install GitHub.cli) and run "gh auth login".'
    }
    Write-Host "Finding the latest successful Android build on $Branch..."
    $runId = gh run list --repo $Repo --workflow android-build.yml --branch $Branch --status success --limit 1 --json databaseId --jq '.[0].databaseId'
    if (-not $runId) { throw "No successful Android build found on branch $Branch." }

    $dir = Join-Path $env:TEMP "carbrowser-apk-$runId"
    if (-not (Test-Path $dir)) {
        Write-Host "Downloading APK from run $runId..."
        gh run download $runId --repo $Repo --name CarBrowser-android --dir $dir
        if ($LASTEXITCODE -ne 0) { throw 'Download failed.' }
    }
    $Apk = Get-ChildItem $dir -Filter *.apk -Recurse | Select-Object -First 1 -ExpandProperty FullName
    if (-not $Apk) { throw "No APK found in $dir." }
}

if (-not (Test-Path $Apk)) { throw "APK not found: $Apk" }

$devices = adb devices | Select-Object -Skip 1 | Where-Object { $_ -match "`tdevice$" }
if (-not $devices) {
    throw 'No authorized phone found. Connect it by USB, enable USB debugging (Settings > Developer options), and accept the "Allow USB debugging?" prompt on the phone.'
}

Write-Host "Installing $Apk..."
adb install -r $Apk
if ($LASTEXITCODE -ne 0) {
    Write-Warning 'If the error says INSTALL_FAILED_UPDATE_INCOMPATIBLE, this APK was signed with a different key than the installed app.'
    Write-Warning "Uninstall first with:  adb uninstall $PackageName   (this deletes CarBrowser's bookmarks and cookies)"
    exit $LASTEXITCODE
}

adb shell am start -n "$PackageName/.MainActivity" | Out-Null
Write-Host 'Installed and launched CarBrowser.'
