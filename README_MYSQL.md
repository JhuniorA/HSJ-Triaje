# Configuración MySQL

La aplicación web usa Spring Boot con MySQL 8 y JPA/Hibernate. El único
componente Python es un microservicio FastAPI para triaje y SQL-GPT; Flask ya
no forma parte del proyecto. El esquema y los datos iniciales de
especialidades están en
[`sql/mysql_schema.sql`](sql/mysql_schema.sql).
Hibernate está configurado con `ddl-auto=none`, por lo que la aplicación no
crea, valida ni modifica el esquema de MySQL.

## Preparar MySQL

1. Instala e inicia MySQL Server 8.
2. Desde MySQL Workbench o el cliente, ejecuta `sql/mysql_schema.sql`.
   El script crea `hospital_san_jose`, las tablas, la vista de reportes y
   registra las especialidades disponibles para citas y triaje. En esquemas
   existentes conserva los IDs de especialidad; el triaje las busca por nombre.
3. Copia `.env.example` como `.env` y configura la conexión local:

   ```env
   DB_HOST=127.0.0.1
   DB_PORT=3306
   DB_NAME=hospital_san_jose
   DB_USER=root
   DB_PASSWORD=tu_clave_de_MySQL
   AI_SERVICE_TOKEN=una_clave_aleatoria_larga
   MAIL_HOST=smtp.tu-proveedor.com
   MAIL_PORT=587
   MAIL_USERNAME=tu_cuenta
   MAIL_PASSWORD=tu_clave_smtp
   ```

   `.env` está excluido de Git; no publiques contraseñas ni claves secretas.
   Si utilizas otro usuario MySQL, cambia `DB_USER`.

## Instalar y arrancar en Windows

La forma recomendada inicia Spring Boot y el microservicio FastAPI de IA:

```powershell
.\iniciar_hospital.bat
```

La interfaz web queda en <http://127.0.0.1:8080>. El servicio de IA es interno
y escucha en el puerto 5001.

Para iniciar los servicios manualmente en dos terminales, primero instala las
dependencias de IA y activa el entorno:

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install --upgrade pip
pip install -r requirements.txt
python connection.py
```

Terminal 1 (servicio de IA):

```powershell
python ai_service.py
```

Terminal 2 (web Spring Boot):

```powershell
# Ejecuta esto desde la carpeta raíz del proyecto.
Get-Content .env | Where-Object { $_ -match '^\s*[^#].*=' } | ForEach-Object {
    $name, $value = $_ -split '=', 2
    Set-Item "Env:$($name.Trim())" $value
}
mvn -f backend-spring\pom.xml spring-boot:run
```

`python connection.py` debe indicar que la conexión a MySQL fue exitosa antes
de iniciar los servicios.

## Crear usuarios

Para registrar una o varias cuentas en `usuario` sin insertar datos
ficticios, ejecuta:

```powershell
python crear_usuarios.py
```

El programa te pide los datos de cada cuenta y la contraseña de forma
oculta; guarda solo el hash de la contraseña. Solo inserta en `usuario`.
El registro web crea el perfil relacionado de los pacientes. Para habilitar
una cuenta `MEDICO`, un administrador debe asociarla a su especialidad y
consultorio desde la administración. La recuperación de contraseña requiere
configurar SMTP. SQL-GPT es opcional; requiere configurar `OPENAI_API_KEY` en
`.env`.

