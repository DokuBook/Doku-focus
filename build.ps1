# SDK-only Windows build. Run in PowerShell from the project directory.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Run([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Command failed: $Program ($LASTEXITCODE)" }
}
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk) { throw 'Set ANDROID_HOME to the Android SDK path.' }
$bt = Join-Path $sdk 'build-tools\35.0.0'
$androidJar = Join-Path $sdk 'platforms\android-35\android.jar'
if (-not (Test-Path $androidJar) -or -not (Test-Path (Join-Path $bt 'aapt2.exe'))) {
    throw 'Install Android SDK platform 35 and Build Tools 35.0.0.'
}
if ($env:JAVA_HOME) { $env:Path = "$env:JAVA_HOME\bin;$env:Path" }
Get-Command javac,jar,keytool -ErrorAction Stop | Out-Null
$tmp = Join-Path ([System.IO.Path]::GetTempPath()) ("nice-try-" + [guid]::NewGuid().ToString())
$gen = Join-Path $tmp 'gen'; $classes = Join-Path $tmp 'classes'; $dex = Join-Path $tmp 'dex'
$manifest = Join-Path $tmp 'AndroidManifest.xml'; $resZip = Join-Path $tmp 'res.zip'
$base = Join-Path $tmp 'base.apk'; $classesJar = Join-Path $tmp 'classes.jar'; $aligned = Join-Path $tmp 'aligned.apk'
$dist = Join-Path $PSScriptRoot 'dist'; $apk = Join-Path $dist 'doku-focus-debug.apk'
$androidDir = Join-Path $HOME '.android'; $key = Join-Path $androidDir 'doku-focus-debug.keystore'
try {
    New-Item -ItemType Directory -Force -Path $gen,$classes,$dex,$dist,$androidDir | Out-Null
    $xml = [IO.File]::ReadAllText((Join-Path $PSScriptRoot 'app\src\main\AndroidManifest.xml')).Replace('<manifest ', '<manifest package="io.dokubook.focus" ')
    [IO.File]::WriteAllText($manifest,$xml,(New-Object System.Text.UTF8Encoding($false)))
    Run (Join-Path $bt 'aapt2.exe') @('compile','--dir','app\src\main\res','-o',$resZip)
    Run (Join-Path $bt 'aapt2.exe') @('link','-I',$androidJar,'--manifest',$manifest,'--java',$gen,'--min-sdk-version','26','--target-sdk-version','35','--version-code','3','--version-name','0.3.0','-o',$base,$resZip)
    $sources = @(Get-ChildItem 'app\src\main\java',$gen -Recurse -Filter '*.java' | ForEach-Object {$_.FullName})
    Run 'javac' (@('-encoding','UTF-8','-source','17','-target','17','-cp',$androidJar,'-d',$classes) + $sources)
    Run 'jar' @('cf',$classesJar,'-C',$classes,'.')
    Run (Join-Path $bt 'd8.bat') @('--min-api','26','--lib',$androidJar,'--output',$dex,$classesJar)
    Run 'jar' @('uf',$base,'-C',$dex,'classes.dex')
    Run (Join-Path $bt 'zipalign.exe') @('-f','-p','4',$base,$aligned)
    if (-not (Test-Path $key)) {
        Run 'keytool' @('-genkeypair','-keystore',$key,'-storepass','android','-keypass','android','-alias','nicetrydebug','-keyalg','RSA','-keysize','2048','-validity','10000','-dname','CN=Doku Focus Debug,O=Local Development,C=XX')
    }
    Run (Join-Path $bt 'apksigner.bat') @('sign','--ks',$key,'--ks-key-alias','nicetrydebug','--ks-pass','pass:android','--key-pass','pass:android','--out',$apk,$aligned)
    Run (Join-Path $bt 'apksigner.bat') @('verify','--verbose',$apk)
    Write-Host "APK: $apk"
} finally {
    if (Test-Path $tmp) { Remove-Item -Recurse -Force -LiteralPath $tmp }
}
