# Builds build\flight-frame.apk with the Android SDK command line tools. No Gradle; the one library is in libs\.
$ErrorActionPreference = 'Stop'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$bt = "$sdk\build-tools\35.0.0"; $jar = "$sdk\platforms\android-35\android.jar"
# Conscrypt (Apache 2), unpacked from conscrypt-android-2.10.0.aar on Maven Central.
$conscrypt = "libs\conscrypt-2.10.0.jar"
function Assert-Ok($step) { if ($LASTEXITCODE -ne 0) { throw "$step failed ($LASTEXITCODE)" } }
Set-Location $PSScriptRoot
if (Test-Path build) { Remove-Item build -Recurse -Force }
New-Item -ItemType Directory build\res, build\classes, build\dex | Out-Null
& "$bt\aapt2.exe" compile --dir res -o build\res; Assert-Ok 'aapt2 compile'
& "$bt\aapt2.exe" link -o build\base.apk -I $jar --manifest AndroidManifest.xml -A assets @(Get-ChildItem build\res -Filter *.flat | ForEach-Object FullName); Assert-Ok 'aapt2 link'
$src = Get-ChildItem src -Recurse -Filter *.java | ForEach-Object FullName
& javac -nowarn -Xlint:-options --release 8 -encoding UTF-8 -cp "$jar;$conscrypt" -d build\classes @src; Assert-Ok 'javac'
& "$env:JAVA_HOME\bin\jar.exe" cf build\classes.jar -C build\classes .; Assert-Ok 'jar'
& "$bt\d8.bat" --release --min-api 23 --lib $jar --output build\dex build\classes.jar $conscrypt; Assert-Ok 'd8'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$z = [IO.Compression.ZipFile]::Open((Resolve-Path build\base.apk), 'Update')
# aapt2 on Windows writes a folder in assets with a backslash, and Android then can't open what is in it. So assets has no folders.
if ($z.Entries | Where-Object { $_.FullName.Contains('\') }) { $z.Dispose(); throw 'assets must not have folders: Android would not find the files in them' }
[void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($z, (Resolve-Path build\dex\classes.dex), 'classes.dex')
Get-ChildItem libs\lib -Recurse -Filter *.so | ForEach-Object {
    [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($z, $_.FullName, "lib/$($_.Directory.Name)/$($_.Name)")
}
$z.Dispose()
& "$bt\zipalign.exe" -f 4 build\base.apk build\aligned.apk; Assert-Ok 'zipalign'
# Keep debug.keystore: updates only install over a copy signed with the same key.
if (-not (Test-Path debug.keystore)) {
    & "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -keystore debug.keystore -storepass android -keypass android -alias key -dname 'CN=FlightFrame' -keyalg RSA -keysize 2048 -validity 10000
}
& "$bt\apksigner.bat" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out build\flight-frame.apk build\aligned.apk; Assert-Ok 'apksigner'
"Built $(Resolve-Path build\flight-frame.apk)"
