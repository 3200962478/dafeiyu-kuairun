$ErrorActionPreference = 'Stop'
$sdk = 'E:\Android\Sdk'
$bt  = "$sdk\build-tools\36.1.0"
$jar = "$sdk\platforms\android-36\android.jar"
$env:JAVA_HOME = 'E:\AndroidStudio\jbr'
$jdk = $env:JAVA_HOME
$root = 'E:\dsh\phone'
$build = "$root\build"
$VERCODE = '19'
$VERNAME = '1.1.7'

foreach ($d in @("$build\gen", "$build\classes", "$build\dex")) {
    New-Item -ItemType Directory -Force -Path $d | Out-Null
}
Get-ChildItem "$build\classes" -Recurse -File -ErrorAction SilentlyContinue | Remove-Item -Force
Remove-Item "$build\gen\*" -Recurse -Force -ErrorAction SilentlyContinue

# java 源码去掉 BOM
Get-ChildItem "$root\src" -Recurse -Filter *.java | ForEach-Object {
    $bytes = [System.IO.File]::ReadAllBytes($_.FullName)
    if ($bytes.Length -ge 3 -and $bytes[0] -eq 0xEF -and $bytes[1] -eq 0xBB -and $bytes[2] -eq 0xBF) {
        [System.IO.File]::WriteAllBytes($_.FullName, $bytes[3..($bytes.Length - 1)])
        Write-Host ("  strip BOM: " + $_.Name)
    }
}

Write-Host '[1/6] aapt2 compile'
& "$bt\aapt2.exe" compile --dir "$root\res" -o "$build\res.zip"
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile failed' }

Write-Host '[2/6] aapt2 link'
& "$bt\aapt2.exe" link -o "$build\base.apk" -I $jar --manifest "$root\AndroidManifest.xml" "$build\res.zip" -A "$root\assets" --java "$build\gen" --min-sdk-version 26 --target-sdk-version 29 --version-code $VERCODE --version-name $VERNAME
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

Write-Host '[5/6] package + fix asset names + zipalign'
Copy-Item "$build\base.apk" "$build\unsigned.apk" -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$build\unsigned.apk", 'Update')
$entry = $zip.GetEntry('classes.dex')
if ($entry) { $entry.Delete() }
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$build\dex\classes.dex", 'classes.dex') | Out-Null
$zip.Dispose()

# aapt2 在 Windows 上会把 assets 子目录写成反斜杠，统一改成正斜杠
$in = "$build\unsigned.apk"; $fixed = "$build\unsigned-fixed.apk"
Remove-Item $fixed -ErrorAction SilentlyContinue
$srcZip = [System.IO.Compression.ZipFile]::OpenRead($in)
$dstZip = [System.IO.Compression.ZipFile]::Open($fixed, [System.IO.Compression.ZipArchiveMode]::Create)
foreach ($e in $srcZip.Entries) {
    $name = $e.FullName.Replace('\', '/')
    $ne = $dstZip.CreateEntry($name, [System.IO.Compression.CompressionLevel]::Optimal)
    $ne.LastWriteTime = $e.LastWriteTime
    $s = $e.Open(); $t = $ne.Open(); $s.CopyTo($t); $t.Dispose(); $s.Dispose()
}
$srcZip.Dispose(); $dstZip.Dispose()

& "$bt\zipalign.exe" -f -p 4 "$build\unsigned-fixed.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

Write-Host '[6/6] apksigner'
& "$bt\apksigner.bat" sign --ks "E:\dsh\phone\release.keystore" --ks-pass pass:dafeiyu2026 --key-pass pass:dafeiyu2026 --ks-key-alias dafeiyu --out "$build\app-release.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'apksigner failed' }

& "$bt\apksigner.bat" verify "$build\app-release.apk"
Write-Host ('OK -> ' + [math]::Round((Get-Item "$build\app-release.apk").Length / 1MB, 2) + ' MB')
