# ═══════════════════════════════════════════════════════════════════════════
# routes/perfil.py — Módulo Perfil de Usuario
# Hospital San José de Chincha
# ═══════════════════════════════════════════════════════════════════════════
#
# CÓMO REGISTRARLO EN app.py (añadir junto al blueprint de recuperar):
#   from routes.perfil import perfil_bp
#   app.register_blueprint(perfil_bp)
#
# RUTAS QUE EXPONE:
#   GET  /perfil          → ver y editar perfil (datos comunes)
#   POST /perfil/guardar  → guarda cambios de nombres/teléfono/correo
#   POST /perfil/password → cambia contraseña
# ═══════════════════════════════════════════════════════════════════════════

from flask import Blueprint, flash, redirect, render_template, request, session, url_for
from werkzeug.security import check_password_hash, generate_password_hash
from connection import get_connection
import oracledb

perfil_bp = Blueprint('perfil', __name__)


def _msg_oracle(e: oracledb.DatabaseError) -> str:
    code = e.args[0].code
    return {
        1:    "El correo ingresado ya está en uso por otra cuenta.",
        1400: "Campo obligatorio vacío.",
    }.get(code, f"Error Oracle ORA-{code:05d}. Contacta al administrador.")


# ── Ver y editar perfil ───────────────────────────────────────────────────────
@perfil_bp.route('/perfil')
def ver_perfil():
    if 'id_usuario' not in session:
        flash('Debes iniciar sesión.', 'danger')
        return redirect('/login')

    conn = get_connection()
    try:
        cursor = conn.cursor()

        # Datos comunes del usuario
        cursor.execute("""
            SELECT id_usuario, nombres, apellidos, correo, telefono, tipo_usuario, estado
            FROM usuario WHERE id_usuario = :1
        """, [session['id_usuario']])
        usuario = cursor.fetchone()

        # Datos extra según rol
        extra = None
        if session.get('rol') == 'PACIENTE':
            cursor.execute("""
                SELECT dni, TO_CHAR(fecha_nacimiento,'YYYY-MM-DD'),
                       sexo, direccion, tipo_seguro, nro_seguro
                FROM paciente WHERE id_usuario = :1
            """, [session['id_usuario']])
            extra = cursor.fetchone()

        elif session.get('rol') == 'MEDICO':
            cursor.execute("""
                SELECT m.cmp, e.nombre, c.nombre
                FROM medico m
                LEFT JOIN especialidad e ON m.id_especialidad = e.id_especialidad
                LEFT JOIN consultorio  c ON m.id_consultorio  = c.id_consultorio
                WHERE m.id_usuario = :1
            """, [session['id_usuario']])
            extra = cursor.fetchone()

        return render_template('perfil/perfil.html', usuario=usuario, extra=extra)

    except oracledb.DatabaseError as e:
        flash(_msg_oracle(e), 'danger')
        return redirect('/')
    finally:
        if conn: conn.close()


# ── Guardar datos personales ──────────────────────────────────────────────────
@perfil_bp.route('/perfil/guardar', methods=['POST'])
def guardar_perfil():
    if 'id_usuario' not in session:
        return redirect('/login')

    nombres   = request.form.get('nombres', '').strip()
    apellidos = request.form.get('apellidos', '').strip()
    correo    = request.form.get('correo', '').strip()
    telefono  = request.form.get('telefono', '').strip()

    if not all([nombres, apellidos, correo]):
        flash('Nombres, apellidos y correo son obligatorios.', 'danger')
        return redirect(url_for('perfil.ver_perfil'))

    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            UPDATE usuario
            SET nombres=:1, apellidos=:2, correo=:3, telefono=:4
            WHERE id_usuario=:5
        """, [nombres, apellidos, correo, telefono, session['id_usuario']])

        # Si es paciente, actualizar también sus datos clínicos
        if session.get('rol') == 'PACIENTE':
            direccion   = request.form.get('direccion', '').strip()
            nro_seguro  = request.form.get('nro_seguro', '').strip()
            cursor.execute("""
                UPDATE paciente
                SET direccion=:1, nro_seguro=:2
                WHERE id_usuario=:3
            """, [direccion, nro_seguro, session['id_usuario']])

        conn.commit()

        # Actualizar nombre en sesión si cambió
        session['nombre'] = f"{nombres} {apellidos}"
        flash('Perfil actualizado correctamente.', 'success')

    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_msg_oracle(e), 'danger')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
    finally:
        if conn: conn.close()

    return redirect(url_for('perfil.ver_perfil'))


# ── Cambiar contraseña ────────────────────────────────────────────────────────
@perfil_bp.route('/perfil/password', methods=['POST'])
def cambiar_password():
    if 'id_usuario' not in session:
        return redirect('/login')

    actual    = request.form.get('password_actual', '')
    nueva     = request.form.get('password_nueva', '')
    confirmar = request.form.get('password_confirmar', '')

    if len(nueva) < 6:
        flash('La nueva contraseña debe tener al menos 6 caracteres.', 'danger')
        return redirect(url_for('perfil.ver_perfil'))

    if nueva != confirmar:
        flash('Las contraseñas nuevas no coinciden.', 'danger')
        return redirect(url_for('perfil.ver_perfil'))

    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute(
            "SELECT clave FROM usuario WHERE id_usuario = :1",
            [session['id_usuario']]
        )
        fila = cursor.fetchone()

        if not fila or not check_password_hash(fila[0], actual):
            flash('La contraseña actual es incorrecta.', 'danger')
            return redirect(url_for('perfil.ver_perfil'))

        cursor.execute(
            "UPDATE usuario SET clave=:1 WHERE id_usuario=:2",
            [generate_password_hash(nueva), session['id_usuario']]
        )
        conn.commit()
        flash('Contraseña cambiada correctamente.', 'success')

    except oracledb.DatabaseError as e:
        conn.rollback()
        flash(_msg_oracle(e), 'danger')
    except Exception as e:
        conn.rollback()
        flash(f'Error inesperado: {e}', 'danger')
    finally:
        if conn: conn.close()

    return redirect(url_for('perfil.ver_perfil'))