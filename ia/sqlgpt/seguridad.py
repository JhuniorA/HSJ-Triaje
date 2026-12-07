# -*- coding: utf-8 -*-
"""
Seguridad del SQL generado por IA para MySQL.

Regla de oro: la IA JAMÁS debe poder ejecutar nada que no sea SELECT.
Esta capa es la última línea de defensa, independiente de lo que el
prompt le "pida" al modelo — nunca hay que confiar solo en el prompt.
"""

import re

MENSAJE_RECHAZO_DOMINIO = (
    "Error: Solo se permiten consultas sobre la base de datos y gestión "
    "del Hospital San José."
)
SQL_RECHAZO_DOMINIO = (
    f"SELECT '{MENSAJE_RECHAZO_DOMINIO}' AS error_sistema"
)

BLOCKED_KEYWORDS = [
    "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "TRUNCATE",
    "MERGE", "CREATE", "GRANT", "REVOKE", "EXECUTE", "EXEC", "CALL",
    "BEGIN", "DECLARE",
    "INTO OUTFILE", "INTO DUMPFILE", "LOAD_FILE",
]


def limpiar_sql(sql: str) -> str:
    """Quita bloques de markdown ```sql ... ``` si el modelo los incluyó."""
    sql = sql.strip()
    sql = re.sub(r'^```sql', '', sql, flags=re.IGNORECASE).strip()
    sql = sql.replace('```', '').strip()
    if sql.endswith(';'):
        sql = sql[:-1].strip()
    return sql


def es_rechazo_dominio(sql: str) -> bool:
    """Recognize the exact refusal SELECT so the backend never runs it."""
    normalizado = " ".join(limpiar_sql(sql).split()).casefold()
    esperado = " ".join(SQL_RECHAZO_DOMINIO.split()).casefold()
    return normalizado == esperado


def validar_sql_seguro(sql: str):
    """
    Devuelve (es_seguro: bool, sql_limpio_o_mensaje_error: str).

    Reglas:
      1. Solo se permite una única sentencia SELECT.
      2. Ninguna palabra de la lista negra puede aparecer.
      3. No se permite apilar sentencias con ';'.
    """
    sql_limpio = limpiar_sql(sql)
    sql_upper = sql_limpio.upper()

    if not sql_upper.startswith("SELECT") and not sql_upper.startswith("WITH"):
        return False, "La consulta fue bloqueada: solo se permiten sentencias SELECT."

    for keyword in BLOCKED_KEYWORDS:
        pattern = rf"\b{re.escape(keyword)}\b"
        if re.search(pattern, sql_upper):
            return False, f"La consulta fue bloqueada por contener la palabra restringida: {keyword}."

    if ";" in sql_limpio:
        return False, "La consulta fue bloqueada porque contiene múltiples sentencias."

    return True, sql_limpio
