# --- Lagerverwaltung Automatischer Deploy (V3) ---
$ErrorActionPreference = "Continue"

Write-Host "`n[1/3] Baue App (Gradle assembleDebug)..." -ForegroundColor Yellow
.\gradlew assembleDebug

if ($LASTEXITCODE -ne 0) {
    Write-Host "Build fehlgeschlagen!" -ForegroundColor Red
    exit
}

Write-Host "[2/3] Installiere neue Version..." -ForegroundColor Yellow
# -r: reinstall, -t: allow test packages (needed for admin apps)
$installResult = adb install -r -t app/build/outputs/apk/debug/app-debug.apk

if ($installResult -like "*Success*") {
    Write-Host "Installation erfolgreich!" -ForegroundColor Green
} else {
    Write-Host "Installationsfehler! Bitte prüfe ob das Handy entsperrt ist und 'USB-Debugging' erlaubt wurde." -ForegroundColor Red
    Write-Host $installResult
    exit
}

Write-Host "[3/3] Prüfe Geräte-Administrator..." -ForegroundColor Yellow
$adminResult = adb shell dpm set-device-owner --user 0 com.example.lagerverwaltung/.MyDeviceAdminReceiver 2>&1

if ($adminResult -like "*Success*") {
    Write-Host "Device Owner wurde neu gesetzt." -ForegroundColor Green
} elseif ($adminResult -like "*already set*") {
    Write-Host "Device Owner ist bereits aktiv. Alles okay!" -ForegroundColor Cyan
} else {
    Write-Host "Hinweis zum Administrator:" -ForegroundColor Yellow
    Write-Host $adminResult
}

Write-Host "`n--- FERTIG: Die App wurde aktualisiert! ---" -ForegroundColor Green
