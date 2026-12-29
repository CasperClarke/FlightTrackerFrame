<#
Turns a new frame of the same model (DPF102, Android 6.0.1) into a Flight Frame, from start to finish.

First, on the frame: join Wi-Fi, then Settings > About > Beta Program > ADB access. Connect it with a USB-A to USB-C data cable.

  .\setup.ps1                                        Everything. About 4 minutes, with one restart.
  .\setup.ps1 -HomePlace "41.97,-87.90,Chicago"      Also sets the home location, so nothing has to be typed on the frame.
  .\setup.ps1 -Watch N14544,N123AB -Airports ORD,PWK Also sets the tail numbers and airports to watch.
  .\setup.ps1 -Check                                 Only looks at the frame. Changes nothing.
  -KeepFirstLogo             Leaves the still logo that shows before Android starts.
  -TimeZone America/Chicago  When it isn't this computer's.
  -Local                     Installs build\flight-frame.apk, made by build.ps1, instead of the newest published version.
  -Device <serial>           Needed when more than one device is connected. See "adb devices".

The app is the newest published one, downloaded from GitHub. Nothing has to be built.
Several frames: one after the other, each with its own run.
It can be run again on the same frame. The maker's startup pictures are kept in boot\saved\<serial>.
#>
param([switch]$Check, [switch]$KeepFirstLogo, [switch]$Yes, [switch]$Local, [string[]]$Watch, [string[]]$Airports, [string]$HomePlace, [string]$TimeZone, [string]$Device)
. (Join-Path (Join-Path $PSScriptRoot 'setup') 'common.ps1')
$adb = Find-Adb
$there = '/data/local/tmp/ff'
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
function Get-Sum($path) { (Get-FileHash $path -Algorithm MD5).Hash.ToLower() }

# Which frame
$found = @(Get-Devices)
Assert-Ready $found $Device
if (-not $Device) {
    # Phones on the network can be listed too. Only frames of this model count.
    $ready = @($found | Where-Object { $_.State -eq 'device' } | ForEach-Object { $_.Serial })
    if (@($ready | Select-Object -Unique).Count -lt $ready.Count) { Stop-Setup 'Two connected devices have the same serial number, so they cannot be told apart. Connect one at a time.' }
    $frames = @($ready | Where-Object { (& $adb -s $_ shell getprop ro.product.model | Out-String).Trim() -eq 'DPF102' })
    if ($frames.Count -gt 1) { Stop-Setup "More than one frame is connected: $($frames -join ', '). Connect one at a time, or choose one with -Device." }
    # Another model goes on to the check below, which says what it is.
    if ($frames.Count -eq 0 -and $ready.Count -gt 1) { Stop-Setup "None of the connected devices is a DPF102: $($ready -join ', '). Look at one with -Check -Device." }
    $Device = if ($frames.Count) { $frames[0] } else { $ready[0] }
}
$model = Ask-Frame 'getprop ro.product.model'
$api = Ask-Frame 'getprop ro.build.version.sdk'
$firmware = Ask-Frame 'getprop ro.build.fingerprint'
Write-Host "Frame $Device`: $model, Android $(Ask-Frame 'getprop ro.build.version.release')"
Write-Host "Firmware: $firmware"
if ($model -ne 'DPF102' -or $api -ne '23') { Stop-Setup "This was made for a DPF102 with Android 6.0.1 (API 23). This one is a $(Ask-Frame 'getprop ro.product.manufacturer') $model with Android $(Ask-Frame 'getprop ro.build.version.release') (API $api). Nothing was changed. Send these lines to whoever looks after the app." }
if ((Ask-Frame 'su 0 id') -notmatch 'uid=0') { Stop-Setup 'This frame does not allow root over USB. Nothing was changed. install.ps1 puts just the app on it.' }
if ($firmware -notmatch 'MXC89K/user\.thzy\.20250825') { Write-Host 'Its firmware is a different version from the frame this was tested on. The checks below will show whether each step worked.' -ForegroundColor Yellow }
$id = Ask-Frame 'settings get secure android_id'
$wifi = Ask-Frame 'cat /sys/class/net/wlan0/address'
if ($wifi -notmatch '^([0-9a-f]{2}:){5}[0-9a-f]{2}$' -or $wifi -eq '00:00:00:00:00:00') { $wifi = '' }
$online = (Ask-Frame 'ping -c 1 -W 5 1.1.1.1 >/dev/null 2>&1 && echo yes') -eq 'yes' -or (Ask-Frame 'ip addr show wlan0') -match '\binet \d'
if ($Check) {
    $have = Get-Installed $Device
    Write-Host "Wi-Fi address: $wifi"
    Write-Host "Flight Frame: $(if ($have) { "version $have" } else { 'not installed' })"
    Write-Host "On Wi-Fi: $(if ($online) { 'yes' } else { 'no. Join Wi-Fi on the frame before setting it up' })"
    Compare-Frame $Device $id $wifi | Out-Null
    Write-Host 'It is the right model, with root. Nothing was changed.'
    exit 0
}
if (-not $online) { Stop-Setup 'The frame is not on Wi-Fi. Join it on the frame first, then run this again. Nothing was changed.' }
if (-not $Yes -and (Read-Host 'Set up this frame? Frameo will be switched off, and its startup pictures replaced. (y/n)') -ne 'y') { exit 0 }

$new = Get-App -Local:$Local  # Before anything changes on the frame.
$shared = Compare-Frame $Device $id $wifi -Keep
$had = Get-Installed $Device

if (-not $TimeZone) {
    $TimeZone = @{ 'Eastern Standard Time' = 'America/New_York'; 'US Eastern Standard Time' = 'America/Indiana/Indianapolis'; 'Central Standard Time' = 'America/Chicago'
        'Mountain Standard Time' = 'America/Denver'; 'US Mountain Standard Time' = 'America/Phoenix'; 'Pacific Standard Time' = 'America/Los_Angeles'
        'Alaskan Standard Time' = 'America/Anchorage'; 'Hawaiian Standard Time' = 'Pacific/Honolulu' }[(Get-TimeZone).Id]
}
if ($TimeZone -notmatch '^[A-Za-z_]+(/[A-Za-z_]+)+$') { $TimeZone = '-' }

Write-Host '1. The app'
Install-App $Device $new

Write-Host '2. Settings, and the other apps off'
Ask-Frame "mkdir -p $there" | Out-Null
Send-File (Join-Path $PSScriptRoot 'setup\frame.sh') 'frame.sh'
Run-Step "apps $TimeZone"
Run-Step 'access'

Write-Host '3. Startup pictures'
# By serial number alone, as older copies are, unless another frame has the same one. Never saved again once replaced.
$saved = Join-Path $PSScriptRoot "boot\saved\$($Device -replace '[^\w.-]', '_')"
if ($shared -and $wifi -and -not ($had -and (Test-Path "$saved\resource.img") -and -not (Test-Path "$saved-$($wifi -replace ':')"))) { $saved += "-$($wifi -replace ':')" }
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
$animation = Join-Path $PSScriptRoot 'boot\bootanimation.zip'
$sum = Get-Sum $animation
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
Write-Host "Done. Version $(Get-Installed $Device) is on it. For another frame, unplug this one, plug that one in and run this again." -ForegroundColor Green
Write-Host 'Newer versions and liveries arrive by themselves.'
if (-not $HomePlace) { Write-Host 'If the frame asks for a location, type it on its screen: a ZIP code or a town and state.' }
