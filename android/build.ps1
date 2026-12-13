$ErrorActionPreference = 'Stop'
$sdk = 'E:\Android\Sdk'
$bt  = "$sdk\build-tools\36.1.0"
$jar = "$sdk\platforms\android-36\android.jar"
$env:JAVA_HOME = 'E:\AndroidStudio\jbr'
$jdk = $env:JAVA_HOME
$root = 'E:\dsh\phone'
$build = "$root\build"

foreach ($d in @("$build\gen", "$build\classes", "$build\dex")) {
    New-Item -ItemType Directory -Force -Path $d | Out-Null
}
Get-ChildItem "$build\classes" -Recurse -File -ErrorAction SilentlyContinue | Remove-Item -Force
Remove-Item "$build\gen\*" -Recurse -Force -ErrorAction SilentlyContinue

Write-Host '[1/6] aapt2 compile'
& "$bt\aapt2.exe" compile --dir "$root\res" -o "$build\res.zip"
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile failed' }

Write-Host '[2/6] aapt2 link'
& "$bt\aapt2.exe" link -o "$build\base.apk" -I $jar --manifest "$root\AndroidManifest.xml" "$build\res.zip" -A "$root\assets" --java "$build\gen" --min-sdk-version 26 --target-sdk-version 34 --version-code 8 --version-name 1.0.8
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

Write-Host '[3/6] javac'
$srcs = @(Get-ChildItem "$root\src" -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$gen  = @(Get-ChildItem "$build\gen" -Recurse -Filter *.java | ForEach-Object { $_.FullName })
& "$jdk\bin\javac.exe" -encoding UTF-8 --release 8 -nowarn -classpath $jar -d "$build\classes" $srcs $gen
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

Write-Host '[4/6] d8'
$classes = @(Get-ChildItem "$build\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName })
& "$bt\d8.bat" --release --lib $jar --min-api 26 --output "$build\dex" $classes
if ($LASTEXITCODE -ne 0) { throw 'd8 failed' }

Write-Host '[5/6] package + zipalign'
Copy-Item "$build\base.apk" "$build\unsigned.apk" -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$build\unsigned.apk", 'Update')
$entry = $zip.GetEntry('classes.dex')
if ($entry) { $entry.Delete() }
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$build\dex\classes.dex", 'classes.dex') | Out-Null
$zip.Dispose()
& "$bt\zipalign.exe" -f -p 4 "$build\unsigned.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

Write-Host '[6/6] apksigner'
& "$bt\apksigner.bat" sign --ks "$env:USERPROFILE\.android\debug.keystore" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey --out "$build\app-release.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'apksigner failed' }

& "$bt\apksigner.bat" verify "$build\app-release.apk"
Copy-Item "$build\app-release.apk" "$build\大肥鱼快跑-v1.0.8.apk" -Force
Write-Host ('OK -> ' + [math]::Round((Get-Item "$build\大肥鱼快跑-v1.0.8.apk").Length / 1MB, 2) + ' MB')
