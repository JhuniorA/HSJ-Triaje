from flask import Flask, render_template, request, jsonify, redirect, url_for, session, flash, send_file, Blueprint
from werkzeug.security import generate_password_hash, check_password_hash
from connection import get_connection
from datetime import datetime
from reportlab.platypus import SimpleDocTemplate, Paragraph, Spacer, Table, TableStyle
from reportlab.lib import colors
from reportlab.lib.styles import getSampleStyleSheet
from openpyxl import Workbook
from openpyxl.styles import Font, PatternFill, Alignment, Border, Side
from openpyxl.chart import BarChart, PieChart, Reference
import oracledb
import random
import string
from datetime import datetime, timedelta

# ── Módulos propios ────────────────────────────────────────────────────────────
from auth import login_required, role_required, admin_required, medico_required, paciente_required
from ia.motor_triaje import analizar_triaje, guardar_triaje_clob


# ──────────────────────────────────────────────────────────────────────────────
app = Flask(__name__)
# ==========================================
# RECUPERACIÓN DE CONTRASEÑA
# ==========================================

app.secret_key = "HospitalSanJose2026"


# ──────────────────────────────────────────────────────────────────────────────
# UTILIDAD: Traducir errores Oracle a mensajes amigables
# ──────────────────────────────────────────────────────────────────────────────
def _mensaje_oracle(db_error: oracledb.DatabaseError) -> str:
    error_obj = db_error.args[0]
    code = error_obj.code
    mensajes = {
        1:     "Ya existe un registro con ese dato (correo, DNI o CMP duplicado).",
        1400:  "Hay campos obligatorios que no fueron completados. Revisa el formulario.",
        1861:  "El formato de fecha u hora ingresado no es válido.",
        2291:  "El registro relacionado no existe (paciente, médico o especialidad inválidos).",
        2292:  "No se puede eliminar: este registro tiene datos asociados.",
        12899: "Uno de los campos supera el tamaño máximo permitido.",
        1461:  "El texto es demasiado largo para el campo de destino.",
    }
    return mensajes.get(code, f"Error de base de datos (ORA-{code:05d}). Contacta al administrador.")


# ══════════════════════════════════════════════════════════════════════════════
# PÁGINAS PÚBLICAS
# ══════════════════════════════════════════════════════════════════════════════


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


# ══════════════════════════════════════════════════════════════════════════════
# REGISTRO DE NUEVO PACIENTE
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/registro', methods=['GET', 'POST'])
def registro():
    if request.method == 'POST':
        nombres          = request.form['nombres']
        apellidos        = request.form['apellidos']
        correo           = request.form['correo']
        telefono         = request.form['telefono']
        # FIX: hash de la clave antes de guardar
        clave_hash       = generate_password_hash(request.form['clave'])
        dni              = request.form['dni']
        fecha_nacimiento = request.form['fecha_nacimiento']
        sexo             = request.form['sexo']
        direccion        = request.form['direccion']
        tipo_seguro      = request.form['tipo_seguro']
        nro_seguro       = request.form['nro_seguro']

        conn = get_connection()
        try:
            cursor = conn.cursor()

            # Correo duplicado
            cursor.execute(
                "SELECT COUNT(*) FROM usuario WHERE correo = :1", [correo]
            )
            if cursor.fetchone()[0] > 0:
                flash("El correo ya está registrado.", "danger")
                return redirect('/registro')

            # FIX: usa IDENTITY de Oracle — no MAX+1
            cursor.execute("""
                INSERT INTO usuario
                    (nombres, apellidos, correo, clave, telefono,
                        tipo_usuario, estado, fecha_registro)
                VALUES
                    (:1, :2, :3, :4, :5, 'PACIENTE', 'ACTIVO', SYSTIMESTAMP)
            """, [nombres, apellidos, correo, clave_hash, telefono])

            # Recuperar el id_usuario recién generado
            cursor.execute(
                "SELECT id_usuario FROM usuario WHERE correo = :1", [correo]
            )
            id_usuario = cursor.fetchone()[0]

            cursor.execute("""
                INSERT INTO paciente
                    (id_usuario, dni, fecha_nacimiento, sexo,
                        direccion, tipo_seguro, nro_seguro)
                VALUES
                    (:1, :2, TO_DATE(:3,'YYYY-MM-DD'), :4, :5, :6, :7)
            """, [id_usuario, dni, fecha_nacimiento, sexo,
                    direccion, tipo_seguro, nro_seguro])

            conn.commit()
            registrar_log('REGISTRO_PACIENTE', id_usuario=id_usuario,
                          detalle=f'Correo: {correo}')
            flash("Registro exitoso. Ahora puedes iniciar sesión.", "success")
            return redirect('/login')

        except oracledb.DatabaseError as e:
            conn.rollback()
            flash(_mensaje_oracle(e), 'danger')
            return redirect('/registro')
        except Exception as e:
            conn.rollback()
            flash(f'Error inesperado: {e}', 'danger')
            return redirect('/registro')
        finally:
            if conn: conn.close()

    return render_template('public/registro.html')


# ══════════════════════════════════════════════════════════════════════════════
# AUTENTICACIÓN
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/validar_login', methods=['POST'])
def validar_login():
    correo = request.form.get('correo', '').strip()
    clave  = request.form.get('clave', '')

    conn = get_connection()
    if not conn:
        flash("Error de conexión con la base de datos.", "danger")
        return redirect('/login')

    try:
        cursor = conn.cursor()

        # FIX: traemos el hash y comparamos en Python con check_password_hash
        cursor.execute("""
            SELECT id_usuario, nombres, tipo_usuario, clave
            FROM usuario
            WHERE correo = :1 AND estado = 'ACTIVO'
        """, [correo])
        fila = cursor.fetchone()

        if fila and check_password_hash(fila[3], clave):
            session['id_usuario'] = fila[0]
            session['nombre']     = fila[1]
            session['rol']        = fila[2]

            registrar_log('LOGIN_EXITOSO', id_usuario=fila[0],
                          detalle=f'Rol: {fila[2]}')
            flash(f"¡Bienvenido de nuevo, {fila[1]}!", "success")

            if fila[2] == 'PACIENTE':
                return redirect('/dashboard/paciente')
            elif fila[2] == 'MEDICO':
                return redirect('/dashboard/medico')
            elif fila[2] == 'ADMIN':
                return redirect('/dashboard/admin')

        registrar_log('LOGIN_FALLIDO', id_usuario=None,
                      detalle=f'Correo: {correo}')
        return render_template(
            'public/login.html',
            error='Correo o contraseña incorrectos.'
        )

    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/login')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/login')
    finally:
        if conn: conn.close()
        

@app.route('/logout')
def logout():
    session.clear()
    return redirect('/')


# ══════════════════════════════════════════════════════════════════════════════
# DASHBOARDS
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/dashboard/<perfil>')
def dashboard(perfil):
    if 'rol' not in session:
        return redirect('/login')

    rol = perfil.upper()
    if session['rol'] != rol:
        return redirect('/login')

    # ── PACIENTE ──────────────────────────────────────────────────────────────
    if rol == "PACIENTE":
        conn = get_connection()
        try:
            cursor = conn.cursor()
            cursor.execute(
                "SELECT id_paciente FROM paciente WHERE id_usuario = :1",
                [session['id_usuario']]
            )
            paciente = cursor.fetchone()
            if not paciente:
                flash("Paciente no encontrado.", "danger")
                return redirect('/login')

            id_paciente = paciente[0]

            cursor.execute(
                "SELECT COUNT(*) FROM cita WHERE id_paciente = :1",
                [id_paciente]
            )
            total_citas = cursor.fetchone()[0]

            cursor.execute("""
                SELECT COUNT(*) FROM historial_cita hc
                JOIN cita c ON hc.id_cita = c.id_cita
                WHERE c.id_paciente = :1
            """, [id_paciente])
            total_historial = cursor.fetchone()[0]

            cursor.execute(
                "SELECT COUNT(*) FROM triaje_chatbot WHERE id_paciente = :1",
                [id_paciente]
            )
            total_triajes = cursor.fetchone()[0]

            cursor.execute("""
                SELECT prioridad_ia FROM triaje_chatbot
                WHERE id_paciente = :1
                ORDER BY fecha_interaccion DESC
                FETCH FIRST 1 ROWS ONLY
            """, [id_paciente])
            ut = cursor.fetchone()
            prioridad_actual = ut[0] if ut else "BAJA"

            cursor.execute("""
                SELECT fecha_cita, hora_cita FROM cita
                WHERE id_paciente = :1 AND estado NOT IN ('CANCELADA','ATENDIDA')
                ORDER BY fecha_cita ASC
                FETCH FIRST 1 ROWS ONLY
            """, [id_paciente])
            proxima_cita = cursor.fetchone()

            # Estados de citas para barra de progreso
            cursor.execute("""
                SELECT estado, COUNT(*) FROM cita
                WHERE id_paciente = :1
                GROUP BY estado ORDER BY COUNT(*) DESC
            """, [id_paciente])
            estados_citas = cursor.fetchall()

            # Tipo de seguro
            cursor.execute(
                "SELECT tipo_seguro FROM paciente WHERE id_paciente = :1",
                [id_paciente]
            )
            ts = cursor.fetchone()
            tipo_seguro = ts[0] if ts else 'PARTICULAR'

            return render_template(
                'paciente/dashboard.html',
                nombre=session['nombre'],
                total_citas=total_citas,
                total_historial=total_historial,
                total_triajes=total_triajes,
                prioridad_actual=prioridad_actual,
                proxima_cita=proxima_cita,
                estados_citas=estados_citas,
                tipo_seguro=tipo_seguro,
                fecha_hoy=datetime.now().strftime('%d/%m/%Y')
            )
        except oracledb.DatabaseError as e:
            flash(_mensaje_oracle(e), 'danger')
            return redirect('/login')
        except Exception as e:
            flash(f'Error inesperado: {e}', 'danger')
            return redirect('/login')
        finally:
            if conn: conn.close()

    # ── MÉDICO ────────────────────────────────────────────────────────────────
    elif rol == "MEDICO":
        conn = get_connection()
        try:
            cursor = conn.cursor()
            cursor.execute(
                "SELECT id_medico FROM medico WHERE id_usuario = :1",
                [session['id_usuario']]
            )
            medico = cursor.fetchone()
            if not medico:
                flash("Médico no encontrado.", "danger")
                return redirect('/login')

            id_medico = medico[0]

            cursor.execute(
                "SELECT COUNT(*) FROM cita WHERE id_medico = :1", [id_medico]
            )
            total_citas = cursor.fetchone()[0]

            cursor.execute(
                "SELECT COUNT(*) FROM cita WHERE id_medico=:1 AND estado='PENDIENTE'",
                [id_medico]
            )
            pendientes = cursor.fetchone()[0]

            cursor.execute(
                "SELECT COUNT(*) FROM cita WHERE id_medico=:1 AND estado='ATENDIDA'",
                [id_medico]
            )
            atendidas = cursor.fetchone()[0]

            cursor.execute(
                "SELECT COUNT(*) FROM cita WHERE id_medico=:1 AND estado='CANCELADA'",
                [id_medico]
            )
            canceladas = cursor.fetchone()[0]

            cursor.execute(
                "SELECT COUNT(*) FROM cita WHERE id_medico=:1 AND estado='CONFIRMADA'",
                [id_medico]
            )
            confirmadas = cursor.fetchone()[0]

            # Citas de hoy
            cursor.execute("""
                SELECT c.id_cita, c.fecha_cita, c.hora_cita,
                       u.nombres || ' ' || u.apellidos, p.dni, c.motivo, c.estado
                FROM cita c
                JOIN paciente p ON c.id_paciente = p.id_paciente
                JOIN usuario u  ON p.id_usuario = u.id_usuario
                WHERE c.id_medico = :1
                  AND TRUNC(c.fecha_cita) = TRUNC(SYSDATE)
                ORDER BY c.hora_cita
            """, [id_medico])
            citas_hoy = cursor.fetchall()

            return render_template(
                'doctor/dashboard.html',
                nombre=session['nombre'],
                total_citas=total_citas,
                pendientes=pendientes,
                atendidas=atendidas,
                canceladas=canceladas,
                confirmadas=confirmadas,
                citas_hoy=citas_hoy,
                fecha_hoy=datetime.now().strftime('%d/%m/%Y')
            )
        except oracledb.DatabaseError as e:
            flash(_mensaje_oracle(e), 'danger')
            return redirect('/login')
        except Exception as e:
            flash(f'Error inesperado: {e}', 'danger')
            return redirect('/login')
        finally:
            if conn: conn.close()

    # ── ADMIN ─────────────────────────────────────────────────────────────────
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
            cursor.execute("SELECT COUNT(*) FROM factura")
            total_facturas = cursor.fetchone()[0]

            # Citas de hoy
            cursor.execute("""
                SELECT COUNT(*) FROM cita
                WHERE TRUNC(fecha_cita) = TRUNC(SYSDATE)
            """)
            citas_hoy = cursor.fetchone()[0]

            cursor.execute("""
                SELECT COUNT(*) FROM cita
                WHERE TRUNC(fecha_cita) = TRUNC(SYSDATE) AND estado='PENDIENTE'
            """)
            citas_hoy_pendientes = cursor.fetchone()[0]

            cursor.execute("""
                SELECT COUNT(*) FROM cita
                WHERE TRUNC(fecha_cita) = TRUNC(SYSDATE) AND estado='ATENDIDA'
            """)
            citas_hoy_atendidas = cursor.fetchone()[0]

            # Triajes urgentes
            cursor.execute("""
                SELECT COUNT(*) FROM triaje_chatbot
                WHERE UPPER(prioridad_ia) IN ('ALTA','CRITICA')
            """)
            total_triajes_urgentes = cursor.fetchone()[0]

            # Estados de citas para gráfico de barras
            cursor.execute("""
                SELECT estado, COUNT(*) FROM cita
                GROUP BY estado ORDER BY COUNT(*) DESC
            """)
            estados_rows = cursor.fetchall()
            estados_labels = [r[0] for r in estados_rows]
            estados_datos  = [r[1] for r in estados_rows]

            # Facturas por cobertura para gráfico doughnut
            cursor.execute("""
                SELECT estado, COUNT(*) FROM factura
                GROUP BY estado ORDER BY COUNT(*) DESC
            """)
            fact_rows = cursor.fetchall()
            facturas_labels = [r[0] for r in fact_rows]
            facturas_datos  = [r[1] for r in fact_rows]

            return render_template(
                'admin/dashboard.html',
                nombre=session['nombre'],
                total_usuarios=total_usuarios,
                total_medicos=total_medicos,
                total_citas=total_citas,
                total_triajes=total_triajes,
                total_facturas=total_facturas,
                citas_hoy=citas_hoy,
                citas_hoy_pendientes=citas_hoy_pendientes,
                citas_hoy_atendidas=citas_hoy_atendidas,
                total_triajes_urgentes=total_triajes_urgentes,
                estados_labels=estados_labels,
                estados_datos=estados_datos,
                facturas_labels=facturas_labels,
                facturas_datos=facturas_datos,
                fecha_hoy=datetime.now().strftime('%d/%m/%Y')
            )
        except oracledb.DatabaseError as e:
            flash(_mensaje_oracle(e), 'danger')
            return redirect('/login')
        except Exception as e:
            flash(f'Error inesperado: {e}', 'danger')
            return redirect('/login')
        finally:
            if conn: conn.close()

    return "Perfil no válido", 404


# ══════════════════════════════════════════════════════════════════════════════
# MÓDULO PACIENTE
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/reservar', methods=['GET', 'POST'])
@paciente_required
def reservar():
    conn = get_connection()
    try:
        cursor = conn.cursor()

        cursor.execute(
            "SELECT id_paciente FROM paciente WHERE id_usuario = :1",
            [session['id_usuario']]
        )
        paciente = cursor.fetchone()
        if not paciente:
            flash("Paciente no encontrado.", "danger")
            return redirect('/dashboard/paciente')

        id_paciente = paciente[0]

        cursor.execute(
            "SELECT id_especialidad, nombre FROM especialidad ORDER BY nombre"
        )
        especialidades = cursor.fetchall()

        id_especialidad = request.args.get(
            'id_especialidad',
            especialidades[0][0] if especialidades else None
        )

        cursor.execute("""
            SELECT m.id_medico, u.nombres || ' ' || u.apellidos, e.nombre
            FROM medico m
            JOIN usuario u    ON m.id_usuario = u.id_usuario
            JOIN especialidad e ON m.id_especialidad = e.id_especialidad
            WHERE e.id_especialidad = :1
            ORDER BY u.nombres
        """, [id_especialidad])
        medicos = cursor.fetchall()

        cursor.execute("""
            SELECT d.id_disponibilidad, d.id_medico,
                   TO_CHAR(d.fecha,'DD/MM/YYYY'), d.hora_inicio,
                   u.nombres || ' ' || u.apellidos
            FROM disponibilidad d
            JOIN medico m  ON d.id_medico = m.id_medico
            JOIN usuario u ON m.id_usuario = u.id_usuario
            WHERE d.estado = 'DISPONIBLE'
              AND m.id_especialidad = :1
            ORDER BY d.fecha, d.hora_inicio
        """, [id_especialidad])
        disponibilidades = cursor.fetchall()

        if request.method == 'POST':
            id_disponibilidad = int(request.form['id_disponibilidad'])
            motivo = request.form.get('motivo', '').strip()

            cursor.execute("""
                SELECT id_medico, fecha, hora_inicio
                FROM disponibilidad
                WHERE id_disponibilidad = :1 AND estado = 'DISPONIBLE'
            """, [id_disponibilidad])
            disp = cursor.fetchone()

            if not disp:
                flash("El horario ya no está disponible.", "danger")
                return redirect('/reservar')

            id_medico  = disp[0]
            fecha_cita = disp[1]
            hora_cita  = disp[2]

            cursor.execute("""
                INSERT INTO cita
                    (id_paciente, id_medico, fecha_cita, hora_cita, motivo, estado)
                VALUES (:1, :2, :3, :4, :5, 'PENDIENTE')
            """, [id_paciente, id_medico, fecha_cita, hora_cita, motivo])

            cursor.execute("""
                UPDATE disponibilidad SET estado = 'OCUPADO'
                WHERE id_disponibilidad = :1
            """, [id_disponibilidad])

            conn.commit()
            flash("Cita reservada correctamente.", "success")
            return redirect('/mis-citas')

        return render_template(
            'paciente/reservar.html',
            especialidades=especialidades,
            medicos=medicos,
            disponibilidades=disponibilidades,
            id_especialidad=int(id_especialidad)
        )

    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/paciente')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/paciente')
    finally:
        if conn: conn.close()


@app.route('/mis-citas')
@paciente_required
def mis_citas():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(
            "SELECT id_paciente FROM paciente WHERE id_usuario = :1",
            [session['id_usuario']]
        )
        paciente = cursor.fetchone()
        if not paciente:
            flash("Paciente no encontrado.", "danger")
            return redirect('/dashboard/paciente')

        cursor.execute("""
            SELECT c.id_cita, c.fecha_cita, c.hora_cita,
                   u.nombres || ' ' || u.apellidos medico,
                   e.nombre especialidad, c.estado, c.id_medico
            FROM cita c
            JOIN medico m      ON c.id_medico = m.id_medico
            JOIN usuario u     ON m.id_usuario = u.id_usuario
            JOIN especialidad e ON m.id_especialidad = e.id_especialidad
            WHERE c.id_paciente = :1
            ORDER BY c.fecha_cita DESC
        """, [paciente[0]])
        citas = cursor.fetchall()
        return render_template('paciente/citas.html', citas=citas)

    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/paciente')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/paciente')
    finally:
        if conn: conn.close()


@app.route('/cancelar-cita/<int:id_cita>')
@paciente_required
def cancelar_cita(id_cita):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_medico, fecha_cita, hora_cita
            FROM cita WHERE id_cita = :1
        """, [id_cita])
        cita = cursor.fetchone()
        if not cita:
            flash("Cita no encontrada.", "danger")
            return redirect('/mis-citas')

        cursor.execute(
            "UPDATE cita SET estado = 'CANCELADA' WHERE id_cita = :1",
            [id_cita]
        )
        cursor.execute("""
            UPDATE disponibilidad SET estado = 'DISPONIBLE'
            WHERE id_medico = :1 AND fecha = :2 AND hora_inicio = :3
        """, [cita[0], cita[1], cita[2]])

        conn.commit()
        registrar_log('CANCELAR_CITA', detalle=f'ID cita: {id_cita}')
        crear_notificacion(
            session['id_usuario'],
            f'❌ Tu cita #{id_cita} fue cancelada.',
            'cancelacion'
        )
        flash("Cita cancelada correctamente.", "success")
        return redirect('/mis-citas')

    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/mis-citas')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/mis-citas')
    finally:
        if conn: conn.close()


@app.route('/historial')
@paciente_required
def historial():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(
            "SELECT id_paciente FROM paciente WHERE id_usuario = :1",
            [session['id_usuario']]
        )
        paciente = cursor.fetchone()
        if not paciente:
            flash("Paciente no encontrado.", "danger")
            return redirect('/dashboard/paciente')

        id_paciente = paciente[0]

        cursor.execute("""
            SELECT tc.fecha_interaccion, tc.transcripcion_raw,
                   tc.sintomas_clave, tc.prioridad_ia, e.nombre
            FROM triaje_chatbot tc
            LEFT JOIN especialidad e ON tc.recomendacion_especialidad = e.id_especialidad
            WHERE tc.id_paciente = :1
            ORDER BY tc.fecha_interaccion DESC
        """, [id_paciente])
        triajes = cursor.fetchall()

        cursor.execute("""
            SELECT c.id_cita, c.fecha_cita, c.hora_cita, c.estado,
                   c.motivo, u.nombres || ' ' || u.apellidos, esp.nombre
            FROM cita c
            JOIN medico m      ON c.id_medico = m.id_medico
            JOIN usuario u     ON m.id_usuario = u.id_usuario
            JOIN especialidad esp ON m.id_especialidad = esp.id_especialidad
            WHERE c.id_paciente = :1
            ORDER BY c.fecha_cita DESC
        """, [id_paciente])
        citas = cursor.fetchall()

        cursor.execute("""
            SELECT h.id_cita, h.diagnostico, h.tratamiento,
                   h.observaciones, h.calificacion, h.comentarios
            FROM historial_cita h
            JOIN cita c ON h.id_cita = c.id_cita
            WHERE c.id_paciente = :1
            ORDER BY h.id_cita DESC
        """, [id_paciente])
        historial_medico = cursor.fetchall()

        return render_template(
            'paciente/historial.html',
            triajes=triajes,
            citas=citas,
            historial_medico=historial_medico
        )

    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/paciente')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/paciente')
    finally:
        if conn: conn.close()


# ══════════════════════════════════════════════════════════════════════════════
# CHATBOT / TRIAJE IA
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/chatbot')
@paciente_required
def chatbot_page():
    return render_template('paciente/chatbot.html')


@app.route('/procesar_triaje', methods=['POST'])
@paciente_required
def procesar_triaje():
    data = request.get_json(silent=True)
    if not data or not data.get('mensaje'):
        return jsonify({'status': 'error', 'mensaje': 'Mensaje vacío'}), 400

    resultado = analizar_triaje(data['mensaje'].strip())

    return jsonify({
        'status':        'success',
        'respuesta_bot': resultado['respuesta_bot'],
        'prioridad':     resultado['prioridad'],
        'derivacion':    resultado['nombre_especialidad'],
        'id_especialidad': resultado['id_especialidad']
    })


@app.route('/guardar_triaje', methods=['POST'])
@paciente_required
def guardar_triaje():
    data = request.get_json(silent=True)
    if not data:
        return jsonify({'status': 'error', 'mensaje': 'Payload inválido'}), 400

    transcripcion   = data.get('transcripcion', '')
    sintomas_texto  = data.get('sintomas_clave', '')[:500]
    prioridad       = data.get('prioridad', 'BAJA')
    id_especialidad = int(data.get('id_especialidad', 8))

    conn = get_connection()
    if not conn:
        return jsonify({'status': 'error', 'mensaje': 'Sin conexión Oracle'}), 500

    try:
        cursor = conn.cursor()
        cursor.execute(
            "SELECT id_paciente FROM paciente WHERE id_usuario = :1",
            [session['id_usuario']]
        )
        paciente = cursor.fetchone()
        cursor.close()

        if not paciente:
            return jsonify({'status': 'error', 'mensaje': 'Paciente no encontrado'}), 404

        guardar_triaje_clob(
            conn, paciente[0], transcripcion,
            sintomas_texto, prioridad, id_especialidad
        )
        return jsonify({'status': 'success', 'message': 'Triaje guardado correctamente'})

    except oracledb.DatabaseError as e:
        conn.rollback()
        error_obj = e.args[0]
        return jsonify({
            'status': 'error',
            'mensaje': f'Error Oracle [{error_obj.code}]: {error_obj.message}'
        }), 500
    except Exception as e:
        conn.rollback()
        return jsonify({'status': 'error', 'mensaje': str(e)}), 500
    finally:
        if conn: conn.close()


# ══════════════════════════════════════════════════════════════════════════════
# RESERVA CON FACTURA AUTOMÁTICA
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/confirmar_cita', methods=['POST'])
@paciente_required
def confirmar_cita():
    conn = get_connection()
    if not conn:
        flash("Sin conexión con la base de datos.", "danger")
        return redirect('/reservar')

    try:
        cursor = conn.cursor()

        id_especialidad = request.form.get('especialidad')
        id_medico       = request.form.get('id_medico')
        fecha_cita      = request.form.get('fecha_cita')
        hora_cita       = request.form.get('hora_cita')
        motivo          = request.form.get('motivo', '')

        # Paciente desde sesión (nunca hardcodeado)
        cursor.execute(
            "SELECT id_paciente FROM paciente WHERE id_usuario = :1",
            [session['id_usuario']]
        )
        row = cursor.fetchone()
        if not row:
            flash("No se encontró tu perfil de paciente.", "danger")
            return redirect('/reservar')
        id_paciente = row[0]

        # Tipo de seguro
        cursor.execute(
            "SELECT tipo_seguro FROM paciente WHERE id_paciente = :1",
            [id_paciente]
        )
        res_seguro  = cursor.fetchone()
        tipo_seguro = res_seguro[0] if res_seguro else "PARTICULAR"

        # Precio desde la BD (nunca hardcodeado)
        cursor.execute(
            "SELECT precio_base FROM especialidad WHERE id_especialidad = :1",
            [id_especialidad]
        )
        precio_row  = cursor.fetchone()
        monto_total = float(precio_row[0]) if precio_row else 50.0

        monto_cubierto = monto_total if tipo_seguro == "SIS" else 0.0
        monto_paciente = 0.0        if tipo_seguro == "SIS" else monto_total

        # INSERT cita con RETURNING para obtener el id generado
        id_nueva_cita = cursor.var(int)
        cursor.execute("""
            INSERT INTO cita
                (id_paciente, id_medico, fecha_cita, hora_cita, motivo, estado)
            VALUES
                (:1, :2, TO_DATE(:3,'YYYY-MM-DD'), :4, :5, 'PENDIENTE')
            RETURNING id_cita INTO :6
        """, (id_paciente, id_medico, fecha_cita, hora_cita, motivo, id_nueva_cita))

        id_cita = id_nueva_cita.getvalue()[0]

        # FIX: estado PENDIENTE para SIS, PAGADA para PARTICULAR
        estado_factura = 'PAGADA' if tipo_seguro == 'PARTICULAR' else 'PENDIENTE'

        cursor.execute("""
            INSERT INTO factura
                (id_cita, fecha_factura, tipo_cobertura, monto_total,
                 monto_cubierto, monto_paciente, estado)
            VALUES
                (:1, SYSDATE, :2, :3, :4, :5, :6)
        """, (id_cita, tipo_seguro, monto_total,
               monto_cubierto, monto_paciente, estado_factura))

        conn.commit()
        registrar_log('CREAR_CITA',
                      detalle=f'ID cita: {id_cita} | Médico: {id_medico} | Monto: {monto_total}')
        crear_notificacion(
            session['id_usuario'],
            f'✅ Tu cita fue registrada. Monto a pagar: S/. {monto_paciente:.2f}',
            'cita'
        )
        flash(
            f'¡Cita registrada! '
            f'Monto cubierto por seguro: S/. {monto_cubierto:.2f} — '
            f'Tu pago: S/. {monto_paciente:.2f}',
            'success'
        )
        return redirect('/mis-citas')

    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/reservar')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/reservar')
    finally:
        if conn: conn.close()


# ══════════════════════════════════════════════════════════════════════════════
# MÓDULO MÉDICO
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/doctor/citas')
@medico_required
def medico_citas():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(
            "SELECT id_medico FROM medico WHERE id_usuario = :1",
            [session['id_usuario']]
        )
        medico = cursor.fetchone()
        if not medico:
            flash("Médico no encontrado.", "danger")
            return redirect('/dashboard/medico')

        cursor.execute("""
            SELECT c.id_cita, c.fecha_cita, c.hora_cita,
                   u.nombres || ' ' || u.apellidos paciente,
                   p.dni, c.motivo, c.estado
            FROM cita c
            JOIN paciente p ON c.id_paciente = p.id_paciente
            JOIN usuario u  ON p.id_usuario = u.id_usuario
            WHERE c.id_medico = :1
            ORDER BY c.fecha_cita DESC
        """, [medico[0]])
        citas = cursor.fetchall()
        return render_template('doctor/citas.html', citas=citas)

    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/medico')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/medico')
    finally:
        if conn: conn.close()


@app.route('/doctor/agenda')
@medico_required
def doctor_agenda():
    # FIX: ahora devuelve las citas del médico desde hoy en adelante
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(
            "SELECT id_medico FROM medico WHERE id_usuario = :1",
            [session['id_usuario']]
        )
        medico = cursor.fetchone()
        if not medico:
            flash("Médico no encontrado.", "danger")
            return redirect('/dashboard/medico')

        cursor.execute("""
            SELECT c.id_cita, c.fecha_cita, c.hora_cita,
                   u.nombres || ' ' || u.apellidos,
                   p.dni, c.motivo, c.estado
            FROM cita c
            JOIN paciente p ON c.id_paciente = p.id_paciente
            JOIN usuario u  ON p.id_usuario = u.id_usuario
            WHERE c.id_medico = :1
              AND c.fecha_cita >= TRUNC(SYSDATE)
            ORDER BY c.fecha_cita, c.hora_cita
        """, [medico[0]])
        citas = cursor.fetchall()
        return render_template('doctor/agenda.html', citas=citas)

    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/medico')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/medico')
    finally:
        if conn: conn.close()


@app.route('/doctor/horarios')
@medico_required
def doctor_horarios():
    # FIX: devuelve la disponibilidad del médico logueado
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(
            "SELECT id_medico FROM medico WHERE id_usuario = :1",
            [session['id_usuario']]
        )
        medico = cursor.fetchone()
        if not medico:
            flash("Médico no encontrado.", "danger")
            return redirect('/dashboard/medico')

        cursor.execute("""
            SELECT id_disponibilidad, TO_CHAR(fecha,'DD/MM/YYYY'),
                   hora_inicio, hora_fin, estado
            FROM disponibilidad
            WHERE id_medico = :1
            ORDER BY fecha, hora_inicio
        """, [medico[0]])
        horarios = cursor.fetchall()
        return render_template('doctor/horarios.html', horarios=horarios)

    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/medico')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/medico')
    finally:
        if conn: conn.close()


@app.route('/doctor/atender/<int:id_cita>')
@medico_required
def doctor_atender(id_cita):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT c.id_cita, c.fecha_cita, c.hora_cita,
                   u.nombres || ' ' || u.apellidos paciente,
                   p.dni, c.motivo
            FROM cita c
            JOIN paciente p ON c.id_paciente = p.id_paciente
            JOIN usuario u  ON p.id_usuario = u.id_usuario
            WHERE c.id_cita = :1
        """, [id_cita])
        cita = cursor.fetchone()
        return render_template('doctor/atender_cita.html', cita=cita)

    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/doctor/citas')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/doctor/citas')
    finally:
        if conn: conn.close()


@app.route('/doctor/guardar_atencion', methods=['POST'])
@medico_required
def guardar_atencion():
    # FIX: eliminada la función duplicada guardar_historial
    # FIX: usa IDENTITY de Oracle — no MAX+1
    conn = get_connection()
    try:
        id_cita       = request.form['id_cita']
        diagnostico   = request.form['diagnostico']
        tratamiento   = request.form['tratamiento']
        observaciones = request.form['observaciones']

        cursor = conn.cursor()

        cursor.execute("""
            INSERT INTO historial_cita (id_cita, diagnostico, tratamiento, observaciones)
            VALUES (:1, :2, :3, :4)
        """, [id_cita, diagnostico, tratamiento, observaciones])

        cursor.execute(
            "UPDATE cita SET estado = 'ATENDIDA' WHERE id_cita = :1",
            [id_cita]
        )

        conn.commit()
        registrar_log('REGISTRAR_ATENCION', detalle=f'ID cita: {id_cita}')
        crear_notificacion(
            session['id_usuario'],
            f'📋 Atención de la cita #{id_cita} registrada correctamente.',
            'info'
        )
        flash("Atención registrada exitosamente.", "success")
        return redirect('/doctor/citas')

    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/doctor/citas')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/doctor/citas')
    finally:
        if conn: conn.close()


@app.route('/doctor/dashboard')
@medico_required
def doctor_dashboard():
    return redirect('/dashboard/medico')


# ══════════════════════════════════════════════════════════════════════════════
# MÓDULO ADMIN — USUARIOS
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/admin/usuarios')
@admin_required
def admin_usuarios():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_usuario, nombres, apellidos, correo,
                   telefono, tipo_usuario, estado
            FROM usuario ORDER BY id_usuario
        """)
        usuarios = cursor.fetchall()
        return render_template('admin/usuarios.html', usuarios=usuarios)
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/admin')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/admin')
    finally:
        if conn: conn.close()


@app.route('/admin/usuarios/nuevo')
@admin_required
def nuevo_usuario():
    return render_template('admin/nuevo_usuario.html')


@app.route('/admin/usuarios/guardar', methods=['POST'])
@admin_required
def guardar_usuario():
    nombres      = request.form.get('nombres', '').strip()
    apellidos    = request.form.get('apellidos', '').strip()
    correo       = request.form.get('correo', '').strip()
    clave        = request.form.get('clave', '').strip()
    telefono     = request.form.get('telefono', '').strip()
    tipo_usuario = request.form.get('tipo_usuario', '')

    if not all([nombres, apellidos, correo, clave, tipo_usuario]):
        flash('Todos los campos obligatorios deben estar completos.', 'danger')
        return redirect('/admin/usuarios/nuevo')

    # FIX: hashear la clave antes de guardar
    clave_hash = generate_password_hash(clave)

    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            INSERT INTO usuario
                (nombres, apellidos, correo, clave, telefono, tipo_usuario, estado)
            VALUES (:1, :2, :3, :4, :5, :6, 'ACTIVO')
        """, (nombres, apellidos, correo, clave_hash, telefono, tipo_usuario))
        conn.commit()
        registrar_log('CREAR_USUARIO', detalle=f'Correo: {correo} | Rol: {tipo_usuario}')
        crear_notificacion(
            session['id_usuario'],
            f'👤 Usuario {nombres} {apellidos} ({tipo_usuario}) creado correctamente.',
            'admin'
        )
        flash('Usuario creado correctamente.', 'success')
        return redirect('/admin/usuarios')

    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/usuarios/nuevo')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/usuarios/nuevo')
    finally:
        if conn: conn.close()


@app.route('/admin/usuarios/editar/<int:id_usuario>')
@admin_required
def editar_usuario(id_usuario):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_usuario, nombres, apellidos, correo, clave,
                   telefono, tipo_usuario, estado
            FROM usuario WHERE id_usuario = :1
        """, [id_usuario])
        usuario = cursor.fetchone()
        return render_template('admin/editar_usuario.html', usuario=usuario)
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/usuarios')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/usuarios')
    finally:
        if conn: conn.close()


@app.route('/admin/usuarios/actualizar/<int:id_usuario>', methods=['POST'])
@admin_required
def actualizar_usuario(id_usuario):
    nombres      = request.form['nombres']
    apellidos    = request.form['apellidos']
    correo       = request.form['correo']
    clave        = request.form.get('clave', '').strip()
    telefono     = request.form['telefono']
    tipo_usuario = request.form['tipo_usuario']
    estado       = request.form['estado']

    conn = get_connection()
    try:
        cursor = conn.cursor()

        if clave:
            # FIX: si viene clave nueva, hashearla
            clave_hash = generate_password_hash(clave)
            cursor.execute("""
                UPDATE usuario
                SET nombres=:1, apellidos=:2, correo=:3, clave=:4,
                    telefono=:5, tipo_usuario=:6, estado=:7
                WHERE id_usuario=:8
            """, (nombres, apellidos, correo, clave_hash,
                  telefono, tipo_usuario, estado, id_usuario))
        else:
            # Si no viene clave, no la toca
            cursor.execute("""
                UPDATE usuario
                SET nombres=:1, apellidos=:2, correo=:3,
                    telefono=:4, tipo_usuario=:5, estado=:6
                WHERE id_usuario=:7
            """, (nombres, apellidos, correo,
                  telefono, tipo_usuario, estado, id_usuario))

        conn.commit()
        flash('Usuario actualizado correctamente.', 'success')
        return redirect('/admin/usuarios')

    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect(f'/admin/usuarios/editar/{id_usuario}')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect(f'/admin/usuarios/editar/{id_usuario}')
    finally:
        if conn: conn.close()


@app.route('/admin/usuarios/eliminar/<int:id_usuario>')
@admin_required
def eliminar_usuario(id_usuario):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("DELETE FROM usuario WHERE id_usuario = :1", [id_usuario])
        conn.commit()
        registrar_log('ELIMINAR_USUARIO', detalle=f'ID eliminado: {id_usuario}')
        flash('Usuario eliminado correctamente.', 'success')
        return redirect('/admin/usuarios')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/usuarios')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/usuarios')
    finally:
        if conn: conn.close()


# ══════════════════════════════════════════════════════════════════════════════
# MÓDULO ADMIN — MÉDICOS
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/admin/medicos')
@admin_required
def admin_medicos():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT m.id_medico, u.nombres, u.apellidos,
                   e.nombre, c.nombre, m.cmp
            FROM medico m
            JOIN usuario u      ON m.id_usuario = u.id_usuario
            JOIN especialidad e ON m.id_especialidad = e.id_especialidad
            LEFT JOIN consultorio c ON m.id_consultorio = c.id_consultorio
            ORDER BY m.id_medico
        """)
        medicos = cursor.fetchall()
        return render_template('admin/medicos.html', medicos=medicos)
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/admin')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/admin')
    finally:
        if conn: conn.close()


@app.route('/admin/medicos/nuevo')
@admin_required
def nuevo_medico():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(
            "SELECT id_usuario, nombres, apellidos FROM usuario WHERE tipo_usuario='MEDICO'"
        )
        usuarios = cursor.fetchall()
        cursor.execute("SELECT id_especialidad, nombre FROM especialidad")
        especialidades = cursor.fetchall()
        cursor.execute("SELECT id_consultorio, nombre FROM consultorio")
        consultorios = cursor.fetchall()
        return render_template(
            'admin/nuevo_medico.html',
            usuarios=usuarios,
            especialidades=especialidades,
            consultorios=consultorios
        )
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/medicos')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/medicos')
    finally:
        if conn: conn.close()


@app.route('/admin/medicos/guardar', methods=['POST'])
@admin_required
def guardar_medico():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            INSERT INTO medico (id_usuario, id_especialidad, id_consultorio, cmp)
            VALUES (:1, :2, :3, :4)
        """, (request.form['id_usuario'], request.form['id_especialidad'],
               request.form['id_consultorio'], request.form['cmp']))
        conn.commit()
        flash('Médico registrado correctamente.', 'success')
        return redirect('/admin/medicos')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/medicos/nuevo')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/medicos/nuevo')
    finally:
        if conn: conn.close()


@app.route('/admin/medicos/editar/<int:id_medico>')
@admin_required
def editar_medico(id_medico):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_medico, id_usuario, id_especialidad, id_consultorio, cmp
            FROM medico WHERE id_medico = :1
        """, [id_medico])
        medico = cursor.fetchone()
        cursor.execute(
            "SELECT id_usuario, nombres, apellidos FROM usuario WHERE tipo_usuario='MEDICO'"
        )
        usuarios = cursor.fetchall()
        cursor.execute("SELECT id_especialidad, nombre FROM especialidad")
        especialidades = cursor.fetchall()
        cursor.execute("SELECT id_consultorio, nombre FROM consultorio")
        consultorios = cursor.fetchall()
        return render_template(
            'admin/editar_medico.html',
            medico=medico,
            usuarios=usuarios,
            especialidades=especialidades,
            consultorios=consultorios
        )
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/medicos')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/medicos')
    finally:
        if conn: conn.close()


@app.route('/admin/medicos/actualizar/<int:id_medico>', methods=['POST'])
@admin_required
def actualizar_medico(id_medico):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            UPDATE medico
            SET id_usuario=:1, id_especialidad=:2, id_consultorio=:3, cmp=:4
            WHERE id_medico=:5
        """, (request.form['id_usuario'], request.form['id_especialidad'],
               request.form['id_consultorio'], request.form['cmp'], id_medico))
        conn.commit()
        flash('Médico actualizado correctamente.', 'success')
        return redirect('/admin/medicos')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect(f'/admin/medicos/editar/{id_medico}')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect(f'/admin/medicos/editar/{id_medico}')
    finally:
        if conn: conn.close()


@app.route('/admin/medicos/eliminar/<int:id_medico>')
@admin_required
def eliminar_medico(id_medico):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("DELETE FROM medico WHERE id_medico = :1", [id_medico])
        conn.commit()
        flash('Médico eliminado correctamente.', 'success')
        return redirect('/admin/medicos')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/medicos')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/medicos')
    finally:
        if conn: conn.close()


# ══════════════════════════════════════════════════════════════════════════════
# MÓDULO ADMIN — ESPECIALIDADES
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/admin/especialidades')
@admin_required
def admin_especialidades():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_especialidad, nombre, descripcion, precio_base
            FROM especialidad ORDER BY id_especialidad
        """)
        especialidades = cursor.fetchall()
        return render_template('admin/especialidades.html', especialidades=especialidades)
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/admin')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/admin')
    finally:
        if conn: conn.close()


@app.route('/admin/especialidades/nueva')
@admin_required
def nueva_especialidad():
    return render_template('admin/nueva_especialidad.html')


@app.route('/admin/especialidades/guardar', methods=['POST'])
@admin_required
def guardar_especialidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        nombre      = request.form['nombre']
        descripcion = request.form['descripcion']
        precio_base = float(request.form['precio_base'])

        cursor.execute(
            "SELECT COUNT(*) FROM especialidad WHERE UPPER(nombre) = UPPER(:1)",
            [nombre]
        )
        if cursor.fetchone()[0] > 0:
            flash('La especialidad ya existe.', 'danger')
            return redirect('/admin/especialidades/nueva')

        cursor.execute("""
            INSERT INTO especialidad (nombre, descripcion, precio_base)
            VALUES (:1, :2, :3)
        """, (nombre, descripcion, precio_base))
        conn.commit()
        flash('Especialidad registrada correctamente.', 'success')
        return redirect('/admin/especialidades')

    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/especialidades/nueva')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/especialidades/nueva')
    finally:
        if conn: conn.close()


@app.route('/admin/especialidades/editar/<int:id>')
@admin_required
def editar_especialidad(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_especialidad, nombre, descripcion, precio_base
            FROM especialidad WHERE id_especialidad = :1
        """, [id])
        especialidad = cursor.fetchone()
        return render_template('admin/editar_especialidad.html', especialidad=especialidad)
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/especialidades')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/especialidades')
    finally:
        if conn: conn.close()


@app.route('/admin/especialidades/actualizar', methods=['POST'])
@admin_required
def actualizar_especialidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            UPDATE especialidad
            SET nombre=:1, descripcion=:2, precio_base=:3
            WHERE id_especialidad=:4
        """, (request.form['nombre'], request.form['descripcion'],
               float(request.form['precio_base']), request.form['id_especialidad']))
        conn.commit()
        flash('Especialidad actualizada correctamente.', 'success')
        return redirect('/admin/especialidades')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/especialidades')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/especialidades')
    finally:
        if conn: conn.close()


@app.route('/admin/especialidades/eliminar/<int:id>')
@admin_required
def eliminar_especialidad(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(
            "DELETE FROM especialidad WHERE id_especialidad = :1", [id]
        )
        conn.commit()
        flash('Especialidad eliminada correctamente.', 'success')
        return redirect('/admin/especialidades')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/especialidades')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/especialidades')
    finally:
        if conn: conn.close()


# ══════════════════════════════════════════════════════════════════════════════
# MÓDULO ADMIN — CONSULTORIOS
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/admin/consultorios')
@admin_required
def admin_consultorios():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_consultorio, nombre, ubicacion, capacidad, estado
            FROM consultorio ORDER BY id_consultorio
        """)
        consultorios = cursor.fetchall()
        return render_template('admin/consultorios.html', consultorios=consultorios)
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/admin')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/admin')
    finally:
        if conn: conn.close()


@app.route('/admin/consultorios/nuevo')
@admin_required
def nuevo_consultorio():
    return render_template('admin/nuevo_consultorio.html')


@app.route('/admin/consultorios/guardar', methods=['POST'])
@admin_required
def guardar_consultorio():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            INSERT INTO consultorio (nombre, ubicacion, capacidad, estado)
            VALUES (:1, :2, :3, :4)
        """, (request.form['nombre'], request.form['ubicacion'],
               int(request.form['capacidad']), request.form['estado']))
        conn.commit()
        flash('Consultorio registrado correctamente.', 'success')
        return redirect('/admin/consultorios')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/consultorios/nuevo')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/consultorios/nuevo')
    finally:
        if conn: conn.close()


@app.route('/admin/consultorios/editar/<int:id>')
@admin_required
def editar_consultorio(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_consultorio, nombre, ubicacion, capacidad, estado
            FROM consultorio WHERE id_consultorio = :1
        """, [id])
        consultorio = cursor.fetchone()
        return render_template('admin/editar_consultorio.html', consultorio=consultorio)
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/consultorios')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/consultorios')
    finally:
        if conn: conn.close()


@app.route('/admin/consultorios/actualizar', methods=['POST'])
@admin_required
def actualizar_consultorio():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            UPDATE consultorio
            SET nombre=:1, ubicacion=:2, capacidad=:3, estado=:4
            WHERE id_consultorio=:5
        """, (request.form['nombre'], request.form['ubicacion'],
               int(request.form['capacidad']), request.form['estado'],
               request.form['id_consultorio']))
        conn.commit()
        flash('Consultorio actualizado correctamente.', 'success')
        return redirect('/admin/consultorios')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/consultorios')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/consultorios')
    finally:
        if conn: conn.close()


@app.route('/admin/consultorios/eliminar/<int:id>')
@admin_required
def eliminar_consultorio(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("DELETE FROM consultorio WHERE id_consultorio = :1", [id])
        conn.commit()
        flash('Consultorio eliminado correctamente.', 'success')
        return redirect('/admin/consultorios')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/consultorios')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/consultorios')
    finally:
        if conn: conn.close()


# ══════════════════════════════════════════════════════════════════════════════
# MÓDULO ADMIN — DISPONIBILIDAD
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/admin/disponibilidad')
@admin_required
def admin_disponibilidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT d.id_disponibilidad, m.id_medico,
                   u.nombres, u.apellidos,
                   d.fecha, d.hora_inicio, d.hora_fin, d.estado
            FROM disponibilidad d
            JOIN medico m  ON d.id_medico = m.id_medico
            JOIN usuario u ON m.id_usuario = u.id_usuario
            ORDER BY d.fecha DESC
        """)
        disponibilidad = cursor.fetchall()
        return render_template('admin/disponibilidad.html', disponibilidad=disponibilidad)
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/admin')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/admin')
    finally:
        if conn: conn.close()


@app.route('/admin/disponibilidad/nueva')
@admin_required
def nueva_disponibilidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT m.id_medico, u.nombres || ' ' || u.apellidos
            FROM medico m JOIN usuario u ON m.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        medicos = cursor.fetchall()
        return render_template('admin/nueva_disponibilidad.html', medicos=medicos)
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/disponibilidad')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/disponibilidad')
    finally:
        if conn: conn.close()


@app.route('/admin/disponibilidad/guardar', methods=['POST'])
@admin_required
def guardar_disponibilidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            INSERT INTO disponibilidad
                (id_medico, fecha, hora_inicio, hora_fin, estado)
            VALUES (:1, TO_DATE(:2,'YYYY-MM-DD'), :3, :4, :5)
        """, (request.form['id_medico'], request.form['fecha'],
               request.form['hora_inicio'], request.form['hora_fin'],
               request.form['estado']))
        conn.commit()
        flash('Disponibilidad registrada correctamente.', 'success')
        return redirect('/admin/disponibilidad')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/disponibilidad/nueva')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/disponibilidad/nueva')
    finally:
        if conn: conn.close()


@app.route('/admin/disponibilidad/editar/<int:id>')
@admin_required
def editar_disponibilidad(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_disponibilidad, id_medico,
                   TO_CHAR(fecha,'YYYY-MM-DD'), hora_inicio, hora_fin, estado
            FROM disponibilidad WHERE id_disponibilidad = :1
        """, [id])
        horario = cursor.fetchone()
        cursor.execute("""
            SELECT m.id_medico, u.nombres || ' ' || u.apellidos
            FROM medico m JOIN usuario u ON m.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        medicos = cursor.fetchall()
        return render_template(
            'admin/editar_disponibilidad.html',
            horario=horario, medicos=medicos
        )
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/disponibilidad')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/disponibilidad')
    finally:
        if conn: conn.close()


@app.route('/admin/disponibilidad/actualizar', methods=['POST'])
@admin_required
def actualizar_disponibilidad():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            UPDATE disponibilidad
            SET id_medico=:1, fecha=TO_DATE(:2,'YYYY-MM-DD'),
                hora_inicio=:3, hora_fin=:4, estado=:5
            WHERE id_disponibilidad=:6
        """, (request.form['id_medico'], request.form['fecha'],
               request.form['hora_inicio'], request.form['hora_fin'],
               request.form['estado'], request.form['id_disponibilidad']))
        conn.commit()
        flash('Disponibilidad actualizada correctamente.', 'success')
        return redirect('/admin/disponibilidad')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/disponibilidad')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/disponibilidad')
    finally:
        if conn: conn.close()


@app.route('/admin/disponibilidad/eliminar/<int:id>')
@admin_required
def eliminar_disponibilidad(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(
            "DELETE FROM disponibilidad WHERE id_disponibilidad = :1", [id]
        )
        conn.commit()
        flash('Disponibilidad eliminada correctamente.', 'success')
        return redirect('/admin/disponibilidad')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/disponibilidad')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/disponibilidad')
    finally:
        if conn: conn.close()


# ══════════════════════════════════════════════════════════════════════════════
# MÓDULO ADMIN — CITAS
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/admin/citas')
@admin_required
def admin_citas():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT c.id_cita,
                   up.nombres || ' ' || up.apellidos,
                   um.nombres || ' ' || um.apellidos,
                   TO_CHAR(c.fecha_cita,'DD/MM/YYYY'),
                   c.hora_cita, c.motivo, c.estado
            FROM cita c
            JOIN paciente p ON c.id_paciente = p.id_paciente
            JOIN usuario up ON p.id_usuario = up.id_usuario
            JOIN medico m   ON c.id_medico = m.id_medico
            JOIN usuario um ON m.id_usuario = um.id_usuario
            ORDER BY c.id_cita
        """)
        citas = cursor.fetchall()
        return render_template('admin/citas.html', citas=citas)
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/admin')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/admin')
    finally:
        if conn: conn.close()


@app.route('/admin/citas/nueva')
@admin_required
def nueva_cita():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT p.id_paciente, u.nombres || ' ' || u.apellidos
            FROM paciente p JOIN usuario u ON p.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        pacientes = cursor.fetchall()
        cursor.execute("""
            SELECT m.id_medico, u.nombres || ' ' || u.apellidos
            FROM medico m JOIN usuario u ON m.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        medicos = cursor.fetchall()
        return render_template(
            'admin/nueva_cita.html',
            pacientes=pacientes, medicos=medicos
        )
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/citas')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/citas')
    finally:
        if conn: conn.close()


@app.route('/admin/citas/guardar', methods=['POST'])
@admin_required
def guardar_cita():
    id_paciente = request.form.get('id_paciente')
    id_medico   = request.form.get('id_medico')
    fecha_cita  = request.form.get('fecha_cita')
    hora_cita   = request.form.get('hora_cita')
    motivo      = request.form.get('motivo', '').strip()

    if not all([id_paciente, id_medico, fecha_cita, hora_cita]):
        flash('Todos los campos obligatorios deben estar completos.', 'danger')
        return redirect('/admin/citas/nueva')

    try:
        datetime.strptime(fecha_cita, '%Y-%m-%d')
    except (ValueError, TypeError):
        flash('El formato de la fecha no es válido (YYYY-MM-DD).', 'danger')
        return redirect('/admin/citas/nueva')

    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            INSERT INTO cita
                (id_paciente, id_medico, fecha_cita, hora_cita, motivo, estado)
            VALUES (:1, :2, TO_DATE(:3,'YYYY-MM-DD'), :4, :5, 'PENDIENTE')
        """, (id_paciente, id_medico, fecha_cita, hora_cita, motivo))
        conn.commit()
        flash('Cita registrada correctamente.', 'success')
        return redirect('/admin/citas')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/citas/nueva')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/citas/nueva')
    finally:
        if conn: conn.close()


@app.route('/admin/citas/editar/<int:id>')
@admin_required
def editar_cita(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_cita, id_paciente, id_medico,
                   TO_CHAR(fecha_cita,'YYYY-MM-DD'), hora_cita, motivo, estado
            FROM cita WHERE id_cita = :1
        """, [id])
        cita = cursor.fetchone()
        cursor.execute("""
            SELECT p.id_paciente, u.nombres || ' ' || u.apellidos
            FROM paciente p JOIN usuario u ON p.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        pacientes = cursor.fetchall()
        cursor.execute("""
            SELECT m.id_medico, u.nombres || ' ' || u.apellidos
            FROM medico m JOIN usuario u ON m.id_usuario = u.id_usuario
            ORDER BY u.nombres
        """)
        medicos = cursor.fetchall()
        return render_template(
            'admin/editar_cita.html',
            cita=cita, pacientes=pacientes, medicos=medicos
        )
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/citas')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/citas')
    finally:
        if conn: conn.close()


@app.route('/admin/citas/actualizar', methods=['POST'])
@admin_required
def actualizar_cita():
    id_cita     = request.form.get('id_cita')
    id_paciente = request.form.get('id_paciente')
    id_medico   = request.form.get('id_medico')
    fecha_cita  = request.form.get('fecha_cita')
    hora_cita   = request.form.get('hora_cita')
    motivo      = request.form.get('motivo', '').strip()
    estado      = request.form.get('estado', 'PENDIENTE')

    try:
        datetime.strptime(fecha_cita, '%Y-%m-%d')
    except (ValueError, TypeError):
        flash('El formato de la fecha no es válido.', 'danger')
        return redirect(f'/admin/citas/editar/{id_cita}')

    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            UPDATE cita
            SET id_paciente=:1, id_medico=:2,
                fecha_cita=TO_DATE(:3,'YYYY-MM-DD'),
                hora_cita=:4, motivo=:5, estado=:6
            WHERE id_cita=:7
        """, (id_paciente, id_medico, fecha_cita,
               hora_cita, motivo, estado, id_cita))
        conn.commit()
        flash('Cita actualizada correctamente.', 'success')
        return redirect('/admin/citas')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect(f'/admin/citas/editar/{id_cita}')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect(f'/admin/citas/editar/{id_cita}')
    finally:
        if conn: conn.close()


@app.route('/admin/citas/eliminar/<int:id>')
@admin_required
def eliminar_cita(id):
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("DELETE FROM cita WHERE id_cita = :1", [id])
        conn.commit()
        flash('Cita eliminada correctamente.', 'success')
        return redirect('/admin/citas')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/citas')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/citas')
    finally:
        if conn: conn.close()


# ══════════════════════════════════════════════════════════════════════════════
# MÓDULO ADMIN — FACTURAS
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/admin/facturas')
@admin_required
def admin_facturas():
    conn = get_connection()
    try:
        cursor = conn.cursor()
        # FIX: JOIN completo para mostrar paciente y médico
        cursor.execute("""
            SELECT f.id_factura,
                   TO_CHAR(f.fecha_factura,'DD/MM/YYYY'),
                   f.tipo_cobertura,
                   f.monto_total,
                   f.monto_cubierto,
                   f.monto_paciente,
                   f.estado,
                   up.nombres || ' ' || up.apellidos AS paciente,
                   um.nombres || ' ' || um.apellidos AS medico,
                   f.id_cita
            FROM factura f
            JOIN cita c      ON f.id_cita = c.id_cita
            JOIN paciente p  ON c.id_paciente = p.id_paciente
            JOIN usuario up  ON p.id_usuario = up.id_usuario
            JOIN medico m    ON c.id_medico = m.id_medico
            JOIN usuario um  ON m.id_usuario = um.id_usuario
            ORDER BY f.id_factura DESC
        """)
        facturas = cursor.fetchall()
        return render_template('admin/facturas.html', facturas=facturas)
    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/admin')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/admin')
    finally:
        if conn: conn.close()


@app.route('/admin/facturas/anular/<int:id_factura>')
@admin_required
def anular_factura(id_factura):
    # FIX: nuevo endpoint para anular facturas
    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            UPDATE factura SET estado = 'ANULADA'
            WHERE id_factura = :1
        """, [id_factura])
        conn.commit()
        registrar_log('ANULAR_FACTURA', detalle=f'ID factura: {id_factura}')
        flash('Factura anulada correctamente.', 'success')
        return redirect('/admin/facturas')
    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/admin/facturas')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/admin/facturas')
    finally:
        if conn: conn.close()


# ══════════════════════════════════════════════════════════════════════════════
# MÓDULO ADMIN — REPORTES (PDF y EXCEL)
# ══════════════════════════════════════════════════════════════════════════════

@app.route('/admin/reportes')
@admin_required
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
        cursor.execute("SELECT COUNT(*) FROM triaje_chatbot")
        total_triajes = cursor.fetchone()[0]

        cursor.execute("""
            SELECT e.nombre, COUNT(*)
            FROM cita c
            JOIN medico m      ON c.id_medico = m.id_medico
            JOIN especialidad e ON m.id_especialidad = e.id_especialidad
            GROUP BY e.nombre
        """)
        citas_especialidad = cursor.fetchall()

        cursor.execute("""
            SELECT e.nombre, NVL(SUM(f.monto_total),0)
            FROM factura f
            JOIN cita c        ON f.id_cita = c.id_cita
            JOIN medico m      ON c.id_medico = m.id_medico
            JOIN especialidad e ON m.id_especialidad = e.id_especialidad
            GROUP BY e.nombre ORDER BY 2 DESC
        """)
        ingresos_especialidad = cursor.fetchall()

        cursor.execute("""
            SELECT prioridad_ia, COUNT(*)
            FROM triaje_chatbot
            GROUP BY prioridad_ia ORDER BY COUNT(*) DESC
        """)
        triajes_prioridad = cursor.fetchall()

        cursor.execute("""
            SELECT e.nombre, COUNT(*)
            FROM medico m JOIN especialidad e ON m.id_especialidad = e.id_especialidad
            GROUP BY e.nombre ORDER BY COUNT(*) DESC
        """)
        medicos_especialidad = cursor.fetchall()

        cursor.execute("""
            SELECT estado, COUNT(*) FROM disponibilidad GROUP BY estado
        """)
        disponibilidad_estados = cursor.fetchall()

        cursor.execute("""
            SELECT u.nombres || ' ' || u.apellidos, COUNT(*)
            FROM cita c
            JOIN medico m  ON c.id_medico = m.id_medico
            JOIN usuario u ON m.id_usuario = u.id_usuario
            GROUP BY u.nombres || ' ' || u.apellidos
            ORDER BY COUNT(*) DESC
        """)
        pacientes_por_medico = cursor.fetchall()

        cursor.execute("""
            SELECT e.nombre FROM cita c
            JOIN medico m      ON c.id_medico = m.id_medico
            JOIN especialidad e ON m.id_especialidad = e.id_especialidad
            GROUP BY e.nombre ORDER BY COUNT(*) DESC
            FETCH FIRST 1 ROWS ONLY
        """)
        fila = cursor.fetchone()
        especialidad_top = fila[0] if fila else "Sin datos"

        cursor.execute("""
            SELECT u.nombres || ' ' || u.apellidos
            FROM cita c
            JOIN medico m  ON c.id_medico = m.id_medico
            JOIN usuario u ON m.id_usuario = u.id_usuario
            GROUP BY u.nombres || ' ' || u.apellidos
            ORDER BY COUNT(*) DESC FETCH FIRST 1 ROWS ONLY
        """)
        fila = cursor.fetchone()
        medico_top = fila[0] if fila else "Sin datos"

        cursor.execute("""
            SELECT prioridad_ia FROM (
                SELECT prioridad_ia, COUNT(*) cantidad
                FROM triaje_chatbot GROUP BY prioridad_ia
                ORDER BY cantidad DESC
            ) WHERE ROWNUM = 1
        """)
        fila = cursor.fetchone()
        prioridad_top = fila[0] if fila else "Sin datos"

        cursor.execute("""
            SELECT ROUND(
                SUM(CASE WHEN estado='DISPONIBLE' THEN 1 ELSE 0 END)*100/COUNT(*),2
            ) FROM disponibilidad
        """)
        disponibilidad = cursor.fetchone()[0] or 0

        cursor.execute("""
            SELECT COUNT(*) FROM triaje_chatbot
            WHERE UPPER(prioridad_ia) IN ('ALTA','CRITICA')
        """)
        casos_criticos = cursor.fetchone()[0]

        cursor.execute("""
            SELECT TO_CHAR(fecha_cita,'MM/YYYY'), COUNT(*)
            FROM cita
            GROUP BY TO_CHAR(fecha_cita,'MM/YYYY')
            ORDER BY TO_CHAR(fecha_cita,'MM/YYYY')
        """)
        tendencia_citas = cursor.fetchall()

        if disponibilidad >= 80:
            estado_disponibilidad = "🟢 Alta Disponibilidad"
        elif disponibilidad >= 50:
            estado_disponibilidad = "🟡 Disponibilidad Moderada"
        else:
            estado_disponibilidad = "🔴 Baja Disponibilidad"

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
            labels_especialidad=[r[0] for r in citas_especialidad],
            datos_especialidad=[r[1] for r in citas_especialidad],
            labels_ingresos=[r[0] for r in ingresos_especialidad],
            datos_ingresos=[float(r[1]) for r in ingresos_especialidad],
            labels_triajes=[r[0] for r in triajes_prioridad],
            datos_triajes=[r[1] for r in triajes_prioridad],
            labels_medicos=[r[0] for r in medicos_especialidad],
            datos_medicos=[r[1] for r in medicos_especialidad],
            labels_disponibilidad=[r[0] for r in disponibilidad_estados],
            datos_disponibilidad=[r[1] for r in disponibilidad_estados],
            labels_pacientes=[r[0] for r in pacientes_por_medico],
            datos_pacientes=[r[1] for r in pacientes_por_medico],
            labels_tendencia=[r[0] for r in tendencia_citas],
            datos_tendencia=[r[1] for r in tendencia_citas],
            especialidad_top=especialidad_top,
            medico_top=medico_top,
            prioridad_top=prioridad_top,
            disponibilidad=disponibilidad,
            estado_disponibilidad=estado_disponibilidad,
            casos_criticos=casos_criticos,
            fecha_actualizacion=datetime.now().strftime("%d/%m/%Y %H:%M")
        )

    except oracledb.DatabaseError as e:
        flash(_mensaje_oracle(e), 'danger')
        return redirect('/dashboard/admin')
    except Exception as e:
        flash(f'Error inesperado: {e}', 'danger')
        return redirect('/dashboard/admin')
    finally:
        if conn: conn.close()


@app.route('/admin/reportes/pdf')
@admin_required
def exportar_pdf():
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
        cursor.execute("SELECT COUNT(*) FROM triaje_chatbot")
        total_triajes = cursor.fetchone()[0]

        cursor.execute("""
            SELECT e.nombre FROM cita c
            JOIN medico m      ON c.id_medico = m.id_medico
            JOIN especialidad e ON m.id_especialidad = e.id_especialidad
            GROUP BY e.nombre ORDER BY COUNT(*) DESC
            FETCH FIRST 1 ROWS ONLY
        """)
        fila = cursor.fetchone()
        especialidad_top = fila[0] if fila else "Sin datos"

        cursor.execute("""
            SELECT u.nombres || ' ' || u.apellidos
            FROM cita c
            JOIN medico m  ON c.id_medico = m.id_medico
            JOIN usuario u ON m.id_usuario = u.id_usuario
            GROUP BY u.nombres || ' ' || u.apellidos
            ORDER BY COUNT(*) DESC FETCH FIRST 1 ROWS ONLY
        """)
        fila = cursor.fetchone()
        medico_top = fila[0] if fila else "Sin datos"

        cursor.execute("""
            SELECT prioridad_ia FROM (
                SELECT prioridad_ia, COUNT(*) cantidad
                FROM triaje_chatbot GROUP BY prioridad_ia
                ORDER BY cantidad DESC
            ) WHERE ROWNUM = 1
        """)
        fila = cursor.fetchone()
        prioridad_top = fila[0] if fila else "Sin datos"

        pdf_path = "Reporte_Hospital_San_Jose.pdf"
        doc      = SimpleDocTemplate(pdf_path)
        styles   = getSampleStyleSheet()
        elementos = []

        elementos.append(Paragraph("HOSPITAL SAN JOSÉ DE CHINCHA", styles['Title']))
        elementos.append(Paragraph("REPORTE EJECUTIVO DE BIG DATA Y ANALYTICS", styles['Heading1']))
        elementos.append(Paragraph(f"Fecha: {datetime.now().strftime('%d/%m/%Y %H:%M')}", styles['Normal']))
        elementos.append(Spacer(1, 20))

        elementos.append(Paragraph("RESUMEN GENERAL", styles['Heading2']))
        datos_resumen = [
            ["Indicador", "Cantidad"],
            ["Usuarios",    total_usuarios],
            ["Médicos",     total_medicos],
            ["Citas",       total_citas],
            ["Facturas",    total_facturas],
            ["Triajes IA",  total_triajes],
        ]
        tabla = Table(datos_resumen)
        tabla.setStyle(TableStyle([
            ('BACKGROUND', (0, 0), (-1, 0), colors.HexColor("#D1A93E")),
            ('TEXTCOLOR',  (0, 0), (-1, 0), colors.white),
            ('GRID',       (0, 0), (-1, -1), 1, colors.black),
            ('FONTNAME',   (0, 0), (-1, 0), 'Helvetica-Bold'),
        ]))
        elementos.append(tabla)
        elementos.append(Spacer(1, 20))

        elementos.append(Paragraph("INDICADORES INTELIGENTES", styles['Heading2']))
        datos_ind = [
            ["Indicador",                   "Resultado"],
            ["Especialidad más demandada",   especialidad_top],
            ["Médico con más pacientes",     medico_top],
            ["Prioridad predominante",       prioridad_top],
        ]
        tabla2 = Table(datos_ind)
        tabla2.setStyle(TableStyle([
            ('BACKGROUND', (0, 0), (-1, 0), colors.HexColor("#DFBF44")),
            ('TEXTCOLOR',  (0, 0), (-1, 0), colors.white),
            ('GRID',       (0, 0), (-1, -1), 1, colors.black),
            ('FONTNAME',   (0, 0), (-1, 0), 'Helvetica-Bold'),
        ]))
        elementos.append(tabla2)
        elementos.append(Spacer(1, 20))

        elementos.append(Paragraph("CONCLUSIONES", styles['Heading2']))
        elementos.append(Paragraph(f"• Especialidad más demandada: {especialidad_top}.", styles['Normal']))
        elementos.append(Paragraph(f"• Prioridad IA predominante: {prioridad_top}.", styles['Normal']))
        elementos.append(Paragraph("• Sistema de análisis hospitalario activo.", styles['Normal']))
        elementos.append(Spacer(1, 60))
        elementos.append(Paragraph("____________________________", styles['Normal']))
        elementos.append(Paragraph("Administrador Hospitalario", styles['Normal']))
        elementos.append(Paragraph("Hospital San José de Chincha", styles['Normal']))

        doc.build(elementos)
        return send_file(pdf_path, as_attachment=True)

    except Exception as e:
        flash(f'Error al generar PDF: {e}', 'danger')
        return redirect('/admin/reportes')
    finally:
        if conn: conn.close()


@app.route('/admin/reportes/excel')
@admin_required
def exportar_excel():
    conn = get_connection()
    try:
        wb = Workbook()
        ws = wb.active
        ws.title = "Dashboard Hospital"

        titulo_fill    = PatternFill("solid", fgColor="D1A93E")
        subtitulo_fill = PatternFill("solid", fgColor="F4E4B0")
        borde = Border(
            left=Side(style='thin'), right=Side(style='thin'),
            top=Side(style='thin'),  bottom=Side(style='thin')
        )

        ws.merge_cells('A1:F1')
        ws['A1'] = "HOSPITAL SAN JOSE DE CHINCHA"
        ws['A1'].font      = Font(size=18, bold=True, color="FFFFFF")
        ws['A1'].fill      = titulo_fill
        ws['A1'].alignment = Alignment(horizontal="center")

        ws.merge_cells('A2:F2')
        ws['A2'] = "REPORTE EJECUTIVO BIG DATA Y ANALYTICS"
        ws['A2'].font      = Font(size=14, bold=True)
        ws['A2'].alignment = Alignment(horizontal="center")

        ws.merge_cells('A3:F3')
        ws['A3'] = f"Generado el: {datetime.now().strftime('%d/%m/%Y %H:%M')}"
        ws['A3'].alignment = Alignment(horizontal="center")

        cursor = conn.cursor()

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
            ["Usuarios",   total_usuarios],
            ["Médicos",    total_medicos],
            ["Citas",      total_citas],
            ["Facturas",   total_facturas],
            ["Triajes IA", total_triajes],
        ]
        fila = 6
        for item in datos:
            ws[f'A{fila}'] = item[0]
            ws[f'B{fila}'] = item[1]
            ws[f'A{fila}'].border = borde
            ws[f'B{fila}'].border = borde
            fila += 1

        cursor.execute("""
            SELECT e.nombre, COUNT(*) FROM cita c
            JOIN medico m      ON c.id_medico = m.id_medico
            JOIN especialidad e ON m.id_especialidad = e.id_especialidad
            GROUP BY e.nombre ORDER BY COUNT(*) DESC
        """)
        resultados = cursor.fetchall()

        ws['D5'] = "CITAS POR ESPECIALIDAD"
        ws['D5'].font = Font(bold=True, color="FFFFFF")
        ws['D5'].fill = titulo_fill
        ws['D6'] = "Especialidad"
        ws['E6'] = "Cantidad"
        for c in ['D6', 'E6']:
            ws[c].font = Font(bold=True)
            ws[c].fill = subtitulo_fill

        fila = 7
        for r in resultados:
            ws[f'D{fila}'] = r[0]
            ws[f'E{fila}'] = r[1]
            fila += 1

        chart = BarChart()
        chart.title  = "Citas por Especialidad"
        chart.height = 8
        chart.width  = 15
        data = Reference(ws, min_col=5, min_row=6, max_row=fila - 1)
        cats = Reference(ws, min_col=4, min_row=7, max_row=fila - 1)
        chart.add_data(data, titles_from_data=True)
        chart.set_categories(cats)
        ws.add_chart(chart, "H5")

        cursor.execute("""
            SELECT prioridad_ia, COUNT(*) FROM triaje_chatbot GROUP BY prioridad_ia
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
        labels = Reference(ws, min_col=1, min_row=17, max_row=fila2 - 1)
        data   = Reference(ws, min_col=2, min_row=16, max_row=fila2 - 1)
        pie.add_data(data, titles_from_data=True)
        pie.set_categories(labels)
        ws.add_chart(pie, "H20")

        ws.merge_cells('A25:F25')
        ws['A25'] = "CONCLUSIONES AUTOMÁTICAS"
        ws['A25'].font = Font(size=12, bold=True, color="FFFFFF")
        ws['A25'].fill = titulo_fill
        ws['A26'] = f"Usuarios: {total_usuarios}"
        ws['A27'] = f"Médicos: {total_medicos}"
        ws['A28'] = f"Citas: {total_citas}"
        ws['A29'] = f"Facturas: {total_facturas}"
        ws['A30'] = f"Triajes IA: {total_triajes}"

        ws.merge_cells('D35:F35')
        ws['D35'] = "________________________"
        ws.merge_cells('D36:F36')
        ws['D36'] = "Administración Hospitalaria"

        for col in ws.columns:
            try:
                ws.column_dimensions[col[0].column_letter].width = 25
            except Exception:
                pass

        archivo = "Reporte_Ejecutivo_Hospital.xlsx"
        wb.save(archivo)
        return send_file(archivo, as_attachment=True)

    except Exception as e:
        flash(f'Error al generar Excel: {e}', 'danger')
        return redirect('/admin/reportes')
    finally:
        if conn: conn.close()

# ===============================
# BLUEPRINTS
# ===============================

from routes.recuperar import recuperar_bp
app.register_blueprint(recuperar_bp)

from routes.perfil import perfil_bp
app.register_blueprint(perfil_bp)

from routes.auditoria import auditoria_bp, registrar_log
app.register_blueprint(auditoria_bp)

from routes.notificaciones import notif_bp, crear_notificacion
app.register_blueprint(notif_bp)

from routes.sqlgpt import sqlgpt_bp
app.register_blueprint(sqlgpt_bp)
# ══════════════════════════════════════════════════════════════════════════════
# INICIO
# ══════════════════════════════════════════════════════════════════════════════

if __name__ == '__main__':
    app.run(debug=True, port=5000)
    