# Reads the planned port calls of the big cruise lines' ships from CruiseTimetables.com, once, for the flight frames.
# One page at a time with a pause between, two hours for each month. It keeps dates, times and ports only, in one file on the desktop:
#     flight-tracker-schedules.txt
# It stops by itself when the site refuses: on December 31, 2026, it did after 108 pages at one every 7 seconds. Started again, it goes on where it stopped.
param([string]$Site = 'https://www.cruisetimetables.com', [string]$To = '', [int]$Pause = 30, [int]$Most = 0)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
if (-not $To) { $To = Join-Path ([Environment]::GetFolderPath('Desktop')) 'flight-tracker-schedules.txt' }

$ships = @'
carnivaladventure carnivalbreeze carnivalcelebration carnivalconquest carnivaldream carnivalelation carnivalencounter carnivalfirenze carnivalfreedom 
carnivalglory carnivalhorizon carnivaljubilee carnivallegend carnivalliberty carnivalluminosa carnivalmagic carnivalmiracle carnivalpanorama 
carnivalparadise carnivalpride carnivalradiance carnivalspirit carnivalsplendor carnivalsunrise carnivalsunshine carnivalvalor carnivalvenezia 
carnivalvista mardigras adventureoftheseas allureoftheseas anthemoftheseas brillianceoftheseas enchantmentoftheseas exploreroftheseas 
freedomoftheseas grandeuroftheseas harmonyoftheseas iconoftheseas independenceoftheseas jeweloftheseas legendoftheseas libertyoftheseas 
marineroftheseas navigatoroftheseas oasisoftheseas odysseyoftheseas ovationoftheseas quantumoftheseas radianceoftheseas rhapsodyoftheseas 
serenadeoftheseas spectrumoftheseas staroftheseas symphonyoftheseas utopiaoftheseas visionoftheseas voyageroftheseas wonderoftheseas norwegianaqua 
norwegianbliss norwegianbreakaway norwegiandawn norwegianencore norwegianepic norwegianescape norwegiangem norwegiangetaway norwegianjade 
norwegianjewel norwegianjoy norwegianluna norwegianpearl norwegianprima norwegianspirit norwegianstar norwegiansun norwegianviva prideofamerica 
mscarmonia mscbellissima mscdivina msceuribia mscfantasia mscgrandiosa msclirica mscmagnifica mscmeraviglia mscmusica mscopera mscorchestra mscpoesia 
mscpreziosa mscseascape mscseashore mscseaside mscseaview mscsinfonia mscsplendida mscvirtuosa mscworldamerica mscworldasia mscworldeuropa 
caribbeanprincess coralprincess crownprincess diamondprincess discoveryprincess emeraldprincess enchantedprincess grandprincess islandprincess 
majesticprincess regalprincess royalprincess rubyprincess sapphireprincess skyprincess starprincess sunprincess celebrityapex celebrityascent 
celebritybeyond celebrityconstellation celebrityeclipse celebrityedge celebrityequinox celebrityinfinity celebritymillennium celebrityreflection 
celebritysilhouette celebritysolstice celebritysummit celebrityxcel disneyadventure disneydestiny disneydream disneyfantasy disneymagic 
disneytreasure disneywish disneywonder eurodam koningsdam nieuwamsterdam nieuwstatendam noordam oosterdam rotterdam volendam westerdam zaandam 
zuiderdam costadeliziosa costadiadema costafascinosa costafavolosa costapacifica costaserena costasmeralda costatoscana aidabella aidablu aidacosma 
aidadiva aidaluna aidamar aidanova aidaperla aidaprima aidasol aidastella meinschiff1 meinschiff2 meinschiff3 meinschiff4 meinschiff5 meinschiff6 
meinschiff7 meinschiffflow meinschiffrelax arcadia arvia aurora azura britannia iona ventura queenanne queenelizabeth queenmary2 queenvictoria 
brilliantlady resilientlady scarletlady valiantlady margaritavilleatseabeachcomber margaritavilleatseaislander margaritavilleatseaparadise
'@ -split '\s+' | Where-Object { $_ }

$english = [Globalization.CultureInfo]::InvariantCulture
$thisMonth = Get-Date -Day 1
if ((Get-Date).Day -ge 31) { $thisMonth = $thisMonth.AddMonths(1) }   # On the last day of a month nothing of it is left to read.
$months = @(0, 1) | ForEach-Object { $thisMonth.AddMonths($_).ToString('MMMyyyy', $english).ToLower() }
$utf8 = New-Object Text.UTF8Encoding $false

$had = @{}
if (Test-Path $To) { foreach ($l in [IO.File]::ReadAllLines($To, $utf8)) { $f = $l -split "`t"; if ($f[0] -eq 'PAGE') { $had["$($f[1]) $($f[2])"] = $true } } }
else { [IO.File]::WriteAllText($To, "# Planned calls from CruiseTimetables.com, read $((Get-Date).ToString('yyyy-MM-dd'))`n", $utf8) }

$all = $ships.Count * $months.Count
$n = 0; $asked = 0; $found = 0; $bad = 0; $why = ''
foreach ($month in $months) {
    foreach ($ship in $ships) {
        $n++
        if ($had["$ship $month"]) { continue }
        if ($Most -gt 0 -and $asked -ge $Most) { $why = 'as many as were asked for'; break }
        if ($asked -gt 0) { Start-Sleep -Milliseconds ($Pause * 1000 + (Get-Random -Maximum ($Pause * 400 + 1))) }
        $asked++
        $code = 0; $page = ''
        try {
            $r = Invoke-WebRequest -Uri "$Site/cruiseson$ship-$month.html" -UserAgent 'FlightFrame-schedule-reader/1.0' -UseBasicParsing -TimeoutSec 60
            $code = [int]$r.StatusCode; $page = [string]$r.Content
        } catch { if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode } }

        if (@(401, 403, 429, 451, 503) -contains $code) { $why = "the site refused (answer $code). Please don't start it again today"; break }
        $lines = New-Object Collections.Generic.List[string]
        if ($code -eq 200) {
            foreach ($m in [regex]::Matches($page, '(?s)Cruise Itinerary</b>(.*?)</div>')) {
                $before = $page.LastIndexOf('From <b>', $m.Index)
                if ($before -lt 0) { continue }
                $begin = [regex]::Match($page.Substring($before, [Math]::Min(80, $m.Index - $before)), '[A-Z][a-z]{2}, ([A-Z][a-z]{2} \d{1,2}, \d{4})').Groups[1].Value
                $calls = [regex]::Matches(($m.Groups[1].Value -replace '<[^>]*>', ' ' -replace '&nbsp;', ' ' -replace '\s+', ' '), '([^;()]*(?:\([^();]*\)[^;()]*)*?)\(([A-Z][a-z]{2} \d{1,2}(?: [^()]*)?)\)')
                $list = @($calls | ForEach-Object { ($_.Groups[1].Value -replace '^[\s:;]+|\s+$', '') + ' (' + $_.Groups[2].Value.Trim() + ')' })
                if ($begin -and $list.Count) { $lines.Add("TRIP`t$ship`t$begin`t" + ($list -join '; ')) }
            }
        }
        if ($code -eq 200 -or $code -eq 404) {
            $bad = 0; $found += $lines.Count
            $lines.Insert(0, "PAGE`t$ship`t$month`t$code`t$($lines.Count)")
            [IO.File]::AppendAllText($To, (($lines -join "`n") + "`n"), $utf8)
            Write-Host ("{0} of {1}  {2} {3}: {4} cruises" -f $n, $all, $ship, $month, ($lines.Count - 1))
        } else {
            $bad++
            Write-Host "$n of $all  $ship ${month}: no answer"
            if ($bad -ge 3) { $why = 'three pages in a row gave no answer. Check the internet and start it again'; break }
        }
    }
    if ($why) { break }
}
Write-Host ''
if ($why) { Write-Host "Stopped: $why." } else { Write-Host 'Finished.' }
Write-Host "$found new cruises. The file is $To"
