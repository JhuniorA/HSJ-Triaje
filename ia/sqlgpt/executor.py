# -*- coding: utf-8 -*-
"""Ejecuta consultas SQL validadas y devuelve un DataFrame de pandas."""

import pandas as pd
from connection import get_connection


def ejecutar_sql(sql: str) -> pd.DataFrame:
    """
    Ejecuta una sentencia SELECT ya validada como segura y devuelve
    un DataFrame de pandas con los resultados.
    """
    conn = get_connection()
    if not conn:
        raise RuntimeError("No se pudo conectar a la base de datos MySQL.")
    try:
        cursor = conn.cursor()
        cursor.execute(sql)
        rows = cursor.fetchall()
        columns = [column[0] for column in cursor.description]
        return pd.DataFrame(rows, columns=columns)
    finally:
        conn.close()
