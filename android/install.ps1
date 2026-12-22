# Builds Ares on this computer and installs it on a phone connected by USB.
#
# Run it from the android folder:   .\install.cmd     (or double-click install.cmd)
#
# The first run asks where google-services.json and the signing key are, and remembers them.
# Needs Android Studio (for Java, the Android SDK and adb) and USB debugging on the phone.

param(
    [switch]$NoLaunch  # install without opening the app afterwards
)

$ErrorActionPreference = 'Stop'
Set-Location -Path $PSScriptRoot

function Fail([string]$message) {
    Write-Host ""
    Write-Host $message -ForegroundColor Red
    exit 1
}
function Step([string]$message) { Write-Host ""; Write-Host "==> $message" -ForegroundColor Cyan }

# --- Java: use JAVA_HOME if set, otherwise the one that comes with Android Studio ------------
if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\java.exe")) {
    $studioJava = @(
        "$env:ProgramFiles\Android\Android Studio\jbr",
        "${env:ProgramFiles(x86)}\Android\Android Studio\jbr",
        "$env:LOCALAPPDATA\Programs\Android Studio\jbr"
    ) | Where-Object { Test-Path "$_\bin\java.exe" } | Select-Object -First 1
    if (-not $studioJava) {
        Fail "Java not found. Install Android Studio (https://developer.android.com/studio), open it once to finish setup, then run this again."
    }
    $env:JAVA_HOME = $studioJava
}

# --- Android SDK and adb --------------------------------------------------------------------
$sdk = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, "$env:LOCALAPPDATA\Android\Sdk") |
    Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
if (-not $sdk) {
    Fail "Android SDK not found. Open Android Studio once so it downloads the SDK, then run this again."
}
$env:ANDROID_HOME = $sdk
$adb = Join-Path $sdk 'platform-tools\adb.exe'
if (-not (Test-Path $adb)) {
    Fail "adb not found. In Android Studio: Settings > Languages & Frameworks > Android SDK > SDK Tools, tick 'Android SDK Platform-Tools', Apply."
}

# --- Firebase config (first run only) -------------------------------------------------------
$servicesJson = 'app\google-services.json'
if (-not (Test-Path $servicesJson)) {
    $guess = "$env:USERPROFILE\Downloads\google-services.json"
    $path = Read-Host "Path to google-services.json (press Enter for $guess)"
    if (-not $path) { $path = $guess }
    $path = $path.Trim('"')
    if (-not (Test-Path $path)) { Fail "Can't find $path" }
    Copy-Item $path $servicesJson
    Write-Host "Copied it to android\$servicesJson (kept out of git)."
}

# --- Signing key (first run only) -----------------------------------------------------------
# The same key as the GitHub builds, so this APK installs over them and Google sign-in works.
$keystoreProps = 'keystore.properties'
if (-not (Test-Path $keystoreProps)) {
    $guess = "$env:USERPROFILE\Downloads\ares-release.jks"
    $path = Read-Host "Path to ares-release.jks (press Enter for $guess)"
    if (-not $path) { $path = $guess }
    $path = (Resolve-Path $path.Trim('"') -ErrorAction SilentlyContinue).Path
    if (-not $path) { Fail "Can't find the key file." }
    $secure = Read-Host "Key password (ARES_KEYSTORE_PASSWORD in ares-signing-secrets.txt)" -AsSecureString
    $password = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
        [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
    $escape = { param($v) $v.Replace('\', '\\') }
    @(
        "storeFile=$(& $escape ($path.Replace('\', '/')))"
        "storePassword=$(& $escape $password)"
        "keyAlias=ares"
        "keyPassword=$(& $escape $password)"
    ) | Set-Content -Path $keystoreProps -Encoding ASCII
    Write-Host "Saved android\$keystoreProps (kept out of git)."
}

# --- Phone ---------------------------------------------------------------------------------
Step "Looking for your phone"
& $adb start-server | Out-Null
$lines = & $adb devices | Select-Object -Skip 1 | Where-Object { $_.Trim() }
if ($lines | Where-Object { $_ -match '\sunauthorized$' }) {
    Fail "Your phone is asking to allow USB debugging. Unlock it, tap Allow (tick 'Always allow'), and run this again."
}
$devices = @($lines | Where-Object { $_ -match '\sdevice$' } | ForEach-Object { ($_ -split '\s+')[0] })
if ($devices.Count -eq 0) {
    Fail "No phone found. Connect it by USB, turn on USB debugging (Settings > Developer options), and choose 'File transfer' if it asks."
}
if ($devices.Count -gt 1) {
    Fail "More than one device is connected ($($devices -join ', ')). Unplug the others and run this again."
}
$serial = $devices[0]
$model = (& $adb -s $serial shell getprop ro.product.model).Trim()
Write-Host "Found $model ($serial)"

# --- Build -----------------------------------------------------------------------------------
Step "Building (the first build downloads tools and takes a few minutes)"
& .\gradlew.bat assembleRelease --console=plain
if ($LASTEXITCODE -ne 0) { Fail "The build failed. Copy the messages above and send them to Claude." }
$apk = 'app\build\outputs\apk\release\app-release.apk'

# --- Install -------------------------------------------------------------------------------
Step "Installing on $model"
$output = & $adb -s $serial install -r $apk 2>&1 | Out-String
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
