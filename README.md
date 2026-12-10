# Hospital San José

Aplicación local de gestión hospitalaria con backend Spring Boot, vistas
Thymeleaf, MySQL y un microservicio Python/FastAPI para triaje y SQL-GPT.
La lógica clínica y administrativa reside en el backend Java y en los
motores existentes; no hay una aplicación Flask activa en el arranque actual.

## Arquitectura

- `backend-spring/`: autenticación, permisos por rol, páginas, citas, historial,
  notificaciones, auditoría y clientes HTTP de IA.
- `ia/`: motor de triaje, reglas de urgencia y pipeline SQL-GPT.
- `routes/ai_api.py`: endpoints internos FastAPI autenticados con
  `X-AI-Service-Token`.
- `ai_service.py`: entrypoint del servicio FastAPI; publica `/health` y monta
  las rutas de `routes/ai_api.py`. Los registros de solicitudes son JSON y no
  incluyen el contenido clínico.
- `sql/`: esquema inicial de MySQL.
- `tests/`: pruebas Python.

Los scripts inspeccionados de la raíz no se deben retirar ni mover sin más:
`panel_control.py` es el supervisor que inicia y detiene ambos servicios;
`ai_service.py` es el entrypoint usado por ese panel y por las pruebas;
`connection.py` es usado por `ia/sqlgpt/executor.py`; `crear_usuarios.py` es
una utilidad administrativa activa; y los archivos `.bat` son los lanzadores
Windows. La búsqueda de código no encontró rutas Flask activas. Estos archivos
no se clasifican como legacy mientras mantengan esos consumidores.

## Requisitos

- Windows para el lanzador gráfico `.bat`; también se pueden ejecutar los
  servicios manualmente.
- JDK 21 o superior y Maven 3.9 o superior.
- Python compatible con las dependencias de `requirements.txt`.
- MySQL 8 y una base de datos configurada.

## Configuración

1. Copia `.env.example` a `.env` en la raíz y
   `backend-spring/.env.example` a `backend-spring/.env`.
2. Configura los datos reales de MySQL (`DB_HOST`, `DB_PORT`, `DB_NAME`,
   `DB_USER`, `DB_PASSWORD`) en ambos archivos.
3. Genera un valor aleatorio para `AI_SERVICE_TOKEN` y usa exactamente el
   mismo valor en ambos archivos.
4. `OPENAI_API_KEY` es opcional y solo se requiere para SQL-GPT. Configura
   SMTP (`MAIL_*`) para habilitar la recuperación de contraseña.

Los valores de los archivos `.env.example` son plantillas dummy, no secretos
válidos para producción. No publiques `.env`, claves, contraseñas ni datos
clínicos.

Timeouts configurables para el cliente Java:

- `AI_SERVICE_CONNECT_TIMEOUT` (por defecto `2s`).
- `AI_SERVICE_TRIAGE_READ_TIMEOUT` (por defecto `8s`); si vence, el triaje
  devuelve la orientación local de contingencia para evaluación manual.
- `AI_SERVICE_SQLGPT_READ_TIMEOUT` (por defecto `60s`).

## Base de datos desde cero

Ejecuta los scripts en este orden, seleccionando `hospital_san_jose`:

1. `sql/mysql_schema.sql`: crea la base, tablas de negocio, vista e inserta el
   catálogo inicial de especialidades, incluyendo el estado de cada una.
2. `backend-spring/sql/V1__password_reset_token.sql`: crea la tabla interna
   aditiva requerida por la recuperación de contraseñas.

Ejemplo con el cliente MySQL:

```cmd
mysql -u root -p < sql\mysql_schema.sql
mysql -u root -p hospital_san_jose < backend-spring\sql\V1__password_reset_token.sql
```

Para bases existentes creadas con una versión anterior de `mysql_schema.sql`,
ejecuta una sola vez `backend-spring/sql/V2__especialidad_estado.sql`. No
ejecutes V2 en una base creada desde cero con el esquema actualizado.

`spring.jpa.hibernate.ddl-auto=none`: Hibernate no crea ni modifica el esquema.
SQL-GPT solo recibe las tablas de negocio descritas en
`ia/sqlgpt/esquema.py`; la tabla interna de tokens de recuperación queda fuera
de su contexto.

## Arranque

En Windows, prepara `.env` y ejecuta:

```powershell
.\iniciar_hospital.bat
```

El lanzador verifica/instala las dependencias Python y abre el panel que
supervisa MySQL, FastAPI y Spring Boot. URLs locales:

- Aplicación: <http://127.0.0.1:8080>
- Salud del microservicio IA: <http://127.0.0.1:5001/health>
- Endpoints internos de IA: puerto `5001`, protegidos por token; no se deben
  publicar directamente.

Arranque manual desde la raíz, en terminales separadas:

```powershell
# Terminal 1, desde la raíz:
.\.venv\Scripts\python.exe ai_service.py

# Terminal 2:
Set-Location backend-spring
mvn spring-boot:run
```

Ambos procesos leen sus respectivos `.env` en sus directorios de ejecución:
FastAPI desde la raíz y Spring Boot desde `backend-spring`.

## Pruebas

Instala las dependencias de desarrollo y ejecuta las suites:

```powershell
.\.venv\Scripts\python.exe -m pip install -r requirements-dev.txt
.\.venv\Scripts\python.exe -m pytest
mvn -f backend-spring\pom.xml test
```
