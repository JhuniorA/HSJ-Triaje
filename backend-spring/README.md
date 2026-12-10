# Backend Spring Boot

Backend web activo del sistema Hospital San José. Spring Boot sirve las
vistas Thymeleaf, gestiona autenticación, permisos, citas, historial,
notificaciones y auditoría, y consume el microservicio Python/FastAPI para
triaje y SQL-GPT. No hay un frontend Flask activo en el arranque actual.

## Requisitos

- JDK 21 o superior
- Maven 3.9 o superior
- MySQL iniciado con el esquema `hospital_san_jose` ya creado

## Configuracion

La aplicación carga automáticamente `backend-spring/.env`. Copia
`.env.example` a `.env` dentro de `backend-spring` y configura allí las
variables. El microservicio Python carga el `.env` de la raíz; ambos archivos
deben tener el mismo `AI_SERVICE_TOKEN`.

```powershell
Copy-Item .env.example .env
mvn spring-boot:run
```

También puedes definir las variables individualmente en el entorno. Para la
recuperación por correo configura SMTP (`MAIL_HOST`, `MAIL_PORT`,
`MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`) y `APP_PUBLIC_BASE_URL`.
`FRONTEND_ORIGIN` acepta el origen exacto permitido por CORS. No guardes
secretos en Git.

Antes de habilitar la recuperación, ejecuta una sola vez
[`V1__password_reset_token.sql`](./sql/V1__password_reset_token.sql) en la
base `hospital_san_jose`. Es una migración aditiva; Hibernate no crea esta
tabla automáticamente.

En bases existentes creadas antes de añadir estado a las especialidades,
ejecuta una sola vez [`V2__especialidad_estado.sql`](./sql/V2__especialidad_estado.sql).
No es necesaria para instalaciones creadas desde cero con el esquema SQL
actualizado.

## Compilar e iniciar

```powershell
cd backend-spring
mvn spring-boot:run
```

Al iniciar, comprueba la conexión a MySQL. Hibernate está configurado con
`spring.jpa.hibernate.ddl-auto=none`; no crea, valida, modifica ni borra
tablas. Usa los scripts SQL documentados en el README de la raíz.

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
- Las rutas administrativas, de médico y de paciente requieren el rol
  correspondiente. `/api/ia/triaje/**` requiere `PACIENTE`; SQL-GPT requiere
  `ADMIN`. CSRF permanece habilitado para las peticiones que cambian estado.
- Las nuevas contraseñas se guardan con BCrypt. Para conservar compatibilidad
  con cuentas creadas por el sistema Python anterior, el login verifica hashes
  Werkzeug scrypt/PBKDF2 y los
  reemplaza por BCrypt tras un inicio de sesion correcto.
- `TriajeAiService` llama al motor Python para usuarios `PACIENTE`.
- `SqlGptService` llama al pipeline Python existente para usuarios `ADMIN`.
  La consulta SQL sigue generándose y validándose en Python; Java no ejecuta
  SQL producido por el modelo.
- Spring expone esos clientes en `POST /api/ia/triaje` y
  `POST /api/ia/sqlgpt/consultar`, protegidos por rol y CSRF.

El servicio FastAPI expone internamente `POST /internal/ai/v1/triaje` y
`POST /internal/ai/v1/sqlgpt/consultar`. Ambos requieren
`X-AI-Service-Token`, limitan el tamaño de entrada y no dependen de la sesión
web. Los clientes Java tienen timeouts de conexión y lectura configurables:
2 segundos para conectar, 8 segundos de lectura para triaje y 60 segundos
para SQL-GPT por defecto. Si el servicio de triaje no responde, Java devuelve
una orientación local de contingencia con recomendación de evaluación médica
manual; no sustituye un diagnóstico profesional. El token no se incluye en
logs ni respuestas.
El endpoint de análisis de triaje no guarda automáticamente cada mensaje;
el cliente guarda la conversación completa al finalizarla.
El servicio de IA queda en loopback para desarrollo; para un despliegue en
otra máquina usa red privada y HTTPS, y no publiques los endpoints internos.
En Windows, `iniciar_hospital.bat` prepara las dependencias y abre el panel
que supervisa MySQL, FastAPI y Spring Boot. La aplicación queda en
`http://127.0.0.1:8080`; detén los servicios desde el panel.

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

La compatibilidad de hashes se aplica a los inicios de sesión gestionados por
Spring Boot y permite autenticar cuentas creadas por el sistema anterior.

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
