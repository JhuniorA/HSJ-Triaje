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
echo Comprobando la conexion con MySQL...
python -c "from connection import get_connection; import sys; c=get_connection(); sys.exit(1) if c is None else c.close()"
if errorlevel 1 (
    echo ERROR: No se pudo conectar a MySQL.
    echo Verifica que MySQL este iniciado y que los datos de conexion en .env sean correctos.
    goto error
)

for /f "usebackq tokens=1,* delims==" %%A in (`findstr /r /v "^#" ".env"`) do set "%%A=%%B"

curl.exe --silent --fail "http://127.0.0.1:5001/health" >nul 2>&1
if errorlevel 1 (
    echo.
    echo Iniciando microservicio de IA en una ventana aparte...
    start "Hospital San Jose - Servicio IA" /D "%~dp0" "%~dp0.venv\Scripts\python.exe" "%~dp0ai_service.py"
    echo Esperando al microservicio de IA...
    for /L %%I in (1,1,45) do (
        curl.exe --silent --fail "http://127.0.0.1:5001/health" >nul 2>&1
        if not errorlevel 1 goto ia_lista
        timeout /t 1 /nobreak >nul
    )
    echo ERROR: El microservicio de IA no respondio en el puerto 5001.
    echo Revisa la ventana "Hospital San Jose - Servicio IA".
    goto error
) else (
    echo Microservicio de IA ya esta respondiendo en el puerto 5001.
)

:ia_lista
curl.exe --silent --fail "http://127.0.0.1:8080/api/auth/csrf" >nul 2>&1
if errorlevel 1 (
    where mvn >nul 2>nul
    if errorlevel 1 (
        echo ERROR: Maven no esta instalado o no esta disponible en PATH.
        goto error
    )

    echo.
    echo Iniciando backend Spring Boot en una ventana aparte...
    start "Hospital San Jose - Spring Boot" /D "%~dp0backend-spring" cmd /k "mvn spring-boot:run"
    echo Esperando a Spring Boot...
    for /L %%I in (1,1,45) do (
        curl.exe --silent --fail "http://127.0.0.1:8080/api/auth/csrf" >nul 2>&1
        if not errorlevel 1 goto spring_listo
        timeout /t 1 /nobreak >nul
    )
    echo ERROR: Spring Boot no respondio en el puerto 8080.
    echo Revisa la ventana "Hospital San Jose - Spring Boot".
    goto error
) else (
    echo Backend Spring Boot ya esta respondiendo en el puerto 8080.
)

:spring_listo
echo.
echo Spring Boot y el microservicio de IA estan listos.
echo Abre http://127.0.0.1:8080 en tu navegador.
echo Spring sirve la web; Python ejecuta solo el microservicio de IA.
echo Cierra cada ventana de servicio o presiona Ctrl+C en ella para detenerlo.
echo.
pause
exit /b 0

:error
echo.
pause
exit /b 1
