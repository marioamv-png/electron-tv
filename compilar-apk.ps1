# Script para compilar el APK de Electron TV (Android TV / Smart TV)
# Uso:
#   .\compilar-apk.ps1
#   .\compilar-apk.ps1 -TvIp 192.168.1.50   (compila e instala por Wi-Fi en el Smart TV)

param(
    [string]$TvIp = ""
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

Write-Host "=== Electron TV v1.1.1 (Mario Muñoz) — Compilador APK ===" -ForegroundColor Magenta

# 1. Verificar JDK 17+
$javaCmd = Get-Command java -ErrorAction SilentlyContinue
if (-not $javaCmd) {
    $localJdk = Get-ChildItem "C:\Users\mario\.android-tools\jdk17" -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
    $studioJbr = "C:\Program Files\Android\Android Studio\jbr"
    if ($localJdk -and (Test-Path "$($localJdk.FullName)\bin\java.exe")) {
        $env:JAVA_HOME = $localJdk.FullName
        $env:PATH = "$($localJdk.FullName)\bin;$env:PATH"
    } elseif (Test-Path "$studioJbr\bin\java.exe") {
        $env:JAVA_HOME = $studioJbr
        $env:PATH = "$studioJbr\bin;$env:PATH"
    } else {
        Write-Host "No se encontró JDK 17. Instala Eclipse Temurin 17 o Android Studio." -ForegroundColor Yellow
        Write-Host "Comando rápido con winget: winget install EclipseAdoptium.Temurin.17.JDK" -ForegroundColor Cyan
        exit 1
    }
}

# 2. Verificar Android SDK
if (-not $env:ANDROID_HOME) {
    $defaultSdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
    if (Test-Path $defaultSdk) {
        $env:ANDROID_HOME = $defaultSdk
    } else {
        Write-Host "No se encontró Android SDK. Puedes instalarlo con Android Studio o Android CLI:" -ForegroundColor Yellow
        Write-Host '  curl -fsSL https://dl.google.com/android/cli/latest/windows_x86_64/install.cmd -o "%TEMP%\i.cmd" && "%TEMP%\i.cmd"' -ForegroundColor Cyan
        Write-Host "  android sdk install platforms/android-35 build-tools/35.0.0 platform-tools" -ForegroundColor Cyan
        exit 1
    }
}

# Escribir local.properties con la ruta del SDK
$escapedSdk = $env:ANDROID_HOME.Replace("\", "\\").Replace(":", "\:")
Set-Content -Path (Join-Path $PSScriptRoot "local.properties") -Value "sdk.dir=$escapedSdk" -Encoding ASCII

# 3. Compilar con Gradle o gradle wrapper
$localGradle = "C:\Users\mario\.android-tools\gradle\gradle-8.9\bin\gradle.bat"
if (Test-Path ".\gradlew.bat") {
    .\gradlew.bat assembleDebug
} elseif (Test-Path $localGradle) {
    & $localGradle assembleDebug
} elseif (Get-Command gradle -ErrorAction SilentlyContinue) {
    gradle assembleDebug
} else {
    Write-Host "Abre esta carpeta en Android Studio (o instala Gradle 8.9) y ejecuta 'assembleDebug'." -ForegroundColor Yellow
    exit 1
}

$apkPath = Join-Path $PSScriptRoot "app\build\outputs\apk\debug\app-debug.apk"
if (Test-Path $apkPath) {
    Write-Host "`nAPK generado con éxito:" -ForegroundColor Green
    Write-Host "  $apkPath" -ForegroundColor White

    if ($TvIp -ne "") {
        $adb = Join-Path $env:ANDROID_HOME "platform-tools\adb.exe"
        if (Test-Path $adb) {
            Write-Host "`nConectando con Smart TV en $TvIp:5555..." -ForegroundColor Cyan
            & $adb connect "${TvIp}:5555"
            & $adb -s "${TvIp}:5555" install -r $apkPath
            Write-Host "Instalado en Smart TV. ¡Búscalo como 'Electron' en tus apps de Android TV!" -ForegroundColor Green
        }
    }
}
