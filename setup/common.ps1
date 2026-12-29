# What setup.ps1 and install.ps1 share: finding adb, the app to install, and telling frames apart.
$ErrorActionPreference = 'Stop'
$app = 'com.flightframe'
$repo = 'https://github.com/CasperClarke/FlightTrackerFrame'
$root = Split-Path $PSScriptRoot -Parent
# The certificate every published version is signed with. Not a secret; the same as SIGNED_BY in tools/make_release.py.
$signedBy = 'd517e9916c728c93a7edde267d67e54b25661e7b7e233ad10c8312fcb06d4074'

function Stop-Setup($why) { Write-Host $why -ForegroundColor Red; exit 1 }

function Find-Adb {
    $places = @()
    if ($env:ANDROID_HOME) { $places += "$env:ANDROID_HOME\platform-tools\adb.exe" }
    if ($env:LOCALAPPDATA) { $places += "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" }
    $places += 'C:\adb\adb.exe', 'C:\adb\platform-tools\adb.exe'
    foreach ($p in $places) { if (Test-Path $p) { return $p } }
    $c = Get-Command adb -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($c) { return $c.Source }
    Stop-Setup 'adb was not found on this computer. Unpack https://dl.google.com/android/repository/platform-tools-latest-windows.zip into C:\adb, then run this again.'
}

# Everything "adb devices" lists: an object with Serial and State for each.
function Get-Devices {
    foreach ($line in @(& $adb devices | Select-Object -Skip 1)) {
        if ($line -match '^(.+?)\t(.+?)\s*$') { [pscustomobject]@{ Serial = $Matches[1]; State = $Matches[2] } }
    }
}

# Stops with what to do when the one named, or any at all, cannot be used.
function Assert-Ready($all, [string]$serial) {
    $mine = @($all | Where-Object { -not $serial -or $_.Serial -eq $serial })
    if ($serial -and $mine.Count -gt 1) { Stop-Setup "Two connected devices both have the serial number $serial, so they cannot be told apart. Connect one at a time." }
    if (@($mine | Where-Object { $_.State -eq 'device' }).Count) { return }
    if ($mine | Where-Object { $_.State -eq 'unauthorized' }) { Stop-Setup 'The frame has not allowed this computer yet. Accept the message on its screen, then run this again. If there is none, turn ADB access off and on with the cable plugged in.' }
    if ($mine | Where-Object { $_.State -eq 'offline' }) { Stop-Setup 'The frame is connected but not answering. Unplug it, restart it, plug it in, then run this again.' }
    if ($serial) { Stop-Setup "No device $serial is connected. See `"adb devices`"." }
    Stop-Setup 'No frame found. Turn on ADB access (Frameo Settings > About > Beta Program) and use a USB-A to USB-C data cable.'
}

# Android takes any signature on a first install, and then refuses every update signed with another key. So look before that.
function Test-Signed($apk) {
    Add-Type -AssemblyName System.IO.Compression
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = $null
    try {
        $zip = [IO.Compression.ZipFile]::OpenRead($apk)
        $entry = @($zip.Entries | Where-Object { $_.FullName -match '^META-INF/[^/]+\.RSA$' })
        if ($entry.Count -ne 1) { return $false }
        $in = $entry[0].Open(); $bytes = New-Object IO.MemoryStream
        $in.CopyTo($bytes); $in.Dispose()
        $certs = New-Object Security.Cryptography.X509Certificates.X509Certificate2Collection
        $certs.Import($bytes.ToArray())
        $sha = [Security.Cryptography.SHA256]::Create()
        return $certs.Count -eq 1 -and ([BitConverter]::ToString($sha.ComputeHash($certs[0].RawData)) -replace '-').ToLower() -eq $signedBy
    } catch { return $false } finally { if ($zip) { $zip.Dispose() } }
}

# The app to install: an object with Path and Version. The newest published one, or with -Local the one build.ps1 made here.
function Get-App([switch]$Local) {
    if ($Local) {
        $apk = Join-Path (Join-Path $root 'build') 'flight-frame.apk'
        if (-not (Test-Path $apk)) { Stop-Setup 'There is no build\flight-frame.apk. Run build.ps1 first, or leave out -Local to install the published version.' }
        if (-not (Test-Signed $apk)) { Stop-Setup 'build\flight-frame.apk is not signed with the key the published versions have, so the frame would never take an update. Put the real debug.keystore here and build again, or leave out -Local.' }
        return [pscustomobject]@{ Path = $apk; Version = $null }
    }
    $folder = Join-Path $root 'downloads'
    New-Item -ItemType Directory -Force $folder | Out-Null
    $ProgressPreference = 'SilentlyContinue'  # Its progress bar makes Windows PowerShell download many times slower.
    [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
    $manifest = Join-Path $folder 'manifest.json'
    try {
        Invoke-WebRequest "$repo/releases/latest/download/manifest.json" -OutFile "$manifest.part" -UseBasicParsing
        Move-Item "$manifest.part" $manifest -Force
    } catch {
        if (-not (Test-Path $manifest)) { Stop-Setup "Could not reach GitHub from this computer to get the app: $($_.Exception.Message)" }
        Write-Host '  NOTE    GitHub did not answer, so this uses the version downloaded last time.' -ForegroundColor Yellow
    }
    $latest = Get-Content $manifest -Raw | ConvertFrom-Json
    if ($latest.version -notmatch '^\d+\.\d+\.\d+$' -or -not $latest.url.StartsWith("$repo/releases/download/")) { Stop-Setup 'The list of published versions looks wrong. Nothing was installed.' }
    $apk = Join-Path $folder "flight-frame-$($latest.version).apk"
    if (-not (Test-Path $apk) -or -not (Test-Signed $apk)) {
        try { Invoke-WebRequest $latest.url -OutFile "$apk.part" -UseBasicParsing } catch { Stop-Setup "Could not download version $($latest.version): $($_.Exception.Message)" }
        if (-not (Test-Signed "$apk.part")) { Remove-Item "$apk.part"; Stop-Setup "The download of version $($latest.version) was damaged or not signed with this app's key. Nothing was installed. Run this again." }
        Move-Item "$apk.part" $apk -Force
    }
    [pscustomobject]@{ Path = $apk; Version = $latest.version }
}

# The version on the frame, or nothing.
function Get-Installed([string]$serial) {
    if ((& $adb -s $serial shell dumpsys package $app | Out-String) -match 'versionName=(\d+\.\d+\.\d+)') { $Matches[1] }
}

# Never puts an older version over a newer one. With -Local always installs.
function Install-App([string]$serial, $new) {
    $have = Get-Installed $serial
    if ($have -and $new.Version -and [version]$have -ge [version]$new.Version) { Write-Host "  OK      version $have is already on it"; return }
    $ErrorActionPreference = 'Continue'  # adb says why on the error stream, which Windows PowerShell would stop at.
    $said = & $adb -s $serial install -r $new.Path 2>&1 | Out-String
    $ErrorActionPreference = 'Stop'
    if ($said -match '(?m)^Success') { Write-Host "  OK      installed version $(Get-Installed $serial)"; return }
    if ($said -match 'UPDATE_INCOMPATIBLE|signatures do not match') { Stop-Setup 'The frame has a copy of the app signed with another key, which cannot be updated. Remove it with "install.ps1 -Undo", then run this again.' }
    if ($said -match 'INSUFFICIENT_STORAGE') { Stop-Setup 'The frame has no room for the app. Delete some photos on it, then run this again.' }
    Stop-Setup "The app would not install: $said"
}

# Cheap frames can leave the factory with the same serial number or Wi-Fi address. This compares a frame with those set up
# before from this computer (boot\saved\frames.csv, not in the repository). Returns whether its serial number is shared.
function Compare-Frame([string]$serial, [string]$id, [string]$wifi, [switch]$Keep) {
    $file = Join-Path (Join-Path (Join-Path $root 'boot') 'saved') 'frames.csv'
    $known = @(if (Test-Path $file) { Import-Csv $file })
    $others = @($known | Where-Object { $_.Id -ne $id })  # Android draws the id itself, again after a factory reset.
    $shared = $false
    if ($id -notmatch '^[0-9a-f]{8,16}$') { Write-Host 'NOTE: the frame did not give its id, so it was not compared with the others.' -ForegroundColor Yellow; return $false }
    foreach ($o in $others) {
        if ($wifi -and $o.Wifi -eq $wifi) {
            Write-Host "NOTE: the frame set up on $($o.When) has the same Wi-Fi address, $wifi. If this is that frame after a factory reset, all is well. If it is another one, the two will push each other off the same Wi-Fi." -ForegroundColor Yellow
        } elseif ($o.Serial -eq $serial) {
            $shared = $true
            Write-Host "NOTE: the frame set up on $($o.When) has the same serial number, $serial. Connect only one of them at a time." -ForegroundColor Yellow
        }
    }
    if ($Keep) {
        New-Item -ItemType Directory -Force (Split-Path $file -Parent) | Out-Null
        $now = [pscustomobject]@{ When = (Get-Date).ToString('yyyy-MM-dd HH:mm'); Serial = $serial; Id = $id; Wifi = $wifi }
        @($others | Where-Object { -not $wifi -or $_.Wifi -ne $wifi }) + $now |  # After a factory reset, say it once.
            Export-Csv $file -NoTypeInformation
    }
    $shared
}
