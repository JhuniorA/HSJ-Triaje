@echo off
setlocal
title Iniciar Hospital San Jose
cd /d "%~dp0"

echo ========================================
echo     Inicio de Hospital San Jose
echo ========================================
echo.

if not exist "requirements.txt" (
    echo ERROR: No se encontro requirements.txt en esta carpeta.
    goto error
)

if not exist ".env" (
    echo ERROR: No se encontro el archivo .env.
    echo Crea .env a partir de .env.example y configura MySQL.
    goto error
)

if not exist "backend-spring\pom.xml" (
    echo ERROR: No se encontro backend-spring\pom.xml.
    goto error
)

if not exist "ai_service.py" (
    echo ERROR: No se encontro ai_service.py.
    goto error
)

if not exist ".venv\Scripts\activate.bat" (
    if exist ".venv" (
        echo ERROR: La carpeta .venv existe, pero no parece un entorno virtual valido.
        echo Usa eliminar_entornos_virtuales.bat y vuelve a iniciar este archivo.
        goto error
    )
    echo Creando entorno virtual .venv...
    py -3 -m venv ".venv"
    if errorlevel 1 (
        echo ERROR: No se pudo crear .venv. Verifica que Python 3 este instalado
        echo y que el comando "py" este disponible.
        goto error
    )
)

call ".venv\Scripts\activate.bat"
if errorlevel 1 (
    echo ERROR: No se pudo activar el entorno virtual.
    goto error
)

echo.
echo Instalando o verificando dependencias de requirements.txt...
python -m pip install -r "requirements.txt"
if errorlevel 1 (
    echo ERROR: Fallo la instalacion de dependencias.
    goto error
)

echo.
echo [OK] Dependencias Python instaladas o verificadas.
echo [INFO] Delegando el arranque de los servicios al lanzador principal...
call "%~dp0LEVANTAR_APP.bat"
exit /b %errorlevel%

:error
echo.
pause
exit /b 1
