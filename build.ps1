# Сборка плагина без установленного Maven — нужна только Java 17+
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

if (-not $env:JAVA_HOME) {
    $java = Get-Command java -ErrorAction SilentlyContinue
    if ($java) {
        $env:JAVA_HOME = (Split-Path (Split-Path $java.Source))
    }
}
if (-not $env:JAVA_HOME) {
    Write-Host "Установите Java 17+ (Temurin): https://adoptium.net/" -ForegroundColor Red
    exit 1
}

if (-not (Test-Path ".\mvnw.cmd")) {
    Write-Host "Ошибка: mvnw.cmd не найден. Переустановите Maven Wrapper." -ForegroundColor Red
    exit 1
}

Write-Host "Сборка MiniPetTamer (Maven скачается автоматически)..." -ForegroundColor Cyan
& .\mvnw.cmd package -DskipTests

if ($LASTEXITCODE -eq 0) {
    $jar = Get-ChildItem ".\target\MiniPetTamer-*.jar" | Where-Object { $_.Name -notmatch "original" } | Select-Object -First 1
    Write-Host ""
    Write-Host "Готово! Скопируйте на сервер:" -ForegroundColor Green
    Write-Host $jar.FullName
} else {
    Write-Host "Сборка не удалась (код $LASTEXITCODE)" -ForegroundColor Red
    exit $LASTEXITCODE
}
