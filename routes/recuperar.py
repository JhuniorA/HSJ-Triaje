# ═══════════════════════════════════════════════════════════════════════════
# routes/recuperar.py — Módulo de Recuperación de Contraseña
# Hospital San José de Chincha
# ═══════════════════════════════════════════════════════════════════════════
#
# FLUJO:
#   1. /recuperar        → el usuario ingresa su correo
#   2. /verificar_codigo → ingresa el código de 6 dígitos mostrado en pantalla
#   3. /nueva_password   → define su nueva contraseña
#
# CÓMO REGISTRARLO EN app.py (solo 2 líneas nuevas):
#   from routes.recuperar import recuperar_bp
#   app.register_blueprint(recuperar_bp)
#
# QUÉ ELIMINAR DE app.py:
#   - La variable:  codigos_recuperacion = {}
#   - La función:   def generar_codigo(): ...
#   - Las 3 rutas:  /recuperar, /verificar_codigo, /nueva_password
# ═══════════════════════════════════════════════════════════════════════════

import random
import string
from datetime import datetime, timedelta

from flask import (Blueprint, flash, redirect, render_template,
                    request, session, url_for)
from werkzeug.security import generate_password_hash

from connection import get_connection
import oracledb

recuperar_bp = Blueprint('recuperar', __name__)

# Diccionario en memoria: { correo: { 'codigo': str, 'expira': datetime, 'nombre': str } }
_codigos: dict = {}


def _generar_codigo() -> str:
    return ''.join(random.choices(string.digits, k=6))


# ── PASO 1: Solicitar código ──────────────────────────────────────────────────
@recuperar_bp.route('/recuperar', methods=['GET', 'POST'])
def recuperar():
    if request.method == 'POST':
        correo = request.form.get('correo', '').strip().lower()

        conn = get_connection()
        if not conn:
            flash('Sin conexión con la base de datos.', 'danger')
            return redirect(url_for('recuperar.recuperar'))

        try:
            cursor = conn.cursor()
            cursor.execute(
                "SELECT id_usuario, nombres FROM usuario WHERE LOWER(correo)=:1 AND estado='ACTIVO'",
                [correo]
            )
            usuario = cursor.fetchone()
        except oracledb.DatabaseError as e:
            flash(f'Error Oracle: {e}', 'danger')
            return redirect(url_for('recuperar.recuperar'))
        finally:
            conn.close()

        if not usuario:
            flash('Si el correo está registrado, verás el código a continuación.', 'info')
            return redirect(url_for('recuperar.recuperar'))

        codigo = _generar_codigo()
        _codigos[correo] = {
            'codigo': codigo,
            'expira': datetime.now() + timedelta(minutes=5),
            'nombre': usuario[1]
        }

        flash(f'Código para <strong>{usuario[1]}</strong>: '
              f'<span class="font-mono text-2xl font-black tracking-widest text-amber-600">{codigo}</span>'
              f' — válido por 5 minutos.', 'success')

        session['correo_recuperacion_paso'] = correo
        return redirect(url_for('recuperar.verificar_codigo'))

    return render_template('public/recuperar.html')


# ── PASO 2: Verificar código ──────────────────────────────────────────────────
@recuperar_bp.route('/verificar_codigo', methods=['GET', 'POST'])
def verificar_codigo():
    if request.method == 'POST':
        correo = request.form.get('correo', '').strip().lower()
        codigo = request.form.get('codigo', '').strip()

        if correo not in _codigos:
            flash('Primero solicita un código de recuperación.', 'danger')
            return redirect(url_for('recuperar.recuperar'))

        datos = _codigos[correo]

        if datetime.now() > datos['expira']:
            del _codigos[correo]
            flash('El código expiró. Solicita uno nuevo.', 'danger')
            return redirect(url_for('recuperar.recuperar'))

        if codigo != datos['codigo']:
            flash('Código incorrecto. Inténtalo de nuevo.', 'danger')
            return render_template('public/verificar_codigo.html', correo_prefill=correo)

        session['correo_recuperacion'] = correo
        session.pop('correo_recuperacion_paso', None)
        return redirect(url_for('recuperar.nueva_password'))

    correo_prefill = session.get('correo_recuperacion_paso', '')
    return render_template('public/verificar_codigo.html', correo_prefill=correo_prefill)


# ── PASO 3: Nueva contraseña ──────────────────────────────────────────────────
@recuperar_bp.route('/nueva_password', methods=['GET', 'POST'])
def nueva_password():
    if 'correo_recuperacion' not in session:
        flash('Debes verificar tu código primero.', 'danger')
        return redirect(url_for('recuperar.recuperar'))

    correo = session['correo_recuperacion']

    if request.method == 'POST':
        password  = request.form.get('password', '')
        confirmar = request.form.get('confirmar', '')

        if len(password) < 6:
            flash('La contraseña debe tener al menos 6 caracteres.', 'danger')
            return render_template('public/nueva_password.html')

        if password != confirmar:
            flash('Las contraseñas no coinciden.', 'danger')
            return render_template('public/nueva_password.html')

        conn = get_connection()
        if not conn:
            flash('Sin conexión con la base de datos.', 'danger')
            return render_template('public/nueva_password.html')

        try:
            cursor = conn.cursor()
            cursor.execute(
                "UPDATE usuario SET clave=:1 WHERE LOWER(correo)=:2",
                [generate_password_hash(password), correo]
            )
            conn.commit()
        except oracledb.DatabaseError as e:
            conn.rollback()
            flash(f'Error Oracle: {e}', 'danger')
            return render_template('public/nueva_password.html')
        finally:
            conn.close()

        _codigos.pop(correo, None)
        session.pop('correo_recuperacion', None)
        flash('¡Contraseña actualizada correctamente! Ya puedes iniciar sesión.', 'success')
        return redirect(url_for('login'))

    return render_template('public/nueva_password.html')