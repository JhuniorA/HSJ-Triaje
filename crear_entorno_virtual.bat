@echo off
setlocal
title Crear entorno virtual de Python

set "ENTORNO=%~dp0.venv"

if exist "%ENTORNO%" (
    echo Ya existe la carpeta:
    echo "%ENTORNO%"
    echo No se modifico ni sobrescribio nada.
    pause
    exit /b 1
)

echo Creando el entorno virtual en:
echo "%ENTORNO%"
echo.

py -3 -m venv "%ENTORNO%"
if errorlevel 1 (
    echo.
    echo No se pudo crear el entorno. Verifica que Python 3 este instalado
    echo y que el comando "py" este disponible.
    pause
    exit /b 1
)

echo.
echo Entorno virtual creado correctamente.
echo Para activarlo, abre una terminal en esta carpeta y ejecuta:
echo call .venv\Scripts\activate.bat
echo.
pause
