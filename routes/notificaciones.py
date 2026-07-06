# ═══════════════════════════════════════════════════════════════════════════
# routes/notificaciones.py — Módulo de Notificaciones Internas
# Hospital San José de Chincha
# ═══════════════════════════════════════════════════════════════════════════
#
# TABLA ORACLE necesaria (ejecutar en SQL Developer antes de usar):
#   Ver archivo: CREAR_TABLA_NOTIFICACIONES.sql
#
# CÓMO REGISTRAR EN app.py:
#   from routes.notificaciones import notif_bp, crear_notificacion
#   app.register_blueprint(notif_bp)
#
# CÓMO USAR desde app.py:
#   crear_notificacion(id_usuario, 'Tu cita fue registrada', 'cita')
# ═══════════════════════════════════════════════════════════════════════════

from flask import Blueprint, jsonify, render_template, request, session, redirect
from connection import get_connection
import oracledb

notif_bp = Blueprint('notificaciones', __name__)


# ─────────────────────────────────────────────────────────────────────────────
# FUNCIÓN PRINCIPAL: crear_notificacion
# Llama a esta desde cualquier parte de app.py para generar una notificación.
# Es silenciosa: si falla, NO interrumpe el flujo de la app.
# ─────────────────────────────────────────────────────────────────────────────
def crear_notificacion(id_usuario: int, mensaje: str, tipo: str = 'info'):
    """
    Inserta una notificación para un usuario.

    Parámetros:
        id_usuario — ID del destinatario
        mensaje    — Texto de la notificación (max 300 chars)
        tipo       — 'info' | 'cita' | 'cancelacion' | 'admin' | 'urgente'
    """
    if not id_usuario:
        return

    conn = get_connection()
    if not conn:
        return

    try:
        cursor = conn.cursor()
        cursor.execute("""
            INSERT INTO notificacion
                (id_usuario, mensaje, tipo, leida, fecha)
            VALUES
                (:1, :2, :3, 0, SYSTIMESTAMP)
        """, [id_usuario, mensaje[:300], tipo])
        conn.commit()
    except Exception:
        pass  # Fallo silencioso
    finally:
        conn.close()


# ─────────────────────────────────────────────────────────────────────────────
# API: contar notificaciones no leídas (para la campana del navbar)
# ─────────────────────────────────────────────────────────────────────────────
@notif_bp.route('/api/notificaciones/count')
def count_notificaciones():
    if 'id_usuario' not in session:
        return jsonify({'count': 0})

    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT COUNT(*) FROM notificacion
            WHERE id_usuario = :1 AND leida = 0
        """, [session['id_usuario']])
        count = cursor.fetchone()[0]
        return jsonify({'count': count})
    except Exception:
        return jsonify({'count': 0})
    finally:
        if conn: conn.close()


# ─────────────────────────────────────────────────────────────────────────────
# API: obtener las últimas 10 notificaciones (para el dropdown de la campana)
# ─────────────────────────────────────────────────────────────────────────────
@notif_bp.route('/api/notificaciones/lista')
def lista_notificaciones():
    if 'id_usuario' not in session:
        return jsonify({'notificaciones': []})

    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            SELECT id_notificacion,
                   mensaje,
                   tipo,
                   leida,
                   TO_CHAR(fecha, 'DD/MM/YYYY HH24:MI') AS fecha_fmt
            FROM notificacion
            WHERE id_usuario = :1
            ORDER BY fecha DESC
            FETCH FIRST 10 ROWS ONLY
        """, [session['id_usuario']])
        rows = cursor.fetchall()
        notifs = [
            {
                'id':     r[0],
                'mensaje': r[1],
                'tipo':    r[2],
                'leida':   r[3],
                'fecha':   r[4]
            }
            for r in rows
        ]
        return jsonify({'notificaciones': notifs})
    except Exception:
        return jsonify({'notificaciones': []})
    finally:
        if conn: conn.close()


# ─────────────────────────────────────────────────────────────────────────────
# Marcar una notificación como leída
# ─────────────────────────────────────────────────────────────────────────────
@notif_bp.route('/api/notificaciones/leer/<int:id_notif>', methods=['POST'])
def marcar_leida(id_notif):
    if 'id_usuario' not in session:
        return jsonify({'ok': False}), 401

    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            UPDATE notificacion SET leida = 1
            WHERE id_notificacion = :1 AND id_usuario = :2
        """, [id_notif, session['id_usuario']])
        conn.commit()
        return jsonify({'ok': True})
    except Exception:
        return jsonify({'ok': False})
    finally:
        if conn: conn.close()


# ─────────────────────────────────────────────────────────────────────────────
# Marcar TODAS como leídas
# ─────────────────────────────────────────────────────────────────────────────
@notif_bp.route('/api/notificaciones/leer_todas', methods=['POST'])
def marcar_todas_leidas():
    if 'id_usuario' not in session:
        return jsonify({'ok': False}), 401

    conn = get_connection()
    try:
        cursor = conn.cursor()
        cursor.execute("""
            UPDATE notificacion SET leida = 1
            WHERE id_usuario = :1 AND leida = 0
        """, [session['id_usuario']])
        conn.commit()
        return jsonify({'ok': True})
    except Exception:
        return jsonify({'ok': False})
    finally:
        if conn: conn.close()