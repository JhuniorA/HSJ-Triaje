# -*- coding: utf-8 -*-
"""Pipeline compartido del servicio SQLGPT."""

import pandas as pd

from .executor import ejecutar_sql
from .formato_insights import formatear_insights
from .motor_ia import generar_texto
from .prompts import generar_prompt_insights, generar_prompt_sql
from .seguridad import (
    MENSAJE_RECHAZO_DOMINIO,
    es_rechazo_dominio,
    validar_sql_seguro,
)


def _df_a_json(df: pd.DataFrame):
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


def consultar_pregunta(pregunta: str):
    sql_generado = generar_texto(generar_prompt_sql(pregunta))
    es_seguro, resultado = validar_sql_seguro(sql_generado)
    if not es_seguro:
        return {
            "status": "error",
            "sql": sql_generado,
            "mensaje": resultado,
        }, 400

    sql_limpio = resultado
    if es_rechazo_dominio(sql_limpio):
        return {
            "status": "error",
            "sql": sql_limpio,
            "mensaje": MENSAJE_RECHAZO_DOMINIO,
        }, 400

    df = ejecutar_sql(sql_limpio)
    if df.empty:
        return {
            "status": "success",
            "sql": sql_limpio,
            "columnas": list(df.columns),
            "filas": [],
            "insights": formatear_insights("No se encontraron resultados para esta consulta."),
        }, 200

    columnas, filas = _df_a_json(df)
    insights_markdown = generar_texto(generar_prompt_insights(
        pregunta=pregunta,
        datos=df.to_string(index=False),
    ))
    insights = formatear_insights(insights_markdown)
    return {
        "status": "success",
        "sql": sql_limpio,
        "columnas": columnas,
        "filas": filas,
        "insights": insights,
    }, 200
