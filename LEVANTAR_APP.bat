@echo off
setlocal
title LEVANTAR APP - Hospital San Jose
set "ROOT=%~dp0"
cd /d "%ROOT%"

echo ========================================
echo       HOSPITAL SAN JOSE - PANEL
echo ========================================
echo.
echo Backend Spring Boot: http://127.0.0.1:8080
echo Servicio IA (interno): http://127.0.0.1:5001
echo Salud IA: http://127.0.0.1:5001/health
echo.

if not exist "%ROOT%panel_control.py" (
    echo [ERROR] No se encontro panel_control.py en la raiz del proyecto.
    goto :error
)
if not exist "%ROOT%backend-spring\pom.xml" (
    echo [ERROR] No se encontro backend-spring\pom.xml.
    goto :error
)

set "PYTHON_EXE="
if exist "%ROOT%.venv\Scripts\python.exe" set "PYTHON_EXE=%ROOT%.venv\Scripts\python.exe"
if not defined PYTHON_EXE if exist "%ROOT%venv\Scripts\python.exe" set "PYTHON_EXE=%ROOT%venv\Scripts\python.exe"
if not defined PYTHON_EXE (
    for /f "delims=" %%P in ('where python 2^>nul') do if not defined PYTHON_EXE set "PYTHON_EXE=%%P"
)
if not defined PYTHON_EXE (
    echo [ERROR] No se encontro Python en .venv, venv ni en PATH.
    goto :error
)
"%PYTHON_EXE%" --version
if errorlevel 1 (
    echo [ERROR] El interprete de Python encontrado no se pudo ejecutar.
    goto :error
)

for %%P in ("%PYTHON_EXE%") do set "PYTHONW_EXE=%%~dpPpythonw.exe"
if exist "%PYTHONW_EXE%" (
    echo [INFO] Abriendo el panel grafico con pythonw.
    start "" /D "%ROOT%" "%PYTHONW_EXE%" "%ROOT%panel_control.py"
) else (
    echo [AVISO] pythonw.exe no esta disponible; se abrira una consola minimizada.
    start /min "" /D "%ROOT%" "%PYTHON_EXE%" "%ROOT%panel_control.py"
)
if errorlevel 1 (
    echo [ERROR] No se pudo iniciar el panel de control.
    goto :error
)
echo [OK] Panel iniciado. Desde el se levantaran y supervisaran los servicios.
exit /b 0

:error
echo.
echo [ERROR] No se pudo iniciar Hospital San Jose.
pause
exit /b 1
