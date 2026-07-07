# -*- coding: utf-8 -*-
"""
Ejecutor de SQL — equivalente a sql_executor.py de la guía original,
pero usando oracledb + la función get_connection() que ya existe en
connection.py (en vez de pyodbc + SQL Server).
"""

import pandas as pd
from connection import get_connection


def ejecutar_sql(sql: str) -> pd.DataFrame:
    """
    Ejecuta una sentencia SELECT ya validada como segura y devuelve
    un DataFrame de pandas con los resultados.
    """
    conn = get_connection()
    if not conn:
        raise RuntimeError("No se pudo conectar a la base de datos Oracle.")
    try:
        return pd.read_sql(sql, conn)
    finally:
        conn.close()
