@echo off
chcp 65001 >nul
setlocal
title Анти-Макан — Установщик на Android ГУ

echo ==========================================
echo   Анти-Макан — Установщик для авто ГУ
echo ==========================================

powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference = 'Stop'; ^
   $pkg = 'com.changan.antimacan'; ^
   $comp = \"$pkg/$pkg.MediaWatchListenerService\"; ^
   $dir = Split-Path -Parent '%~f0'; ^
   $adb = (Get-Command adb -ErrorAction SilentlyContinue).Source; ^
   if (-not $adb -and (Test-Path \"$dir\platform-tools\adb.exe\")) { $adb = \"$dir\platform-tools\adb.exe\" }; ^
   if (-not $adb -and (Test-Path \"$dir\adb.exe\")) { $adb = \"$dir\adb.exe\" }; ^
   if (-not $adb) { ^
     Write-Host 'ADB не найден. Скачать официальный Google platform-tools в папку скрипта? (Y/N)' -ForegroundColor Yellow; ^
     $ans = Read-Host; ^
     if ($ans -match '^[YyДд]') { ^
       $zip = Join-Path $dir 'platform-tools.zip'; ^
       Invoke-WebRequest -Uri 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile $zip; ^
       Expand-Archive -Path $zip -DestinationPath $dir -Force; ^
       Remove-Item $zip -Force; ^
       $adb = \"$dir\platform-tools\adb.exe\"; ^
     } else { throw 'Отменено пользователем' } ^
   }; ^
   $apk = Join-Path $dir 'Anti-Macan.apk'; ^
   if (-not (Test-Path $apk)) { ^
     $rel = Join-Path $dir '..\..\dist\Anti-Macan.apk'; ^
     if (Test-Path $rel) { $apk = (Resolve-Path $rel).Path } else { ^
       Write-Host 'Скачиваю свежий Anti-Macan.apk из официального релиза GitHub...'; ^
       $apk = Join-Path $env:TEMP 'Anti-Macan.apk'; ^
       Invoke-WebRequest -Uri 'https://github.com/XAHZX6R/Anti-Macan/releases/latest/download/Anti-Macan.apk' -OutFile $apk; ^
     } ^
   }; ^
   & $adb start-server | Out-Null; ^
   function Get-ReadySerial { ((& $adb devices) | Select-String '\tdevice$' | Select-Object -First 1 | ForEach-Object { ($_ -split '\t')[0] }) }; ^
   $serial = Get-ReadySerial; ^
   if (-not $serial) { ^
     Write-Host 'USB-ГУ не найдено. Сканирую локальную сеть на порт ADB (:5555)...'; ^
     $ips = Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -match '^(10\.|192\.168\.|172\.(1[6-9]|2[0-9]|3[01])\.)' }; ^
     $found = $null; ^
     foreach ($addr in $ips) { ^
       $parts = $addr.IPAddress.Split('.'); $prefix = \"$($parts[0]).$($parts[1]).$($parts[2]).\"; ^
       $tasks = @(); ^
       foreach ($i in 1..254) { ^
         $target = \"$prefix$i\"; if ($target -eq $addr.IPAddress) { continue }; ^
         $client = New-Object System.Net.Sockets.TcpClient; ^
         $tasks += [PSCustomObject]@{ Ip = $target; Client = $client; Task = $client.ConnectAsync($target, 5555) }; ^
       }; ^
       [void][System.Threading.Tasks.Task]::WaitAll(($tasks | ForEach-Object { $_.Task }), 800); ^
       foreach ($t in $tasks) { if ($t.Client.Connected -and -not $found) { $found = $t.Ip }; $t.Client.Dispose() }; ^
       if ($found) { break }; ^
     }; ^
     if ($found) { ^
       Write-Host \"Найдена магнитола: ${found}:5555 — подключаюсь...\"; ^
       & $adb connect \"${found}:5555\" | Out-Host; ^
       Write-Host 'Если на экране ГУ появился запрос отладки — нажмите Разрешить.'; ^
       for ($k=0; $k -lt 20 -and -not $serial; $k++) { Start-Sleep 1; $serial = Get-ReadySerial }; ^
     }; ^
   }; ^
   if (-not $serial) { throw 'Не удалось найти авторизованную магнитолу по USB или Wi-Fi (:5555).' }; ^
   Write-Host \"[1/4] Установка APK на $serial...\"; ^
   & $adb -s $serial install -r $apk | Out-Host; ^
   Write-Host '[2/4] Выдача доступа к медиасессиям...'; ^
   $shellCmd = \"COMP='$comp'; cmd notification allow_listener `\"`$COMP`\" >/dev/null 2>&1 || true; CUR=`$(settings get secure enabled_notification_listeners 2>/dev/null || true); case `\"`$CUR`\" in ''|'null') settings put secure enabled_notification_listeners `\"`$COMP`\" ;; *'$pkg/'*) ;; *) settings put secure enabled_notification_listeners `\"`${CUR}:`${COMP}`\" ;; esac; dumpsys deviceidle whitelist +$pkg >/dev/null 2>&1 || true; cmd appops set $pkg RUN_IN_BACKGROUND allow >/dev/null 2>&1 || true; cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1 || true; am start -n $pkg/.MainActivity >/dev/null 2>&1 || true; PKG_OK=`$(pm path $pkg 2>/dev/null || true); LST_OK=`$(settings get secure enabled_notification_listeners 2>/dev/null || true); case `\"`$PKG_OK:`$LST_OK`\" in package:*'$pkg/'*) echo ANTIMACAN_INSTALL_OK ;; *) echo ANTIMACAN_ERR_VERIFY ;; esac\"; ^
   $out = (& $adb -s $serial shell $shellCmd) -join \"`n\"; ^
   if ($out -notmatch 'ANTIMACAN_INSTALL_OK') { throw \"ГУ не подтвердило активацию: $out\" }; ^
   Write-Host ''; ^
   Write-Host 'ГОТОВО! Анти-Макан установлен, получил доступ и запущен!' -ForegroundColor Green"

echo.
pause
