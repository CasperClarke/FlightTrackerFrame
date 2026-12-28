<#
Installs Flight Frame on a photo frame connected by USB (or already connected with "adb connect").

  .\install.ps1 -Check                    Only looks at the frame. Changes nothing.
  .\install.ps1                           Installs the app, opens it, and lets it open itself at startup.
  .\install.ps1 -Watch N14544,N123AB      Also sets the tail numbers to watch for (replaces the list on the frame).
  .\install.ps1 -Airports ORD,MDW          Also sets the airports to watch, up to 4 (replaces the list on the frame).
  .\install.ps1 -HomePlace "41.97,-87.90,Chicago"
  .\install.ps1 -MakeHome                 Also makes it the frame's home app. Only if opening at startup isn't enough.
  .\install.ps1 -Undo                     Removes the app. The photo frame is as it was.
  -Device <serial>                        Needed when more than one device is connected. See "adb devices".
#>
param([switch]$Check, [switch]$MakeHome, [switch]$Undo, [string[]]$Watch, [string[]]$Airports, [string]$HomePlace, [string]$Device)
$ErrorActionPreference = 'Stop'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$adb = "$sdk\platform-tools\adb.exe"
$app = 'com.flightframe'

$found = @(& $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match '\S' })
if ($found -match 'unauthorized') {
    Write-Host 'The frame has not allowed this computer yet. Accept the message on its screen. If there is none, turn ADB access off and on in Frameo with the cable plugged in.'
}
$ready = @($found | Where-Object { $_ -match '\tdevice' } | ForEach-Object { ($_ -split '\t')[0] })
if (-not $Device) {
    if ($ready.Count -eq 0) { Write-Host 'No frame found. Use a USB-A to USB-C data cable, and turn on Frameo Settings > About > Beta Program > ADB access.'; exit 1 }
    if ($ready.Count -gt 1) { Write-Host "More than one device is connected: $($ready -join ', '). Choose the frame with -Device."; exit 1 }
    $Device = $ready[0]
}
function Prop($name) { (& $adb -s $Device shell getprop $name | Out-String).Trim() }
$api = [int](Prop 'ro.build.version.sdk')
$model = Prop 'ro.product.model'
Write-Host "Device:   $Device"
Write-Host "Model:    $(Prop 'ro.product.manufacturer') $model ($(Prop 'ro.board.platform'))"
Write-Host "Android:  $(Prop 'ro.build.version.release') (API $api)"
Write-Host "Firmware: $(Prop 'ro.build.display.id')"
Write-Host "Screen:   $((& $adb -s $Device shell wm size | Out-String).Trim() -replace '\s+', ' ')"
if ($api -lt 23) { Write-Host 'Flight Frame needs Android 6 or newer.'; exit 1 }
if ($Check) { exit 0 }

if ((Read-Host "Go ahead on '$model'? (y/n)") -ne 'y') { exit 0 }
if ($Undo) {
    # Android won't remove the app while it is allowed to update itself (setup.ps1), so it gives that up first.
    & $adb -s $Device shell am start -n "$app/.MainActivity" --ez release true | Out-Null
    Start-Sleep 5
    & $adb -s $Device uninstall $app
    exit $LASTEXITCODE
}
$apk = Join-Path $PSScriptRoot 'build\flight-frame.apk'
if (-not (Test-Path $apk)) { & (Join-Path $PSScriptRoot 'build.ps1') }
& $adb -s $Device install -r $apk
if ($LASTEXITCODE -ne 0) { exit 1 }
& $adb -s $Device shell appops set $app SYSTEM_ALERT_WINDOW allow  # The way back to the map from other apps; from Android 10, also opening at startup.
if ($MakeHome) {
    & $adb -s $Device shell pm enable "$app/.HomeAlias"
    if ($api -ge 24) { & $adb -s $Device shell cmd package set-home-activity "$app/.HomeAlias" }
    else { Write-Host 'Press Home on the frame, choose Flight Frame, then Always.' }
}
$start = "am start -n $app/.MainActivity"
if ($Watch) { $start += " --es watch '$(($Watch -join ',') -replace '[^A-Za-z0-9,-]', '')'" }
if ($Airports) { $start += " --es airports '$(($Airports -join ',') -replace '[^A-Za-z0-9,]', '')'" }
if ($HomePlace) { $start += " --es home '$($HomePlace -replace "[^\w ,.+-]", '')'" }
& $adb -s $Device shell $start
Write-Host 'Done. Restart the frame once to check that the map opens by itself.'
