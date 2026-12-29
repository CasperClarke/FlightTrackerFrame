<#
Installs Flight Frame on a photo frame connected by USB (or already connected with "adb connect").

  .\install.ps1 -Check                    Only looks at the frame. Changes nothing.
  .\install.ps1                           Installs the app, opens it, and lets it open itself at startup.
  .\install.ps1 -Watch N14544,N123AB      Also sets the tail numbers to watch for (replaces the list on the frame).
  .\install.ps1 -Airports ORD,MDW          Also sets the airports to watch, up to 4 (replaces the list on the frame).
  .\install.ps1 -HomePlace "41.97,-87.90,Chicago"
  .\install.ps1 -MakeHome                 Also makes it the frame's home app. Only if opening at startup isn't enough.
  .\install.ps1 -Undo                     Removes the app. The photo frame is as it was.
  -LocalApp                               Installs build\flight-frame.apk, made by build.ps1, instead of the newest published version.
  -Device <serial>                        Needed when more than one device is connected. See "adb devices".
#>
param([switch]$Check, [switch]$MakeHome, [switch]$Undo, [switch]$LocalApp, [string[]]$Watch, [string[]]$Airports, [string]$HomePlace, [string]$Device)
. (Join-Path (Join-Path $PSScriptRoot 'setup') 'common.ps1')
$adb = Find-Adb

$found = @(Get-Devices)
Assert-Ready $found $Device
if (-not $Device) {
    $ready = @($found | Where-Object { $_.State -eq 'device' } | ForEach-Object { $_.Serial })
    if (@($ready | Select-Object -Unique).Count -lt $ready.Count) { Stop-Setup 'Two connected devices have the same serial number, so they cannot be told apart. Connect one at a time.' }
    if ($ready.Count -gt 1) { Stop-Setup "More than one device is connected: $($ready -join ', '). Choose the frame with -Device." }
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
    $gone = $LASTEXITCODE
    # setup.ps1 switched Frameo off. Without it there would be nothing left to show.
    $on = & $adb -s $Device shell "su 0 pm enable net.frameo.frame || pm enable net.frameo.frame" | Out-String
    if ($on -match 'new state: (enabled|default)') { Write-Host 'Frameo is switched on. Restart the frame.' }
    exit $gone
}
Install-App $Device (Get-App -LocalApp:$LocalApp)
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
