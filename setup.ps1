<#
Turns a new frame of the same model (DPF102, Android 6.0.1) into a Flight Frame, from start to finish.

First, on the frame: join Wi-Fi, then Settings > About > Beta Program > ADB access. Connect it with a USB-A to USB-C data cable.

  .\setup.ps1                                        Everything. About 4 minutes, with one restart.
  .\setup.ps1 -HomePlace "41.97,-87.90,Chicago"      Also sets the home location, so nothing has to be typed on the frame.
  .\setup.ps1 -Watch N14544,N123AB -Airports ORD,PWK Also sets the tail numbers and airports to watch.
  .\setup.ps1 -Check                                 Only looks at the frame. Changes nothing.
  -LocalApp                  Installs build\flight-frame.apk from this computer instead of the latest release on GitHub.
  -KeepFirstLogo             Leaves the still logo that shows before Android starts.
  -TimeZone America/Chicago  When it isn't this computer's. Once the frame has a location, the app uses the time zone there.
  -Device <serial>           Needed when more than one device is connected. See "adb devices".

It can be run again on the same frame. The maker's startup pictures are kept in boot\saved\<serial>-<Wi-Fi address>.
#>
param([switch]$Check, [switch]$LocalApp, [switch]$KeepFirstLogo, [switch]$Yes, [string[]]$Watch, [string[]]$Airports, [string]$HomePlace, [string]$TimeZone, [string]$Device)
. (Join-Path (Join-Path $PSScriptRoot 'setup') 'common.ps1')
$adb = Find-Adb
$there = '/data/local/tmp/ff'
$releases = 'https://github.com/CasperClarke/FlightTrackerFrame/releases/latest/download'
$script:failed = 0
$script:damaged = $false

function Ask-Frame([string]$command) { (& $adb -s $Device shell $command | Out-String).Trim() }
function Send-File($from, $name) {
    & $adb -s $Device push -q $from "$there/$name" | Out-Null
    if ($LASTEXITCODE -ne 0) { Stop-Setup "Could not copy $name to the frame. Check the cable and run this again." }
}
function Run-Step([string]$step) {
    $lines = @((Ask-Frame "su 0 sh $there/frame.sh $step") -split "\r?\n" | Where-Object { $_ })
    foreach ($l in $lines) {
        if ($l -match 'DAMAGED') { $script:damaged = $true }
        if ($l -like 'FAILED*') { $script:failed++; Write-Host "  $l" -ForegroundColor Red } else { Write-Host "  $l" }
    }
    if ($step -ne 'save' -and $step -ne 'clean' -and $lines.Count -eq 0) { $script:failed++; Write-Host "  FAILED  no answer from the frame" -ForegroundColor Red }
}
# The newest published version, the same one the frames update themselves to.
function Get-LatestApp {
    $to = Join-Path $PSScriptRoot 'build\latest'
    New-Item -ItemType Directory -Force $to | Out-Null
    $why = 'Nothing was changed. Check the internet connection and run this again, or use -LocalApp to install build\flight-frame.apk.'
    & curl.exe -fsSL --retry 2 --connect-timeout 15 -o "$to\manifest.json" "$releases/manifest.json"
    if ($LASTEXITCODE -ne 0) { Stop-Setup "Could not find the latest version on GitHub. $why" }
    $latest = Get-Content "$to\manifest.json" -Raw | ConvertFrom-Json
    if ($latest.version -notmatch '^\d+\.\d+\.\d+$' -or $latest.url -notlike 'https://*') { Stop-Setup "The latest version on GitHub has a manifest that makes no sense. $why" }
    & curl.exe -fsSL --retry 2 --connect-timeout 15 -o "$to\flight-frame.apk" $latest.url
    if ($LASTEXITCODE -ne 0) { Stop-Setup "Could not download version $($latest.version). $why" }
    Write-Host "  OK      downloaded version $($latest.version)"
    "$to\flight-frame.apk"
}
function Get-Sum($path) { (Get-FileHash $path -Algorithm MD5).Hash.ToLower() }

# Which frame
$found = @(& $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match '\S' })
$ready = @($found | Where-Object { $_ -match '\tdevice' } | ForEach-Object { ($_ -split '\t')[0] })
if (@($ready | Select-Object -Unique).Count -lt $ready.Count) { Stop-Setup 'Two connected devices have the same serial number, so they cannot be told apart. Connect one at a time.' }
if (-not $Device) {
    # Phones on the network can be listed too. Only frames of this model count.
    $frames = @($ready | Where-Object { (& $adb -s $_ shell getprop ro.product.model | Out-String).Trim() -eq 'DPF102' })
    if ($frames.Count -eq 0) {
        if ($found -match 'unauthorized') { Stop-Setup 'The frame has not allowed this computer yet. Accept the message on its screen, then run this again.' }
        if ($found -match 'offline') { Stop-Setup 'The frame is connected but not answering. Unplug it, restart it, plug it in, then run this again.' }
        if ($ready.Count) { Stop-Setup "The connected device is not a DPF102: $(($ready | ForEach-Object { "$_ is a $(& $adb -s $_ shell getprop ro.product.model)".Trim() }) -join ', '). Nothing was changed." }
        Stop-Setup 'No frame found. Turn on ADB access (Frameo Settings > About > Beta Program) and use a USB-A to USB-C data cable.'
    }
    if ($frames.Count -gt 1) { Stop-Setup "More than one frame is connected: $($frames -join ', '). Choose one with -Device." }
    $Device = $frames[0]
}
$model = Ask-Frame 'getprop ro.product.model'
$api = Ask-Frame 'getprop ro.build.version.sdk'
$firmware = Ask-Frame 'getprop ro.build.fingerprint'
Write-Host "Frame $Device`: $model, Android $(Ask-Frame 'getprop ro.build.version.release')"
Write-Host "Firmware: $firmware"
if ($model -ne 'DPF102' -or $api -ne '23') { Stop-Setup 'This is not the model and Android version this was made for (DPF102, Android 6.0.1). Nothing was changed. install.ps1 puts just the app on other frames.' }
if ((Ask-Frame 'su 0 id') -notmatch 'uid=0') { Stop-Setup 'This frame does not allow root over USB. Nothing was changed. install.ps1 puts just the app on it.' }
if ($firmware -notmatch 'MXC89K/user\.thzy\.20250825') { Write-Host 'Its firmware is a different version from the frame this was tested on. The checks below will show whether each step worked.' -ForegroundColor Yellow }
$online = (Ask-Frame 'ping -c 1 -W 5 1.1.1.1 >/dev/null 2>&1 && echo yes') -eq 'yes' -or (Ask-Frame 'ip addr show wlan0') -match '\binet \d'
if (-not $online) { Stop-Setup 'The frame is not on Wi-Fi. Join it on the frame first, then run this again. Nothing was changed.' }
if ($Check) { Write-Host 'It is the right model, with root. Nothing was changed.'; exit 0 }
if (-not $Yes -and (Read-Host 'Set up this frame? Frameo will be switched off, and its startup pictures replaced. (y/n)') -ne 'y') { exit 0 }

if (-not $TimeZone) {
    $TimeZone = @{ 'Eastern Standard Time' = 'America/New_York'; 'US Eastern Standard Time' = 'America/Indiana/Indianapolis'; 'Central Standard Time' = 'America/Chicago'
        'Mountain Standard Time' = 'America/Denver'; 'US Mountain Standard Time' = 'America/Phoenix'; 'Pacific Standard Time' = 'America/Los_Angeles'
        'Alaskan Standard Time' = 'America/Anchorage'; 'Hawaiian Standard Time' = 'Pacific/Honolulu' }[(Get-TimeZone).Id]
}
if ($TimeZone -notmatch '^[A-Za-z_]+(/[A-Za-z_]+)+$') { $TimeZone = '-' }

Write-Host '1. The app'
if ($LocalApp) {
    $apk = Join-Path $PSScriptRoot 'build\flight-frame.apk'
    if (-not (Test-Path $apk)) { & (Join-Path $PSScriptRoot 'build.ps1') }
} else { $apk = Get-LatestApp }
if (-not (Test-Signed $apk)) { Stop-Setup "$apk is not signed with the key the published versions have, so the frame would never take an update. It was not installed." }
$had = Get-Installed $Device
# Android itself would put an older version over a newer one, because the version code never changes.
$version = if (-not $LocalApp) { (Get-Content (Join-Path $PSScriptRoot 'build\latest\manifest.json') -Raw | ConvertFrom-Json).version }
Install-App $Device ([pscustomobject]@{ Path = $apk; Version = $version })

Write-Host '2. Settings, and the other apps off'
Ask-Frame "mkdir -p $there" | Out-Null
Send-File (Join-Path $PSScriptRoot 'setup\frame.sh') 'frame.sh'
Run-Step "apps $TimeZone"
Run-Step 'access'

Write-Host '3. Startup pictures'
# Frames of this model can all have the same serial number, so the Wi-Fi address tells them apart.
$wifi = (Ask-Frame 'cat /sys/class/net/wlan0/address') -replace '[^0-9a-f]', ''
if ($wifi.Length -ne 12) { Stop-Setup 'Could not read the Wi-Fi address. Turn on Wi-Fi on the frame, then run this again.' }
$saved = Join-Path $PSScriptRoot "boot\saved\$($Device -replace '[^\w.-]', '_')-$wifi"
$animation = Join-Path $PSScriptRoot 'boot\bootanimation.zip'
$sum = Get-Sum $animation
$id = Ask-Frame 'settings get secure android_id'  # Android draws it itself, again after a factory reset.
if ($id -notmatch '^[0-9a-f]{8,16}$') { $id = '' }
if (Test-Path "$saved\resource.img") {
    # A frame with this address was set up before. It is this one if the id is the same or our pictures are on it. Older copies have no id.
    $same = if (Test-Path "$saved\id.txt") { $id -and (Get-Content "$saved\id.txt" -Raw).Trim() -eq $id } else { [bool]$had }
    if (-not $same) { $same = (Ask-Frame 'md5sum /system/media/bootanimation.zip') -match "^$sum" }
    if (-not $same -and $id) {
        Write-Host '  NOTE    Another frame with this Wi-Fi address was set up before. The two will push each other off the same Wi-Fi.' -ForegroundColor Yellow
        $saved += "-$id"
    }
}
if (-not (Test-Path "$saved\resource.img")) {
    New-Item -ItemType Directory -Force $saved | Out-Null
    Run-Step 'save'
    & $adb -s $Device pull -q "$there/old-animation.zip" "$saved\bootanimation.zip" | Out-Null
    & $adb -s $Device pull -q "$there/old-resource.img" "$saved\resource.part" | Out-Null
    if (-not (Test-Path "$saved\resource.part") -or (Get-Item "$saved\resource.part").Length -ne 16777216 -or (Get-Sum "$saved\resource.part") -ne (Ask-Frame "md5sum $there/old-resource.img").Substring(0, 32)) {
        Stop-Setup 'Could not save the old startup pictures, so they were not replaced. The app itself is set up. Run this again.'
    }
    Move-Item "$saved\resource.part" "$saved\resource.img"
    Write-Host "  OK      old ones saved in $saved"
}
if ($id -and -not (Test-Path "$saved\id.txt")) { Set-Content "$saved\id.txt" $id }
Send-File $animation 'bootanimation.zip'
Run-Step "animation $sum"
if (-not $KeepFirstLogo) {
    $picture = [IO.File]::ReadAllBytes((Join-Path $PSScriptRoot 'boot\logo.bmp'))
    if ($picture.Length -ne 1025078) { Stop-Setup 'boot\logo.bmp has the wrong size.' }
    $whole = New-Object byte[] (2003 * 512)  # Filled up to whole blocks, as it is on the frame.
    [Array]::Copy($picture, $whole, $picture.Length)
    $bin = Join-Path $env:TEMP 'flight-frame-logo.bin'
    [IO.File]::WriteAllBytes($bin, $whole)
    Send-File $bin 'logo.bin'
    Run-Step "logo $(Get-Sum $bin) 842b2c195e604d958bedbd50361ed67f"
    Remove-Item $bin
    if ($script:damaged) { Stop-Setup "The first logo was damaged and could not be put back. Leave the frame ON and connected, and do not restart it. The saved copy is $saved\resource.img." }
}

Write-Host '4. The map'
$start = "am start -n $app/.MainActivity"
if ($Watch) { $start += " --es watch '$(($Watch -join ',') -replace '[^A-Za-z0-9,-]', '')'" }
if ($Airports) { $start += " --es airports '$(($Airports -join ',') -replace '[^A-Za-z0-9,]', '')'" }
if ($HomePlace) { $start += " --es home '$($HomePlace -replace "[^\w ,.+-]", '')'" }
Ask-Frame $start | Out-Null
Start-Sleep 5
Write-Host '  OK      opened. Restarting the frame to check everything; this takes about a minute.'
Ask-Frame 'sync' | Out-Null
& $adb -s $Device reboot

Write-Host '5. After the restart'
Start-Sleep 15
$up = $false
for ($i = 0; $i -lt 120 -and -not $up; $i++) {
    Start-Sleep 1
    if ((& $adb devices | Out-String) -match "(?m)^$([regex]::Escape($Device))\tdevice") { $up = (Ask-Frame 'getprop sys.boot_completed') -eq '1' }
}
if (-not $up) { Stop-Setup 'The frame has not come back over USB. If the map is on its screen, unplug the cable, plug it in and run this again to finish the checks.' }
Start-Sleep 25  # The map, Wi-Fi and the clock.
Run-Step "check $sum"
Run-Step 'clean'
if ($script:failed) { Write-Host "$($script:failed) step(s) failed, see above. It is safe to run this again." -ForegroundColor Red; exit 1 }
Write-Host 'Done.' -ForegroundColor Green
if (-not $HomePlace) { Write-Host 'If the frame asks for a location, type it on its screen: a ZIP code or a town and state.' }
