from flask import Flask, render_template, request, jsonify, redirect, url_for, session
from connection import get_connection
from datetime import datetime
from reportlab.platypus import SimpleDocTemplate, Paragraph, Spacer
from reportlab.lib.styles import getSampleStyleSheet
from openpyxl import Workbook
from flask import send_file
from openpyxl import Workbook
from openpyxl.styles import Font, PatternFill, Alignment, Border, Side
from openpyxl.chart import BarChart, PieChart, Reference
from datetime import datetime
import unicodedata

app = Flask(__name__)
app.secret_key = "HospitalSanJose2026"
# =====================================================
# IA BÁSICA DE TRIAJE
# =====================================================

def limpiar_texto(texto):
    texto = texto.lower()

    return ''.join(
        c for c in unicodedata.normalize('NFD', texto)
        if unicodedata.category(c) != 'Mn'
    )

def analizar_prioridad_ia(texto_sintomas):

    texto = limpiar_texto(texto_sintomas)

    sintomas_criticos = [
        "infarto",
        "dolor en el pecho",
        "pecho",
        "corazon",
        "convulsion",
        "desmayo",
        "ahogo",
        "dificultad para respirar"
    ]

    sintomas_altos = [
        "fiebre alta",
        "fractura",
        "sangrado",
        "vomitos"
    ]

    sintomas_pediatria = [
        "niño",
        "nino",
        "bebe",
        "pediatra"
    ]

    for palabra in sintomas_criticos:
        if palabra in texto:
            return "CRÍTICA", 1, "Cardiología"

    for palabra in sintomas_altos:
        if palabra in texto:
            return "ALTA", 1, "Medicina General"

    for palabra in sintomas_pediatria:
        if palabra in texto:
            return "MEDIA", 2, "Pediatría"

    if (
        "fiebre" in texto
        or "dolor" in texto
        or "gripe" in texto
        or "tos" in texto
    ):
        return "BAJA", 1, "Medicina General"

    return "BAJA", 1, "Medicina General"


# =====================================================
# PÁGINAS PÚBLICAS
# =====================================================

@app.route('/')
def index():
    return render_template('public/index.html')


@app.route('/nosotros')
def nosotros():
    return render_template('public/nosotros.html')


@app.route('/especialidades')
def especialidades():
    return render_template('public/especialidades.html')


@app.route('/servicios')
def servicios():
    return render_template('public/servicios.html')


@app.route('/contacto')
def contacto():
    return render_template('public/contacto.html')

@app.route('/login')
def login():
    return render_template('public/login.html')

# =====================================================
# AUTENTICACIÓN
# =====================================================

@app.route('/validar_login', methods=['POST'])
def validar_login():
    correo = request.form.get('correo')
    clave = request.form.get('clave')

    conn = get_connection()
    if not conn:
        return "Error de conexión con Oracle", 500

    try:
        cursor = conn.cursor()
        sql = """
            SELECT id_usuario, nombres, tipo_usuario 
            FROM usuario 
            WHERE correo = :1 AND clave = :2 AND estado = 'ACTIVO'
        """
        cursor.execute(sql, (correo, clave))
        usuario = cursor.fetchone()

        if usuario:
            session['id_usuario'] = usuario[0]
            session['nombre'] = usuario[1]
            session['rol'] = usuario[2]

            # Redirección según rol
            if usuario[2] == 'PACIENTE':
                return redirect('/dashboard/paciente')
            elif usuario[2] == 'MEDICO':
                return redirect('/dashboard/medico')
            elif usuario[2] == 'ADMIN':
                return redirect('/dashboard/admin')

        return "<h2>Credenciales incorrectas</h2><a href='/login'>Volver</a>"

    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/logout')
def logout():
    session.clear()
    return redirect('/')
# =====================================================
# DASHBOARDS POR ROL
# =====================================================

@app.route('/dashboard/<perfil>')
def dashboard(perfil):
    if 'rol' not in session:
        return redirect('/login')

    rol = perfil.upper()
    if session['rol'] != rol:
        return redirect('/login')

    # ==================================================
    # PACIENTE
    # ==================================================
    if rol == "PACIENTE":
        conn = get_connection()
        try:
            cursor = conn.cursor()
            cursor.execute("""
                SELECT id_paciente
                FROM paciente
                WHERE id_usuario = :1
            """, [session['id_usuario']])
            paciente = cursor.fetchone()

            if not paciente:
                return "Paciente no encontrado"

            id_paciente = paciente[0]

            # Total citas
            cursor.execute("""
                SELECT COUNT(*)
                FROM cita
                WHERE id_paciente = :1
            """, [id_paciente])
            total_citas = cursor.fetchone()[0]

            # Historial médico
            cursor.execute("""
                SELECT COUNT(*)
                FROM historial_cita hc
                JOIN cita c
                    ON hc.id_cita = c.id_cita
                WHERE c.id_paciente = :1
            """, [id_paciente])
            total_historial = cursor.fetchone()[0]

            # Total triajes
            cursor.execute("""
                SELECT COUNT(*)
                FROM triaje_chatbot
                WHERE id_paciente = :1
            """, [id_paciente])
            total_triajes = cursor.fetchone()[0]

            # Última prioridad IA
            cursor.execute("""
                SELECT prioridad_ia
                FROM triaje_chatbot
                WHERE id_paciente = :1
                ORDER BY fecha_interaccion DESC
                FETCH FIRST 1 ROWS ONLY
            """, [id_paciente])
            ultimo_triaje = cursor.fetchone()

            if ultimo_triaje:
                prioridad_actual = ultimo_triaje[0]
            else:
                prioridad_actual = "Sin registros"

            # Próxima cita
            cursor.execute("""
                SELECT
                    fecha_cita,
                    hora_cita
                FROM cita
                WHERE id_paciente = :1
                ORDER BY fecha_cita ASC
                FETCH FIRST 1 ROWS ONLY
            """, [id_paciente])
            proxima_cita = cursor.fetchone()

            return render_template(
                'paciente/dashboard.html',
                nombre=session['nombre'],
                total_citas=total_citas,
                total_historial=total_historial,
                total_triajes=total_triajes,
                prioridad_actual=prioridad_actual,
                proxima_cita=proxima_cita
            )
        except Exception as e:
            return f"Error Oracle: {e}"
        finally:
            conn.close()

    # ==================================================
    # MEDICO
    # ==================================================
    elif rol == "MEDICO":
        return render_template(
            'doctor/dashboard.html',
            rol=rol,
            nombre=session['nombre']
        )

    # ==================================================
    # ADMIN
    # ==================================================
    elif rol == "ADMIN":
        conn = get_connection()
        try:
            cursor = conn.cursor()
            cursor.execute("SELECT COUNT(*) FROM usuario")
            total_usuarios = cursor.fetchone()[0]

            cursor.execute("SELECT COUNT(*) FROM medico")
            total_medicos = cursor.fetchone()[0]

            cursor.execute("SELECT COUNT(*) FROM cita")
            total_citas = cursor.fetchone()[0]

            cursor.execute("SELECT COUNT(*) FROM triaje_chatbot")
            total_triajes = cursor.fetchone()[0]

            return render_template(
                'admin/dashboard.html',
                rol=rol,
                nombre=session['nombre'],
                total_usuarios=total_usuarios,
                total_medicos=total_medicos,
                total_citas=total_citas,
                total_triajes=total_triajes
            )
        except Exception as e:
            return f"Error Oracle: {e}"
        finally:
            conn.close()

    return "Perfil no válido", 404


# =====================================================
# PACIENTE
# =====================================================

@app.route('/reservar', methods=['GET', 'POST'])
def reservar():
    if 'id_usuario' not in session:
        return redirect('/login')

    conn = get_connection()
    try:
        cursor = conn.cursor()

        # Obtener paciente logueado
        cursor.execute("""
            SELECT id_paciente
            FROM paciente
            WHERE id_usuario = :1
        """, [session['id_usuario']])
        paciente = cursor.fetchone()

        if not paciente:
            return "Paciente no encontrado"

        id_paciente = paciente[0]

        # Especialidades
        cursor.execute("""
            SELECT
                id_especialidad,
                nombre
            FROM especialidad
            ORDER BY nombre
        """)
        especialidades = cursor.fetchall()

        # Médicos
        cursor.execute("""
            SELECT
                m.id_medico,
                u.nombres || ' ' || u.apellidos,
                e.nombre
            FROM medico m
            JOIN usuario u
                ON m.id_usuario = u.id_usuario
            JOIN especialidad e
                ON m.id_especialidad = e.id_especialidad
            ORDER BY u.nombres
        """)
        medicos = cursor.fetchall()

        if request.method == 'POST':
            id_medico = request.form['id_medico']
            fecha_cita = request.form['fecha_cita']
            hora_cita = request.form['hora_cita']
            motivo = request.form['motivo']

            cursor.execute("""
                INSERT INTO cita
                (
                    id_paciente,
                    id_medico,
                    fecha_cita,
                    hora_cita,
                    motivo,
                    estado
                )
                VALUES
                (
                    :1,
                    :2,
                    TO_DATE(:3,'YYYY-MM-DD'),
                    :4,
                    :5,
                    'PENDIENTE'
                )
            """, [
                id_paciente,
                id_medico,
                fecha_cita,
                hora_cita,
                motivo
            ])
            conn.commit()
            return redirect('/mis-citas')

        return render_template(
            'paciente/reservar.html',
            especialidades=especialidades,
            medicos=medicos
        )

    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()
        
@app.route('/chatbot')
def chatbot_page():
    return render_template('paciente/chatbot.html')


@app.route('/mis-citas')
def mis_citas():
    if 'id_usuario' not in session:
        return redirect('/login')

    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_paciente
            FROM paciente
            WHERE id_usuario = :1
        """, [session['id_usuario']])

        paciente = cursor.fetchone()
        if not paciente:
            return "Paciente no encontrado"

        id_paciente = paciente[0]
        cursor.execute("""
            SELECT
                c.id_cita,
                c.fecha_cita,
                c.hora_cita,
                u.nombres || ' ' || u.apellidos medico,
                e.nombre especialidad,
                c.estado
            FROM cita c
            JOIN medico m
                ON c.id_medico = m.id_medico
            JOIN usuario u
                ON m.id_usuario = u.id_usuario
            JOIN especialidad e
                ON m.id_especialidad = e.id_especialidad
            WHERE c.id_paciente = :1
            ORDER BY c.fecha_cita DESC
        """, [id_paciente])

        citas = cursor.fetchall()
        return render_template('paciente/citas.html', citas=citas)

    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()


@app.route('/historial')
def historial():
    return render_template('paciente/historial.html')


# =====================================================
# MÉDICO
# =====================================================

@app.route('/doctor/agenda')
def doctor_agenda():
    return render_template('doctor/agenda.html')


@app.route('/doctor/horarios')
def doctor_horarios():
    return render_template('doctor/horarios.html')


# =====================================================
# ADMIN
# =====================================================

@app.route('/admin/usuarios')
def admin_usuarios():
    if 'rol' not in session or session['rol'] != 'ADMIN':
        return redirect('/login')
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("SELECT id_usuario, nombres, apellidos, correo, telefono, tipo_usuario, estado FROM usuario ORDER BY id_usuario")
        usuarios = cursor.fetchall()
        return render_template('admin/usuarios.html', usuarios=usuarios)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/usuarios/nuevo')
def nuevo_usuario():
    return render_template('admin/nuevo_usuario.html')

@app.route('/admin/usuarios/guardar', methods=['POST'])
def guardar_usuario():
    nombres = request.form['nombres']
    apellidos = request.form['apellidos']
    correo = request.form['correo']
    clave = request.form['clave']
    telefono = request.form['telefono']
    tipo_usuario = request.form['tipo_usuario']
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """INSERT INTO usuario (nombres, apellidos, correo, clave, telefono, tipo_usuario, estado) VALUES (:1, :2, :3, :4, :5, :6, 'ACTIVO')"""
        cursor.execute(sql, (nombres, apellidos, correo, clave, telefono, tipo_usuario))
        conn.commit()
        return redirect('/admin/usuarios')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/usuarios/editar/<int:id_usuario>')
def editar_usuario(id_usuario):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""SELECT id_usuario, nombres, apellidos, correo, clave, telefono, tipo_usuario, estado FROM usuario WHERE id_usuario = :1""", [id_usuario])
        usuario = cursor.fetchone()
        return render_template('admin/editar_usuario.html', usuario=usuario)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/usuarios/actualizar/<int:id_usuario>', methods=['POST'])
def actualizar_usuario(id_usuario):
    nombres = request.form['nombres']
    apellidos = request.form['apellidos']
    correo = request.form['correo']
    clave = request.form['clave']
    telefono = request.form['telefono']
    tipo_usuario = request.form['tipo_usuario']
    estado = request.form['estado']
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """UPDATE usuario SET nombres = :1, apellidos = :2, correo = :3, clave = :4, telefono = :5, tipo_usuario = :6, estado = :7 WHERE id_usuario = :8"""
        cursor.execute(sql, (nombres, apellidos, correo, clave, telefono, tipo_usuario, estado, id_usuario))
        conn.commit()
        return redirect('/admin/usuarios')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/usuarios/eliminar/<int:id_usuario>')
def eliminar_usuario(id_usuario):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""DELETE FROM usuario WHERE id_usuario = :1""", [id_usuario])
        conn.commit()
        return redirect('/admin/usuarios')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/medicos')
def admin_medicos():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """SELECT m.id_medico, u.nombres, u.apellidos, e.nombre, c.nombre, m.cmp FROM medico m JOIN usuario u ON m.id_usuario = u.id_usuario JOIN especialidad e ON m.id_especialidad = e.id_especialidad LEFT JOIN consultorio c ON m.id_consultorio = c.id_consultorio ORDER BY m.id_medico"""
        cursor.execute(sql)
        medicos = cursor.fetchall()
        return render_template('admin/medicos.html', medicos=medicos)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/medicos/nuevo')
def nuevo_medico():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""SELECT id_usuario,nombres,apellidos FROM usuario WHERE tipo_usuario='MEDICO'""")
        usuarios = cursor.fetchall()
        cursor.execute("""SELECT id_especialidad,nombre FROM especialidad""")
        especialidades = cursor.fetchall()
        cursor.execute("""SELECT id_consultorio,nombre FROM consultorio""")
        consultorios = cursor.fetchall()
        return render_template('admin/nuevo_medico.html', usuarios=usuarios, especialidades=especialidades, consultorios=consultorios)
    finally:
        conn.close()

@app.route('/admin/medicos/guardar', methods=['POST'])
def guardar_medico():
    id_usuario = request.form['id_usuario']
    id_especialidad = request.form['id_especialidad']
    id_consultorio = request.form['id_consultorio']
    cmp = request.form['cmp']
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """INSERT INTO medico (id_usuario, id_especialidad, id_consultorio, cmp) VALUES (:1, :2, :3, :4)"""
        cursor.execute(sql, (id_usuario, id_especialidad, id_consultorio, cmp))
        conn.commit()
        return redirect('/admin/medicos')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/medicos/editar/<int:id_medico>')
def editar_medico(id_medico):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""SELECT id_medico, id_usuario, id_especialidad, id_consultorio, cmp FROM medico WHERE id_medico = :1""", [id_medico])
        medico = cursor.fetchone()
        cursor.execute("""SELECT id_usuario,nombres,apellidos FROM usuario WHERE tipo_usuario='MEDICO'""")
        usuarios = cursor.fetchall()
        cursor.execute("""SELECT id_especialidad,nombre FROM especialidad""")
        especialidades = cursor.fetchall()
        cursor.execute("""SELECT id_consultorio,nombre FROM consultorio""")
        consultorios = cursor.fetchall()
        return render_template('admin/editar_medico.html', medico=medico, usuarios=usuarios, especialidades=especialidades, consultorios=consultorios)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/medicos/actualizar/<int:id_medico>', methods=['POST'])
def actualizar_medico(id_medico):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """UPDATE medico SET id_usuario = :1, id_especialidad = :2, id_consultorio = :3, cmp = :4 WHERE id_medico = :5"""
        cursor.execute(sql, (request.form['id_usuario'], request.form['id_especialidad'], request.form['id_consultorio'], request.form['cmp'], id_medico))
        conn.commit()
        return redirect('/admin/medicos')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/medicos/eliminar/<int:id_medico>')
def eliminar_medico(id_medico):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""DELETE FROM medico WHERE id_medico = :1""", [id_medico])
        conn.commit()
        return redirect('/admin/medicos')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/especialidades')
def admin_especialidades():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""SELECT id_especialidad, nombre, descripcion, precio_base FROM especialidad ORDER BY id_especialidad""")
        especialidades = cursor.fetchall()
        return render_template('admin/especialidades.html', especialidades=especialidades)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/especialidades/nueva')
def nueva_especialidad():
    return render_template('admin/nueva_especialidad.html')

@app.route('/admin/especialidades/guardar', methods=['POST'])
def guardar_especialidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()

        nombre = request.form['nombre']
        descripcion = request.form['descripcion']
        precio_base = float(request.form['precio_base'])

        # Verificar si la especialidad ya existe
        cursor.execute("""
            SELECT COUNT(*)
            FROM especialidad
            WHERE UPPER(nombre) = UPPER(:1)
        """, [nombre])

        existe = cursor.fetchone()[0]

        if existe > 0:
            return """
            <script>
                alert('La especialidad ya existe.');
                window.location.href='/admin/especialidades/nueva';
            </script>
            """

        # Insertar nueva especialidad
        cursor.execute("""
            INSERT INTO especialidad
            (nombre, descripcion, precio_base)
            VALUES
            (:1, :2, :3)
        """, (
            nombre,
            descripcion,
            precio_base
        ))

        conn.commit()

        return """
        <script>
            alert('Especialidad registrada correctamente.');
            window.location.href='/admin/especialidades';
        </script>
        """

    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"

    finally:
        conn.close()

@app.route('/admin/especialidades/editar/<int:id>') 
def editar_especialidad(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_especialidad, nombre, descripcion, precio_base 
            FROM especialidad 
            WHERE id_especialidad = :1
        """, [id])
        especialidad = cursor.fetchone()
        
        return render_template('admin/editar_especialidad.html', especialidad=especialidad)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/especialidades/actualizar', methods=['POST'])
def actualizar_especialidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """
        UPDATE especialidad
        SET
            nombre = :1,
            descripcion = :2,
            precio_base = :3
        WHERE id_especialidad = :4
        """
        cursor.execute(sql, (
            request.form['nombre'],
            request.form['descripcion'],
            float(request.form['precio_base']),
            request.form['id_especialidad']
        ))
        conn.commit()
        return redirect('/admin/especialidades')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/especialidades/eliminar/<int:id>')
def eliminar_especialidad(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""DELETE FROM especialidad WHERE id_especialidad = :1""", [id])
        conn.commit()
        return redirect('/admin/especialidades')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/consultorios')
def admin_consultorios():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT
                id_consultorio,
                nombre,
                ubicacion,
                capacidad,
                estado
            FROM consultorio
            ORDER BY id_consultorio
        """)
        consultorios = cursor.fetchall()
        return render_template(
            'admin/consultorios.html',
            consultorios=consultorios
        )
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()
        
@app.route('/admin/consultorios/nuevo')
def nuevo_consultorio():
    return render_template('admin/nuevo_consultorio.html')

@app.route('/admin/consultorios/guardar', methods=['POST'])
def guardar_consultorio():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """
        INSERT INTO consultorio (nombre, ubicacion, capacidad, estado)
        VALUES (:1, :2, :3, :4)
        """
        cursor.execute(sql, (
            request.form['nombre'],
            request.form['ubicacion'],
            int(request.form['capacidad']),
            request.form['estado']
        ))
        conn.commit()
        return redirect('/admin/consultorios')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/consultorios/editar/<int:id>')
def editar_consultorio(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_consultorio, nombre, ubicacion, capacidad, estado
            FROM consultorio
            WHERE id_consultorio = :1
        """, [id])
        consultorio = cursor.fetchone()
        return render_template('admin/editar_consultorio.html', consultorio=consultorio)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/consultorios/actualizar', methods=['POST'])
def actualizar_consultorio():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """
        UPDATE consultorio
        SET nombre = :1, ubicacion = :2, capacidad = :3, estado = :4
        WHERE id_consultorio = :5
        """
        cursor.execute(sql, (
            request.form['nombre'],
            request.form['ubicacion'],
            int(request.form['capacidad']),
            request.form['estado'],
            request.form['id_consultorio']
        ))
        conn.commit()
        return redirect('/admin/consultorios')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()        

@app.route('/admin/consultorios/eliminar/<int:id>')
def eliminar_consultorio(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("DELETE FROM consultorio WHERE id_consultorio = :1", [id])
        conn.commit()
        return redirect('/admin/consultorios')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()


@app.route('/admin/disponibilidad')
def admin_disponibilidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """
            SELECT d.id_disponibilidad, m.id_medico, u.nombres, u.apellidos, 
                    d.fecha, d.hora_inicio, d.hora_fin, d.estado
            FROM disponibilidad d
            INNER JOIN medico m ON d.id_medico = m.id_medico
            INNER JOIN usuario u ON m.id_usuario = u.id_usuario
            ORDER BY d.fecha DESC
        """
        cursor.execute(sql)
        disponibilidad = cursor.fetchall()
        return render_template('admin/disponibilidad.html', disponibilidad=disponibilidad)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()
        
@app.route('/admin/disponibilidad/nueva')
def nueva_disponibilidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT m.id_medico, u.nombres || ' ' || u.apellidos
            FROM medico m
            JOIN usuario u ON m.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        medicos = cursor.fetchall()
        return render_template('admin/nueva_disponibilidad.html', medicos=medicos)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/disponibilidad/guardar', methods=['POST'])
def guardar_disponibilidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """
        INSERT INTO disponibilidad (id_medico, fecha, hora_inicio, hora_fin, estado)
        VALUES (:1, TO_DATE(:2, 'YYYY-MM-DD'), :3, :4, :5)
        """
        cursor.execute(sql, (
            request.form['id_medico'],
            request.form['fecha'],
            request.form['hora_inicio'],
            request.form['hora_fin'],
            request.form['estado']
        ))
        conn.commit()
        return redirect('/admin/disponibilidad')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/disponibilidad/editar/<int:id>')
def editar_disponibilidad(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_disponibilidad, id_medico, TO_CHAR(fecha, 'YYYY-MM-DD'), 
                    hora_inicio, hora_fin, estado
            FROM disponibilidad WHERE id_disponibilidad = :1
        """, [id])
        horario = cursor.fetchone()
        cursor.execute("""
            SELECT m.id_medico, u.nombres || ' ' || u.apellidos
            FROM medico m
            JOIN usuario u ON m.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        medicos = cursor.fetchall()
        return render_template('admin/editar_disponibilidad.html', horario=horario, medicos=medicos)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()
        

@app.route('/admin/disponibilidad/actualizar', methods=['POST'])
def actualizar_disponibilidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """
        UPDATE disponibilidad
        SET id_medico = :1, fecha = TO_DATE(:2, 'YYYY-MM-DD'), hora_inicio = :3, hora_fin = :4, estado = :5
        WHERE id_disponibilidad = :6
        """
        cursor.execute(sql, (
            request.form['id_medico'],
            request.form['fecha'],
            request.form['hora_inicio'],
            request.form['hora_fin'],
            request.form['estado'],
            request.form['id_disponibilidad']
        ))
        conn.commit()
        return redirect('/admin/disponibilidad')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()
        
@app.route('/admin/disponibilidad/eliminar/<int:id>')
def eliminar_disponibilidad(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("DELETE FROM disponibilidad WHERE id_disponibilidad = :1", [id])
        conn.commit()
        return redirect('/admin/disponibilidad')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()
        

@app.route('/admin/citas')
def admin_citas():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """
            SELECT c.id_cita, up.nombres || ' ' || up.apellidos, um.nombres || ' ' || um.apellidos,
                    TO_CHAR(c.fecha_cita, 'DD/MM/YYYY'), c.hora_cita, c.motivo, c.estado
            FROM cita c
            JOIN paciente p ON c.id_paciente = p.id_paciente
            JOIN usuario up ON p.id_usuario = up.id_usuario
            JOIN medico m ON c.id_medico = m.id_medico
            JOIN usuario um ON m.id_usuario = um.id_usuario
            ORDER BY c.id_cita
        """
        cursor.execute(sql)
        citas = cursor.fetchall()
        return render_template('admin/citas.html', citas=citas)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/citas/nueva')
def nueva_cita():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT p.id_paciente, u.nombres || ' ' || u.apellidos
            FROM paciente p
            JOIN usuario u ON p.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        pacientes = cursor.fetchall()
        cursor.execute("""
            SELECT m.id_medico, u.nombres || ' ' || u.apellidos
            FROM medico m
            JOIN usuario u ON m.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        medicos = cursor.fetchall()
        return render_template('admin/nueva_cita.html', pacientes=pacientes, medicos=medicos)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/citas/guardar', methods=['POST'])
def guardar_cita():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """
        INSERT INTO cita (id_paciente, id_medico, fecha_cita, hora_cita, motivo, estado)
        VALUES (:1, :2, TO_DATE(:3, 'YYYY-MM-DD'), :4, :5, :6)
        """
        cursor.execute(sql, (
            request.form['id_paciente'],
            request.form['id_medico'],
            request.form['fecha_cita'],
            request.form['hora_cita'],
            request.form['motivo'],
            request.form['estado']
        ))
        conn.commit()
        return redirect('/admin/citas')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/citas/editar/<int:id>')
def editar_cita(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_cita, id_paciente, id_medico, TO_CHAR(fecha_cita, 'YYYY-MM-DD'), 
                    hora_cita, motivo, estado
            FROM cita WHERE id_cita = :1
        """, [id])
        cita = cursor.fetchone()
        cursor.execute("""
            SELECT p.id_paciente, u.nombres || ' ' || u.apellidos
            FROM paciente p
            JOIN usuario u ON p.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        pacientes = cursor.fetchall()
        cursor.execute("""
            SELECT m.id_medico, u.nombres || ' ' || u.apellidos
            FROM medico m
            JOIN usuario u ON m.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        medicos = cursor.fetchall()
        return render_template('admin/editar_cita.html', cita=cita, pacientes=pacientes, medicos=medicos)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/citas/actualizar', methods=['POST'])
def actualizar_cita():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        sql = """
        UPDATE cita SET id_paciente = :1, id_medico = :2, fecha_cita = TO_DATE(:3, 'YYYY-MM-DD'), 
                hora_cita = :4, motivo = :5, estado = :6
        WHERE id_cita = :7
        """
        cursor.execute(sql, (
            request.form['id_paciente'],
            request.form['id_medico'],
            request.form['fecha_cita'],
            request.form['hora_cita'],
            request.form['motivo'],
            request.form['estado'],
            request.form['id_cita']
        ))
        conn.commit()
        return redirect('/admin/citas')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/citas/eliminar/<int:id>')
def eliminar_cita(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("DELETE FROM cita WHERE id_cita = :1", [id])
        conn.commit()
        return redirect('/admin/citas')
    except Exception as e:
        conn.rollback()
        return f"Error Oracle: {e}"
    finally:
        conn.close()
        
@app.route('/admin/reportes')
def admin_reportes():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("SELECT COUNT(*) FROM usuario")
        total_usuarios = cursor.fetchone()[0]
        cursor.execute("SELECT COUNT(*) FROM medico")
        total_medicos = cursor.fetchone()[0]
        cursor.execute("SELECT COUNT(*) FROM cita")
        total_citas = cursor.fetchone()[0]
        cursor.execute("SELECT COUNT(*) FROM factura")
        total_facturas = cursor.fetchone()[0]
        fecha_inicio = request.args.get("fecha_inicio")
        fecha_fin = request.args.get("fecha_fin")
        cursor.execute("SELECT COUNT(*) FROM triaje_chatbot")
        total_triajes = cursor.fetchone()[0]
        cursor.execute("""
        SELECT e.nombre, COUNT(*)
        FROM cita c
        JOIN medico m ON c.id_medico = m.id_medico
        JOIN especialidad e ON m.id_especialidad = e.id_especialidad
        GROUP BY e.nombre
        """)
        citas_especialidad = cursor.fetchall()
        cursor.execute("""
        SELECT
            e.nombre,
            NVL(SUM(f.monto_total),0)
        FROM factura f
        JOIN cita c ON f.id_cita = c.id_cita
        JOIN medico m ON c.id_medico = m.id_medico
        JOIN especialidad e ON m.id_especialidad = e.id_especialidad
        GROUP BY e.nombre
        ORDER BY 2 DESC
        """)
        ingresos_especialidad = cursor.fetchall()
        cursor.execute("""
        SELECT prioridad_ia, COUNT(*)
        FROM triaje_chatbot
        GROUP BY prioridad_ia
        ORDER BY COUNT(*) DESC
        """)
        triajes_prioridad = cursor.fetchall()
        cursor.execute("""
        SELECT
        e.nombre,
        COUNT(*)
        FROM medico m
        JOIN especialidad e
        ON m.id_especialidad = e.id_especialidad
        GROUP BY e.nombre
        ORDER BY COUNT(*) DESC
        """)
        medicos_especialidad = cursor.fetchall()
        cursor.execute("""
        SELECT estado, COUNT(*)
        FROM disponibilidad
        GROUP BY estado
        """)
        disponibilidad_estados = cursor.fetchall()
        cursor.execute("""
        SELECT
        u.nombres || ' ' || u.apellidos,
        COUNT(*)
        FROM cita c
        JOIN medico m
        ON c.id_medico = m.id_medico
        JOIN usuario u
        ON m.id_usuario = u.id_usuario
        GROUP BY u.nombres || ' ' || u.apellidos
        ORDER BY COUNT(*) DESC
        """)
        pacientes_por_medico = cursor.fetchall()
        # Especialidad más demandada
        cursor.execute("""
        SELECT e.nombre
        FROM cita c
        JOIN medico m ON c.id_medico = m.id_medico
        JOIN especialidad e ON m.id_especialidad = e.id_especialidad
        GROUP BY e.nombre
        ORDER BY COUNT(*) DESC
        FETCH FIRST 1 ROWS ONLY
        """)
        especialidad_top = cursor.fetchone()

        # Médico con más pacientes
        cursor.execute("""
        SELECT
        u.nombres || ' ' || u.apellidos
        FROM cita c
        JOIN medico m ON c.id_medico = m.id_medico
        JOIN usuario u ON m.id_usuario = u.id_usuario
        GROUP BY u.nombres || ' ' || u.apellidos
        ORDER BY COUNT(*) DESC
        FETCH FIRST 1 ROWS ONLY
        """)
        medico_top = cursor.fetchone()

        # Ocupación médica
        cursor.execute("""
        SELECT ROUND(
        SUM(CASE WHEN estado='DISPONIBLE' THEN 1 ELSE 0 END)
        *100/COUNT(*),2)
        FROM disponibilidad
        """)

        disponibilidad = cursor.fetchone()[0]

        cursor.execute("""
        SELECT COUNT(*)
        FROM triaje_chatbot
        WHERE prioridad_ia IN ('ALTA','CRITICA')
        """)

        casos_criticos = cursor.fetchone()[0]
        
        
        cursor.execute("""
        SELECT
        TO_CHAR(fecha_cita,'MM/YYYY'),
        COUNT(*)
        FROM cita
        GROUP BY TO_CHAR(fecha_cita,'MM/YYYY')
        ORDER BY TO_CHAR(fecha_cita,'MM/YYYY')
        """)

        tendencia_citas = cursor.fetchall()
        # Prioridad predominante
        # Casos críticos detectados por IA
        cursor.execute("""
        SELECT COUNT(*)
        FROM triaje_chatbot
        WHERE UPPER(prioridad_ia) = 'ALTA'
        """)

        casos_criticos = cursor.fetchone()[0]
        cursor.execute("""
        SELECT prioridad_ia
        FROM (
            SELECT prioridad_ia, COUNT(*) cantidad
            FROM triaje_chatbot
            GROUP BY prioridad_ia
            ORDER BY cantidad DESC
        )
        WHERE ROWNUM = 1
        """)
        prioridad_top = cursor.fetchone()
        especialidad_top = especialidad_top[0] if especialidad_top else "Sin datos"
        medico_top = medico_top[0] if medico_top else "Sin datos"
        prioridad_top = prioridad_top[0] if prioridad_top else "Sin datos"
        if disponibilidad >= 80:
            estado_disponibilidad = "🟢 Alta Disponibilidad"
        elif disponibilidad >= 50:
            estado_disponibilidad = "🟡 Disponibilidad Moderada"
        else:
            estado_disponibilidad = "🔴 Baja Disponibilidad"
        labels_especialidad = [fila[0] for fila in citas_especialidad]
        datos_especialidad = [fila[1] for fila in citas_especialidad]
        labels_ingresos = [fila[0] for fila in ingresos_especialidad]
        datos_ingresos = [float(fila[1]) for fila in ingresos_especialidad]
        labels_triajes = [fila[0] for fila in triajes_prioridad]
        datos_triajes = [fila[1] for fila in triajes_prioridad]
        labels_medicos = [fila[0] for fila in medicos_especialidad]
        datos_medicos = [fila[1] for fila in medicos_especialidad]
        labels_disponibilidad = [fila[0] for fila in disponibilidad_estados]
        datos_disponibilidad = [fila[1] for fila in disponibilidad_estados]
        labels_pacientes = [fila[0] for fila in pacientes_por_medico]
        datos_pacientes = [fila[1] for fila in pacientes_por_medico]
        labels_tendencia = [fila[0] for fila in tendencia_citas]
        datos_tendencia = [fila[1] for fila in tendencia_citas]
        fecha_actualizacion = datetime.now().strftime("%d/%m/%Y %H:%M")
        return render_template(
            'admin/reportes.html',
            total_usuarios=total_usuarios,
            total_medicos=total_medicos,
            total_citas=total_citas,
            total_facturas=total_facturas,
            total_triajes=total_triajes,
            citas_especialidad=citas_especialidad,
            triajes_prioridad=triajes_prioridad,
            ingresos_especialidad=ingresos_especialidad,
            disponibilidad_estados=disponibilidad_estados,
            pacientes_por_medico=pacientes_por_medico,            
            medicos_especialidad=medicos_especialidad,
            
            labels_especialidad=labels_especialidad,
            datos_especialidad=datos_especialidad,
            
            labels_ingresos=labels_ingresos,
            datos_ingresos=datos_ingresos,
            
            labels_triajes=labels_triajes,
            datos_triajes=datos_triajes,

            labels_medicos=labels_medicos,
            datos_medicos=datos_medicos,

            labels_disponibilidad=labels_disponibilidad,
            datos_disponibilidad=datos_disponibilidad,

            labels_pacientes=labels_pacientes,
            datos_pacientes=datos_pacientes,
            
            especialidad_top=especialidad_top,
            medico_top=medico_top,
            prioridad_top=prioridad_top,         
            disponibilidad=disponibilidad,
            estado_disponibilidad=estado_disponibilidad,
            casos_criticos=casos_criticos,
            fecha_actualizacion=fecha_actualizacion,
            
            labels_tendencia=labels_tendencia,
            datos_tendencia=datos_tendencia,
        )
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()

@app.route('/admin/reportes/pdf')
def exportar_pdf():
    from flask import send_file
    from reportlab.platypus import (
        SimpleDocTemplate,
        Paragraph,
        Spacer,
        Table,
        TableStyle
    )
    from reportlab.lib import colors
    from reportlab.lib.styles import getSampleStyleSheet
    from datetime import datetime

    conn = get_connection()
    cursor = conn.cursor()

    # =========================
    # RESUMEN GENERAL
    # =========================
    cursor.execute("SELECT COUNT(*) FROM usuario")
    total_usuarios = cursor.fetchone()[0]

    cursor.execute("SELECT COUNT(*) FROM medico")
    total_medicos = cursor.fetchone()[0]

    cursor.execute("SELECT COUNT(*) FROM cita")
    total_citas = cursor.fetchone()[0]

    cursor.execute("SELECT COUNT(*) FROM factura")
    total_facturas = cursor.fetchone()[0]

    cursor.execute("SELECT COUNT(*) FROM triaje_chatbot")
    total_triajes = cursor.fetchone()[0]

    # =========================
    # INDICADORES
    # =========================
    cursor.execute("""
    SELECT e.nombre
    FROM cita c
    JOIN medico m ON c.id_medico = m.id_medico
    JOIN especialidad e ON m.id_especialidad = e.id_especialidad
    GROUP BY e.nombre
    ORDER BY COUNT(*) DESC
    FETCH FIRST 1 ROWS ONLY
    """)
    fila = cursor.fetchone()
    especialidad_top = fila[0] if fila else "Sin datos"

    cursor.execute("""
    SELECT
    u.nombres || ' ' || u.apellidos
    FROM cita c
    JOIN medico m ON c.id_medico = m.id_medico
    JOIN usuario u ON m.id_usuario = u.id_usuario
    GROUP BY u.nombres || ' ' || u.apellidos
    ORDER BY COUNT(*) DESC
    FETCH FIRST 1 ROWS ONLY
    """)
    fila = cursor.fetchone()
    medico_top = fila[0] if fila else "Sin datos"

    cursor.execute("""
    SELECT prioridad_ia
    FROM (
        SELECT prioridad_ia, COUNT(*) cantidad
        FROM triaje_chatbot
        GROUP BY prioridad_ia
        ORDER BY cantidad DESC
    )
    WHERE ROWNUM = 1
    """)
    fila = cursor.fetchone()
    prioridad_top = fila[0] if fila else "Sin datos"

    pdf_path = "Reporte_Hospital_San_Jose.pdf"
    doc = SimpleDocTemplate(pdf_path)
    styles = getSampleStyleSheet()
    elementos = []

    # =========================
    # ENCABEZADO
    # =========================
    elementos.append(Paragraph("HOSPITAL SAN JOSÉ DE CHINCHA", styles['Title']))
    elementos.append(Paragraph("REPORTE EJECUTIVO DE BIG DATA Y ANALYTICS", styles['Heading1']))

    fecha = datetime.now().strftime("%d/%m/%Y %H:%M")
    elementos.append(Paragraph(f"Fecha de emisión: {fecha}", styles['Normal']))
    elementos.append(Spacer(1,20))

    # =========================
    # RESUMEN
    # =========================
    elementos.append(Paragraph("RESUMEN GENERAL", styles['Heading2']))

    datos_resumen = [
        ["Indicador", "Cantidad"],
        ["Usuarios", total_usuarios],
        ["Médicos", total_medicos],
        ["Citas", total_citas],
        ["Facturas", total_facturas],
        ["Triajes IA", total_triajes]
    ]

    tabla = Table(datos_resumen)
    tabla.setStyle(TableStyle([
        ('BACKGROUND',(0,0),(-1,0),colors.HexColor("#D1A93E")),
        ('TEXTCOLOR',(0,0),(-1,0),colors.white),
        ('GRID',(0,0),(-1,-1),1,colors.black),
        ('FONTNAME',(0,0),(-1,0),'Helvetica-Bold')
    ]))
    elementos.append(tabla)
    elementos.append(Spacer(1,20))

    # =========================
    # INDICADORES
    # =========================
    elementos.append(Paragraph("INDICADORES INTELIGENTES", styles['Heading2']))

    datos_indicadores = [
        ["Indicador", "Resultado"],
        ["Especialidad más demandada", especialidad_top],
        ["Médico con más pacientes", medico_top],
        ["Prioridad predominante", prioridad_top]
    ]

    tabla2 = Table(datos_indicadores)
    tabla2.setStyle(TableStyle([
        ('BACKGROUND',(0,0),(-1,0),colors.HexColor("#DFBF44")),
        ('TEXTCOLOR',(0,0),(-1,0),colors.white),
        ('GRID',(0,0),(-1,-1),1,colors.black),
        ('FONTNAME',(0,0),(-1,0),'Helvetica-Bold')
    ]))
    elementos.append(tabla2)
    elementos.append(Spacer(1,20))

    # =========================
    # CONCLUSIONES
    # =========================
    elementos.append(Paragraph("CONCLUSIONES AUTOMÁTICAS", styles['Heading2']))
    elementos.append(Paragraph(f"• La especialidad más demandada es {especialidad_top}.", styles['Normal']))
    elementos.append(Paragraph(f"• La prioridad predominante es {prioridad_top}.", styles['Normal']))
    elementos.append(Paragraph("• El sistema utiliza análisis de datos para apoyar la gestión hospitalaria.", styles['Normal']))
    elementos.append(Spacer(1,60))

    # =========================
    # FIRMA
    # =========================
    elementos.append(Paragraph("____________________________", styles['Normal']))
    elementos.append(Paragraph("Administrador Hospitalario", styles['Normal']))
    elementos.append(Paragraph("Hospital San José de Chincha", styles['Normal']))

    doc.build(elementos)
    conn.close()

    return send_file(
        pdf_path,
        as_attachment=True
    )

@app.route('/admin/reportes/excel')
def exportar_excel():
    from flask import send_file
    from openpyxl import Workbook
    from openpyxl.styles import Font, PatternFill, Alignment, Border, Side
    from openpyxl.chart import BarChart, PieChart, Reference
    from datetime import datetime

    wb = Workbook()
    ws = wb.active
    ws.title = "Dashboard Hospital"

    # ==========================================
    # ESTILOS
    # ==========================================
    titulo_fill = PatternFill("solid", fgColor="D1A93E")
    subtitulo_fill = PatternFill("solid", fgColor="F4E4B0")
    borde = Border(
        left=Side(style='thin'), right=Side(style='thin'),
        top=Side(style='thin'), bottom=Side(style='thin')
    )

    # ==========================================
    # ENCABEZADO
    # ==========================================
    ws.merge_cells('A1:F1')
    ws['A1'] = "HOSPITAL SAN JOSE DE CHINCHA"
    ws['A1'].font = Font(size=18, bold=True, color="FFFFFF")
    ws['A1'].fill = titulo_fill
    ws['A1'].alignment = Alignment(horizontal="center")

    ws.merge_cells('A2:F2')
    ws['A2'] = "REPORTE EJECUTIVO BIG DATA Y ANALYTICS"
    ws['A2'].font = Font(size=14, bold=True)
    ws['A2'].alignment = Alignment(horizontal="center")

    ws.merge_cells('A3:F3')
    ws['A3'] = f"Generado el: {datetime.now().strftime('%d/%m/%Y %H:%M')}"
    ws['A3'].alignment = Alignment(horizontal="center")

    # ==========================================
    # CONEXIÓN
    # ==========================================
    conn = get_connection()
    cursor = conn.cursor()

    # ==========================================
    # INDICADORES GENERALES
    # ==========================================
    cursor.execute("SELECT COUNT(*) FROM usuario")
    total_usuarios = cursor.fetchone()[0]

    cursor.execute("SELECT COUNT(*) FROM medico")
    total_medicos = cursor.fetchone()[0]

    cursor.execute("SELECT COUNT(*) FROM cita")
    total_citas = cursor.fetchone()[0]

    cursor.execute("SELECT COUNT(*) FROM factura")
    total_facturas = cursor.fetchone()[0]

    cursor.execute("SELECT COUNT(*) FROM triaje_chatbot")
    total_triajes = cursor.fetchone()[0]

    ws['A5'] = "INDICADORES GENERALES"
    ws['A5'].font = Font(bold=True, color="FFFFFF")
    ws['A5'].fill = titulo_fill

    datos = [
        ["Usuarios", total_usuarios],
        ["Médicos", total_medicos],
        ["Citas", total_citas],
        ["Facturas", total_facturas],
        ["Triajes IA", total_triajes]
    ]
    fila = 6
    for item in datos:
        ws[f'A{fila}'] = item[0]
        ws[f'B{fila}'] = item[1]
        ws[f'A{fila}'].border = borde
        ws[f'B{fila}'].border = borde
        fila += 1

    # ==========================================
    # CITAS POR ESPECIALIDAD
    # ==========================================
    cursor.execute("""
    SELECT e.nombre, COUNT(*)
    FROM cita c
    JOIN medico m ON c.id_medico = m.id_medico
    JOIN especialidad e ON m.id_especialidad = e.id_especialidad
    GROUP BY e.nombre
    ORDER BY COUNT(*) DESC
    """)
    resultados = cursor.fetchall()

    ws['D5'] = "CITAS POR ESPECIALIDAD"
    ws['D5'].font = Font(bold=True, color="FFFFFF")
    ws['D5'].fill = titulo_fill
    ws['D6'] = "Especialidad"
    ws['E6'] = "Cantidad"

    for celda in ['D6', 'E6']:
        ws[celda].font = Font(bold=True)
        ws[celda].fill = subtitulo_fill

    fila = 7
    for r in resultados:
        ws[f'D{fila}'] = r[0]
        ws[f'E{fila}'] = r[1]
        fila += 1

    # ==========================================
    # GRAFICO BARRAS
    # ==========================================
    chart = BarChart()
    chart.title = "Citas por Especialidad"
    chart.height = 8
    chart.width = 15

    data = Reference(ws, min_col=5, min_row=6, max_row=fila-1)
    categorias = Reference(ws, min_col=4, min_row=7, max_row=fila-1)
    chart.add_data(data, titles_from_data=True)
    chart.set_categories(categorias)
    ws.add_chart(chart, "H5")

    # ==========================================
    # TRIAJES POR PRIORIDAD
    # ==========================================
    cursor.execute("""
    SELECT prioridad_ia, COUNT(*)
    FROM triaje_chatbot
    GROUP BY prioridad_ia
    """)
    prioridades = cursor.fetchall()

    ws['A15'] = "TRIAJES IA"
    ws['A15'].font = Font(bold=True, color="FFFFFF")
    ws['A15'].fill = titulo_fill
    ws['A16'] = "Prioridad"
    ws['B16'] = "Cantidad"

    fila2 = 17
    for p in prioridades:
        ws[f'A{fila2}'] = p[0]
        ws[f'B{fila2}'] = p[1]
        fila2 += 1

    pie = PieChart()
    pie.title = "Prioridad de Triajes"
    labels = Reference(ws, min_col=1, min_row=17, max_row=fila2-1)
    data = Reference(ws, min_col=2, min_row=16, max_row=fila2-1)
    pie.add_data(data, titles_from_data=True)
    pie.set_categories(labels)
    ws.add_chart(pie, "H20")

    # ==========================================
    # CONCLUSIONES
    # ==========================================
    ws.merge_cells('A25:F25')
    ws['A25'] = "CONCLUSIONES AUTOMÁTICAS"
    ws['A25'].font = Font(size=12, bold=True, color="FFFFFF")
    ws['A25'].fill = titulo_fill

    ws['A26'] = f"Usuarios registrados: {total_usuarios}"
    ws['A27'] = f"Médicos registrados: {total_medicos}"
    ws['A28'] = f"Citas registradas: {total_citas}"
    ws['A29'] = f"Facturas emitidas: {total_facturas}"
    ws['A30'] = f"Triajes IA realizados: {total_triajes}"

    # ==========================================
    # FIRMA
    # ==========================================
    ws.merge_cells('D35:F35')
    ws['D35'] = "________________________"
    ws.merge_cells('D36:F36')
    ws['D36'] = "Administración Hospitalaria"

    # ==========================================
    # AJUSTAR ANCHO
    # ==========================================
    for col in ws.columns:
        try:
            columna = col[0].column_letter
            ws.column_dimensions[columna].width = 25
        except:
            pass

    archivo = "Reporte_Ejecutivo_Hospital.xlsx"
    wb.save(archivo)
    conn.close()

    return send_file(
        archivo,
        as_attachment=True
    )

@app.route('/admin/facturas')
def admin_facturas():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
        SELECT
            f.id_factura,
            f.id_cita,
            f.fecha_factura,
            f.tipo_cobertura,
            f.monto_total,
            f.monto_cubierto,
            f.monto_paciente,
            f.estado
        FROM factura f
        ORDER BY f.id_factura DESC
        """)
        facturas = cursor.fetchall()
        return render_template('admin/facturas.html', facturas=facturas)
    except Exception as e:
        return f"Error Oracle: {e}"
    finally:
        conn.close()
# =====================================================
# TRIAJE IA
# =====================================================

@app.route('/procesar_triaje', methods=['POST'])
def procesar_triaje():

    data = request.json

    id_paciente = data.get('id_paciente', 2)
    transcripcion_raw = data.get('mensaje', '')

    if not transcripcion_raw:
        return jsonify({
            "status": "error",
            "message": "Mensaje vacío"
        }), 400

    prioridad, id_especialidad, especialidad = analizar_prioridad_ia(
        transcripcion_raw
    )

    conn = get_connection()

    if not conn:
        return jsonify({
            "status": "error",
            "message": "Sin conexión Oracle"
        }), 500

    try:

        cursor = conn.cursor()

        sintomas_clave = ", ".join(
            [
                palabra
                for palabra in transcripcion_raw.split()
                if len(palabra) > 4
            ][:5]
        )

        sql = """
        INSERT INTO triaje_chatbot
        (
            id_paciente,
            transcripcion_raw,
            sintomas_clave,
            prioridad_ia,
            recomendacion_especialidad
        )
        VALUES
        (
            :1,
            :2,
            :3,
            :4,
            :5
        )
        """

        cursor.execute(
            sql,
            (
                id_paciente,
                transcripcion_raw,
                sintomas_clave,
                prioridad,
                id_especialidad
            )
        )

        conn.commit()

        return jsonify({

            "status": "success",

            "prioridad": prioridad,

            "derivacion": especialidad,

            "respuesta_bot":
                f"Prioridad detectada: {prioridad}. "
                f"Se recomienda atención en "
                f"{especialidad}."

        })

    except Exception as e:

        conn.rollback()

        return jsonify({
            "status": "error",
            "message": str(e)
        }), 500

    finally:

        if conn:
            conn.close()


# =====================================================
# RESERVA DE CITAS + FACTURA
# =====================================================

@app.route('/confirmar_cita', methods=['POST'])
def confirmar_cita():

    conn = get_connection()

    if not conn:
        return "Sin conexión Oracle", 500

    try:

        cursor = conn.cursor()

        id_especialidad = request.form.get('especialidad')
        id_medico = request.form.get('id_medico')
        fecha_cita = request.form.get('fecha_cita')
        hora_cita = request.form.get('hora_cita')
        motivo = request.form.get('motivo')

        id_paciente = 2

        cursor.execute("""
        SELECT tipo_seguro
        FROM paciente
        WHERE id_paciente = :1
        """, [id_paciente])

        resultado = cursor.fetchone()

        tipo_seguro = resultado[0] if resultado else "PARTICULAR"

        precios = {
            "1": 50,
            "2": 60,
            "3": 80
        }

        monto_total = precios.get(
            str(id_especialidad),
            50
        )

        monto_cubierto = (
            monto_total
            if tipo_seguro == "SIS"
            else 0
        )

        monto_paciente = (
            0
            if tipo_seguro == "SIS"
            else monto_total
        )

        id_nueva_cita = cursor.var(int)

        sql_cita = """
        INSERT INTO cita
        (
            id_paciente,
            id_medico,
            fecha_cita,
            hora_cita,
            motivo,
            estado
        )
        VALUES
        (
            :1,
            :2,
            TO_DATE(:3,'YYYY-MM-DD'),
            :4,
            :5,
            'PENDIENTE'
        )
        RETURNING id_cita INTO :6
        """

        cursor.execute(
            sql_cita,
            (
                id_paciente,
                id_medico,
                fecha_cita,
                hora_cita,
                motivo,
                id_nueva_cita
            )
        )

        id_cita = id_nueva_cita.getvalue()[0]

        sql_factura = """
        INSERT INTO factura
        (
            id_cita,
            fecha_factura,
            tipo_cobertura,
            monto_total,
            monto_cubierto,
            monto_paciente,
            estado
        )
        VALUES
        (
            :1,
            SYSDATE,
            :2,
            :3,
            :4,
            :5,
            'PAGADA'
        )
        """

        cursor.execute(
            sql_factura,
            (
                id_cita,
                tipo_seguro,
                monto_total,
                monto_cubierto,
                monto_paciente
            )
        )

        conn.commit()

        return f"""
        <h2>Cita registrada correctamente</h2>
        <p>ID Cita: {id_cita}</p>
        <p>Seguro: {tipo_seguro}</p>
        <p>Monto cubierto: S/. {monto_cubierto}</p>
        <p>Monto paciente: S/. {monto_paciente}</p>
        """

    except Exception as e:

        conn.rollback()

        return f"Error Oracle: {e}", 500

    finally:

        if conn:
            conn.close()


# =====================================================
# INICIO APP
# =====================================================

if __name__ == '__main__':
    app.run(
        debug=True,
        port=5000
    )