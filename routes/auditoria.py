# ═══════════════════════════════════════════════════════════════════════════
# routes/auditoria.py — Módulo de Auditoría del Sistema
# Hospital San José de Chincha
# ═══════════════════════════════════════════════════════════════════════════
#
# TABLA ORACLE necesaria (ejecutar en SQL Developer antes de usar):
#   Ver archivo: CREAR_TABLA_LOG.sql
#
# CÓMO REGISTRAR EN app.py:
#   from routes.auditoria import auditoria_bp, registrar_log
#   app.register_blueprint(auditoria_bp)
#
# CÓMO USAR en cualquier función de app.py:
#   from routes.auditoria import registrar_log
#   registrar_log('LOGIN_EXITOSO', id_usuario=fila[0])
#   registrar_log('ELIMINAR_USUARIO', id_usuario=session['id_usuario'], detalle=f'ID eliminado: {id_usuario}')
# ═══════════════════════════════════════════════════════════════════════════

from flask import Blueprint, render_template, request, session, flash, redirect
from connection import get_connection
import oracledb

auditoria_bp = Blueprint('auditoria', __name__)


# ─────────────────────────────────────────────────────────────────────────────
# FUNCIÓN PRINCIPAL: registrar_log
# Llama a esta función desde cualquier punto del sistema.
# Es silenciosa: si falla el log, NO interrumpe el flujo de la app.
# ─────────────────────────────────────────────────────────────────────────────
def registrar_log(accion: str, id_usuario: int = None, detalle: str = None):
    """
    Inserta un registro en LOG_SISTEMA.

    Parámetros:
        accion     — Nombre del evento (ej: 'LOGIN_EXITOSO', 'CREAR_CITA')
        id_usuario — ID del usuario que ejecutó la acción (None si es anónimo)
        detalle    — Información adicional opcional (ej: 'ID cita: 42')
    """
    # Si no se pasa id_usuario, intentar tomarlo de la sesión activa
    if id_usuario is None:
        id_usuario = session.get('id_usuario')

    # IP del cliente
    ip = request.remote_addr or '0.0.0.0'

    conn = get_connection()
    if not conn:
        return  # Fallo silencioso — no interrumpe el flujo

    try:
        cursor = conn.cursor()
        cursor.execute("""
            INSERT INTO log_sistema
                (id_usuario, accion, detalle, ip, fecha)
            VALUES
                (:1, :2, :3, :4, SYSTIMESTAMP)
        """, [id_usuario, accion[:100], (detalle or '')[:500], ip])
        conn.commit()
    except Exception:
        pass  # El log nunca debe romper la app
    finally:
        conn.close()


# ─────────────────────────────────────────────────────────────────────────────
# RUTA: /admin/auditoria — Vista del log para el administrador
# ─────────────────────────────────────────────────────────────────────────────
@auditoria_bp.route('/admin/auditoria')
def ver_auditoria():
    if session.get('rol') != 'ADMIN':
        flash('Acceso restringido.', 'danger')
        return redirect('/login')

    # Filtros opcionales por GET
    filtro_accion  = request.args.get('accion', '').strip().upper()
    filtro_usuario = request.args.get('usuario', '').strip()
    filtro_fecha   = request.args.get('fecha', '').strip()

    conn = get_connection()
    try:
        cursor = conn.cursor()

        # Construir WHERE dinámico
        condiciones = []
        params      = []

        if filtro_accion:
            condiciones.append("l.accion LIKE :accion")
            params.append(f'%{filtro_accion}%')
        if filtro_usuario:
            condiciones.append(
                "(LOWER(u.nombres) LIKE :usr OR LOWER(u.correo) LIKE :usr2)"
            )
            params += [f'%{filtro_usuario.lower()}%', f'%{filtro_usuario.lower()}%']
        if filtro_fecha:
            condiciones.append("TRUNC(l.fecha) = TO_DATE(:fecha,'YYYY-MM-DD')")
            params.append(filtro_fecha)

        where = ('WHERE ' + ' AND '.join(condiciones)) if condiciones else ''

        # Ajustar bind variables para oracledb (no puede repetir :usr/:usr2 con lista)
        # Usamos posicionales
        sql = f"""
            SELECT
                l.id_log,
                TO_CHAR(l.fecha, 'DD/MM/YYYY HH24:MI:SS') AS fecha_fmt,
                l.accion,
                NVL(u.nombres || ' ' || u.apellidos, 'Anónimo') AS usuario,
                NVL(u.tipo_usuario, '—') AS rol,
                l.ip,
                NVL(l.detalle, '—') AS detalle
            FROM log_sistema l
            LEFT JOIN usuario u ON l.id_usuario = u.id_usuario
            {where}
            ORDER BY l.fecha DESC
            FETCH FIRST 200 ROWS ONLY
        """
        cursor.execute(sql, params)
        logs = cursor.fetchall()

        # Contadores para el resumen
        cursor.execute("SELECT COUNT(*) FROM log_sistema")
        total = cursor.fetchone()[0]

        cursor.execute(
            "SELECT COUNT(*) FROM log_sistema WHERE TRUNC(fecha) = TRUNC(SYSDATE)"
        )
        hoy = cursor.fetchone()[0]

        cursor.execute("""
            SELECT accion, COUNT(*) FROM log_sistema
            GROUP BY accion ORDER BY COUNT(*) DESC
            FETCH FIRST 5 ROWS ONLY
        """)
        top_acciones = cursor.fetchall()

        return render_template(
            'admin/auditoria.html',
            logs=logs,
            total=total,
            hoy=hoy,
            top_acciones=top_acciones,
            filtro_accion=filtro_accion,
            filtro_usuario=filtro_usuario,
            filtro_fecha=filtro_fecha
        )

    except oracledb.DatabaseError as e:
        flash(f'Error Oracle: {e}', 'danger')
        return redirect('/dashboard/admin')
    finally:
        if conn: conn.close()