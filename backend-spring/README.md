# Backend Spring Boot

Backend Spring Boot para la migracion progresiva del sistema Hospital San
Jose. La aplicacion Flask permanece intacta y puede seguir utilizandose.

## Requisitos

- JDK 21 o superior
- Maven 3.9 o superior
- MySQL iniciado con el esquema `hospital_san_jose` ya creado

## Configuracion

La aplicacion toma la configuracion desde variables de entorno y no lee el
`.env` de Flask automaticamente. En PowerShell, desde la raiz del proyecto,
carga las variables de `.env` sin mostrarlas en pantalla:

```powershell
Get-Content .env | ForEach-Object {
    if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)=(.*)\s*$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2], 'Process')
    }
}
```

Tambien puedes definir `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` y
`DB_PASSWORD` individualmente en el entorno. Para recuperación por correo,
configura además `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`,
`MAIL_FROM` y `APP_PUBLIC_BASE_URL`. Para llamadas a Python, configura
`AI_SERVICE_BASE_URL` (por defecto `http://127.0.0.1:5000`) y
`AI_SERVICE_TOKEN`. Usa el mismo token largo y aleatorio en el `.env` de
Flask y en el entorno del proceso Java. No guardes secretos en Git.
Reemplaza el valor de ejemplo de `.env.example`; no uses ese marcador como
token real.
Para la integración del frontend, Flask usa `SPRING_API_BASE_URL` y Spring
permite el origen exacto definido por `FRONTEND_ORIGIN`; en local usa
`http://127.0.0.1:5000` y abre el sitio con ese mismo host, no con `localhost`.

Antes de habilitar la recuperación, ejecuta una sola vez
[`V1__password_reset_token.sql`](./sql/V1__password_reset_token.sql) en la
base `hospital_san_jose`. Es una migración aditiva; Hibernate no crea esta
tabla automáticamente.

## Compilar e iniciar

```powershell
cd backend-spring
mvn spring-boot:run
```

Al iniciar, comprueba la conexion a MySQL. Hibernate esta configurado con
`ddl-auto: validate`; no crea, modifica ni borra tablas. `Usuario` ya esta
mapeado a la tabla existente, y Hibernate valida sus columnas al arrancar.

## Usuario y autenticacion

- La entidad JPA y `UsuarioRepository` mapean la tabla `usuario`.
- `POST /api/auth/login` inicia una sesion y devuelve el ID, nombre, correo y
  rol, nunca el hash de la contrasena.
- `GET /api/auth/csrf` entrega el token CSRF. Envia el token en la cabecera
  cuyo nombre devuelve ese endpoint, junto con la cookie de sesion.
- `POST /api/auth/logout` invalida la sesion Java.
- `GET /api/auth/me` devuelve los datos de la sesion autenticada.
- `GET /api/perfil` devuelve los datos comunes y, según el rol, los datos
  relacionados de paciente o médico.
- `PUT /api/perfil` actualiza nombres, apellidos, correo y teléfono; para
  pacientes también actualiza dirección y número de seguro.
- `PUT /api/perfil/password` verifica la contraseña actual y guarda la nueva
  usando BCrypt.
- `POST /api/auth/recovery/request` envía un token aleatorio de un solo uso
  al correo de la cuenta, si está activa. La respuesta es genérica para no
  revelar si un correo está registrado.
- `POST /api/auth/recovery/complete` recibe `correo`, `token`,
  `nuevaContrasena` y `confirmarContrasena`; el token vence en 15 minutos y
  se invalida al usarse. El cliente conserva la cookie y envía el token CSRF
  también en estas peticiones.
- Las rutas `/api/admin/**`, `/api/medico/**` y `/api/paciente/**` requieren
  el rol correspondiente; las demas rutas API requieren autenticacion.
- Las nuevas contrasenas se guardan con BCrypt. Para no bloquear las cuentas
  creadas por Flask, el login verifica hashes Werkzeug scrypt/PBKDF2 y los
  reemplaza por BCrypt tras un inicio de sesion correcto.
- `TriajeAiService` llama al motor Python para usuarios `PACIENTE`.
- `SqlGptService` llama al pipeline Python existente para usuarios `ADMIN`.
  La consulta SQL sigue generándose y validándose en Python; Java no ejecuta
  SQL producido por el modelo.
- Spring expone esos clientes en `POST /api/ia/triaje` y
  `POST /api/ia/sqlgpt/consultar`, protegidos por rol y CSRF.

El servicio Flask expone internamente `POST /internal/ai/v1/triaje` y
`POST /internal/ai/v1/sqlgpt/consultar`. Ambos requieren
`X-AI-Service-Token`, limitan el tamaño de entrada y no dependen de la sesión
web Flask. Los clientes Java tienen un timeout de conexión de 2 segundos y
de lectura de 60 segundos. El token no se incluye en logs ni respuestas.
El endpoint de análisis de triaje no guarda automáticamente cada mensaje;
el cliente guarda la conversación completa al finalizarla.
Mantén Flask en la interfaz de loopback para desarrollo; si lo despliegas en
otra máquina, usa una red privada y HTTPS, no publiques estos endpoints.

El frontend Flask inicia sesión con Spring por HTTP y usa su cookie de sesión
para los módulos migrados (perfil, triaje y SQL-GPT). Flask valida esa sesión
con `/api/auth/me` antes de servir páginas protegidas; las funciones que aún
no tienen API Spring siguen en Flask.

Para desarrollo en Windows, `iniciar_hospital.bat` carga las variables de
`.env`, inicia Spring Boot en una ventana separada y luego inicia Flask.
Abre el sitio en `http://127.0.0.1:5000`; el origen configurado para CORS debe
coincidir exactamente. Detén ambos procesos desde sus respectivas ventanas.

### Persistencia del historial de triaje

Spring guarda la conversación en la tabla existente `triaje_chatbot`, ligada
al paciente de la sesión autenticada. No se acepta un ID de paciente en el
cuerpo de la petición. El paciente puede guardar un triaje con
`POST /api/ia/triaje/guardar`, enviando una sesión autenticada y el token CSRF:

```json
{
  "transcripcion": "[USER]: Tengo fiebre\n\n[BOT]: ...",
  "sintomas_clave": "Prioridad: ALTA. Especialidad: Medicina General.",
  "prioridad": "ALTA",
  "derivacion": "Medicina General"
}
```

La respuesta `201` contiene `id_triaje`. El historial propio se consulta con
`GET /api/ia/triaje/historial?page=0&size=20`; el tamaño de página permitido
es de 1 a 50. La especialidad se resuelve por nombre contra el catálogo de
MySQL y el historial siempre se filtra por el paciente autenticado.

La compatibilidad de hashes solo aplica a inicios de sesion hechos en este
backend Java; Flask conserva su propio comportamiento. No retires Flask ni
cambies su login hasta completar la migracion y validar ambos flujos.

La aplicación de backend aún no tiene interfaz web para el formulario de
restablecimiento; el cliente debe enviar al endpoint de finalización el token
recibido por correo y las dos contraseñas nuevas. El cuerpo de finalización es:

```json
{
  "correo": "usuario@example.com",
  "token": "token-recibido-por-correo",
  "nuevaContrasena": "nueva-clave",
  "confirmarContrasena": "nueva-clave"
}
```
