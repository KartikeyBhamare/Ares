# Installs Ares on a phone connected to this computer by USB. No Android Studio needed.
#
#   Double-click install.cmd            installs the newest Ares APK in your Downloads folder
#   Drop an .apk file onto install.cmd  installs that file
#   .\install.cmd -Build                builds the app here first (needs Android Studio)
#
# If adb (the tool that talks to the phone) isn't on this computer, it's downloaded once from
# Google into %LOCALAPPDATA%\Ares\platform-tools. The phone needs USB debugging turned on.

param(
    [string]$Apk,      # the APK to install; default: newest Ares APK in Downloads
    [switch]$Build,    # build from source first instead
    [switch]$NoLaunch  # install without opening the app afterwards
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
Set-Location -Path $PSScriptRoot

function Fail([string]$message) {
    Write-Host ""
    Write-Host $message -ForegroundColor Red
    exit 1
}
function Step([string]$message) { Write-Host ""; Write-Host "==> $message" -ForegroundColor Cyan }

# --- adb ------------------------------------------------------------------------------------
function Find-Adb {
    $onPath = Get-Command adb.exe -ErrorAction SilentlyContinue
    if ($onPath) { return $onPath.Source }
    @(
        $(if ($env:ANDROID_HOME) { "$env:ANDROID_HOME\platform-tools\adb.exe" }),
        "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
        "$env:LOCALAPPDATA\Ares\platform-tools\adb.exe"
    ) | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
}

$adb = Find-Adb
if (-not $adb) {
    Step "Downloading adb from Google (one time, about 7 MB)"
    $dir = "$env:LOCALAPPDATA\Ares"
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    $zip = Join-Path $dir 'platform-tools.zip'
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -UseBasicParsing -Uri 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile $zip
    Expand-Archive -Path $zip -DestinationPath $dir -Force
    Remove-Item $zip
    $adb = "$dir\platform-tools\adb.exe"
    if (-not (Test-Path $adb)) { Fail "Couldn't set up adb." }
}

# --- Optional: build here ---------------------------------------------------------------------
if ($Build) {
    $hasJava = ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\java.exe")) -or (Get-Command java.exe -ErrorAction SilentlyContinue)
    if (-not $hasJava) {
        $studioJava = @(
            "$env:ProgramFiles\Android\Android Studio\jbr",
            "$env:LOCALAPPDATA\Programs\Android Studio\jbr"
        ) | Where-Object { Test-Path "$_\bin\java.exe" } | Select-Object -First 1
        if (-not $studioJava) { Fail "Building needs Java 17 or newer. Without -Build, this installs a ready-made APK instead." }
        $env:JAVA_HOME = $studioJava
    }
    if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk" }
    if (-not (Test-Path 'app\google-services.json')) { Fail "Put google-services.json in android\app first." }
    if (-not (Test-Path 'keystore.properties')) { Fail "Create android\keystore.properties with storeFile, storePassword, keyAlias and keyPassword first." }
    Step "Building"
    & .\gradlew.bat assembleRelease --console=plain
    if ($LASTEXITCODE -ne 0) { Fail "The build failed. Copy the messages above and send them to Claude." }
    $Apk = 'app\build\outputs\apk\release\app-release.apk'
}

# --- Which APK ------------------------------------------------------------------------------
if ($Apk) {
    $Apk = $Apk.Trim('"')
    if (-not (Test-Path $Apk)) { Fail "Can't find $Apk" }
} else {
    $downloads = (New-Object -ComObject Shell.Application).NameSpace('shell:Downloads').Self.Path
    if (-not $downloads) { $downloads = "$env:USERPROFILE\Downloads" }
    $found = Get-ChildItem -Path $downloads -File -ErrorAction SilentlyContinue |
        Where-Object { $_.Extension -eq '.apk' -and $_.Name -match '^(ares|app-release)' } |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $found) {
        Fail "No Ares APK found in $downloads. Download the APK Claude sent you (app-release.apk), then run this again."
    }
    $Apk = $found.FullName
}
$apkInfo = Get-Item $Apk
Write-Host "APK: $($apkInfo.FullName)  (saved $($apkInfo.LastWriteTime.ToString('d MMM HH:mm')))"

# --- Phone ---------------------------------------------------------------------------------
Step "Looking for your phone"
& $adb start-server 2>&1 | Out-Null
$lines = & $adb devices | Select-Object -Skip 1 | Where-Object { $_.Trim() }
if ($lines | Where-Object { $_ -match '\sunauthorized$' }) {
    Fail "Your phone is asking to allow USB debugging. Unlock it, tick 'Always allow', tap Allow, and run this again."
}
$devices = @($lines | Where-Object { $_ -match '\sdevice$' } | ForEach-Object { ($_ -split '\s+')[0] })
if ($devices.Count -eq 0) {
    Fail "No phone found. Connect it by USB, turn on USB debugging (Settings > Developer options), and run this again."
}
if ($devices.Count -gt 1) {
    Fail "More than one device is connected ($($devices -join ', ')). Unplug the others and run this again."
}
$serial = $devices[0]
$model = (& $adb -s $serial shell getprop ro.product.model).Trim()
Write-Host "Found $model"

# --- Install -------------------------------------------------------------------------------
Step "Installing on $model"
$output = & $adb -s $serial install -r "$($apkInfo.FullName)" 2>&1 | Out-String
Write-Host $output.Trim()
if ($output -match 'INSTALL_FAILED_UPDATE_INCOMPATIBLE') {
    Fail "The Ares on your phone was signed with a different key. Uninstalling it deletes workouts that are only on the phone (signed-in data is safe in your account). If that's fine, uninstall Ares and run this again."
}
if ($output -notmatch 'Success') { Fail "Install failed (see above)." }

if (-not $NoLaunch) {
    & $adb -s $serial shell am start -n com.kartikey.ares/.MainActivity | Out-Null
}
Write-Host ""
Write-Host "Done. Ares is installed on $model." -ForegroundColor Green
