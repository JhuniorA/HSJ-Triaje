@echo off
setlocal
title Eliminar entornos virtuales de Python

echo Buscando entornos virtuales de Python dentro de:
echo "%~dp0"
echo.

set "PROJECT_ROOT=%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "& { $root = [IO.Path]::GetFullPath($env:PROJECT_ROOT); $prefix = $root.TrimEnd('\') + '\'; $venvs = Get-ChildItem -LiteralPath $root -Filter 'pyvenv.cfg' -File -Recurse -Force -ErrorAction SilentlyContinue | Where-Object { $_.FullName -notmatch '\\.git\\' } | ForEach-Object { [IO.Path]::GetDirectoryName($_.FullName) } | Sort-Object -Unique | Where-Object { $_ -ne $root -and $_.StartsWith($prefix, [StringComparison]::OrdinalIgnoreCase) }; if (-not $venvs) { Write-Host 'No se encontraron entornos virtuales.'; exit 0 }; Write-Host 'Se eliminaran solamente estas carpetas:'; $venvs | ForEach-Object { Write-Host ('  ' + $_) }; Write-Host ''; $confirmation = Read-Host 'Escribe ELIMINAR para confirmar'; if ($confirmation -cne 'ELIMINAR') { Write-Host 'Operacion cancelada. No se elimino nada.'; exit 0 }; foreach ($venv in $venvs) { Remove-Item -LiteralPath $venv -Recurse -Force -ErrorAction Stop; Write-Host ('Eliminado: ' + $venv) } }"
if errorlevel 1 (
    echo.
    echo Ocurrio un error. Revisa los permisos y vuelve a intentarlo.
)

echo.
pause
