# ═══════════════════════════════════════════════════════════════════════════
# routes/sqlgpt.py — Módulo "SQLGPT": Conversando con Oracle usando IA
# Hospital San José de Chincha
# ═══════════════════════════════════════════════════════════════════════════
#
# Adaptación de la guía "SQLGPT: Conversando con SQL Server usando IA
# Generativa" a este proyecto: Flask + Oracle en vez de Streamlit + SQL Server.
#
# REQUISITOS antes de usar:
#   1. pip install openai pandas   (agregar a requirements.txt)
#   2. Agregar OPENAI_API_KEY=sk-... a tu archivo .env
#   3. Ejecutar sql/vw_citas_detalle.sql en Oracle (una sola vez)
#
# CÓMO REGISTRAR EN app.py:
#   from routes.sqlgpt import sqlgpt_bp
#   app.register_blueprint(sqlgpt_bp)
# ═══════════════════════════════════════════════════════════════════════════

from flask import Blueprint, render_template, request, jsonify
import pandas as pd

from auth import admin_required
from ia.sqlgpt.prompts import generar_prompt_sql, generar_prompt_insights
from ia.sqlgpt.seguridad import validar_sql_seguro
from ia.sqlgpt.motor_ia import generar_texto
from ia.sqlgpt.executor import ejecutar_sql
from routes.auditoria import registrar_log

sqlgpt_bp = Blueprint('sqlgpt', __name__)


def _df_a_json(df: pd.DataFrame):
    """Convierte un DataFrame a algo serializable en JSON (columnas + filas)."""
    columnas = list(df.columns)
    filas = []
    for _, row in df.iterrows():
        fila = []
        for val in row:
            if pd.isna(val):
                fila.append(None)
            elif isinstance(val, (int, float, str, bool)):
                fila.append(val)
            else:
                fila.append(str(val))
        filas.append(fila)
    return columnas, filas


@sqlgpt_bp.route('/admin/sqlgpt')
@admin_required
def sqlgpt_page():
    return render_template('admin/sqlgpt.html')


@sqlgpt_bp.route('/admin/sqlgpt/consultar', methods=['POST'])
@admin_required
def sqlgpt_consultar():
    data = request.get_json(silent=True)
    pregunta = (data or {}).get('pregunta', '').strip()

    if not pregunta:
        return jsonify({'status': 'error', 'mensaje': 'Escribe una pregunta.'}), 400

    try:
        # 1) Generar SQL con IA
        prompt_sql = generar_prompt_sql(pregunta)
        sql_generado = generar_texto(prompt_sql)

        # 2) Validar que sea SOLO un SELECT seguro
        es_seguro, resultado = validar_sql_seguro(sql_generado)
        if not es_seguro:
            return jsonify({
                'status': 'error',
                'sql': sql_generado,
                'mensaje': resultado
            }), 400
        sql_limpio = resultado

        # 3) Ejecutar contra Oracle
        df = ejecutar_sql(sql_limpio)

        registrar_log('SQLGPT_CONSULTA', detalle=f'Pregunta: {pregunta[:200]}')

        if df.empty:
            return jsonify({
                'status': 'success',
                'sql': sql_limpio,
                'columnas': list(df.columns),
                'filas': [],
                'insights': 'La consulta no devolvió resultados para generar un análisis.'
            })

        columnas, filas = _df_a_json(df)

        # 4) Generar insights ejecutivos con IA a partir de los resultados
        prompt_insights = generar_prompt_insights(
            pregunta=pregunta,
            datos=df.to_string(index=False)
        )
        insights = generar_texto(prompt_insights)

        return jsonify({
            'status': 'success',
            'sql': sql_limpio,
            'columnas': columnas,
            'filas': filas,
            'insights': insights
        })

    except Exception as e:
        return jsonify({'status': 'error', 'mensaje': f'Error: {e}'}), 500
