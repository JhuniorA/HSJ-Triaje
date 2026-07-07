# -*- coding: utf-8 -*-
"""
Seguridad del SQL generado por IA — equivalente a security.py de la guía,
adaptado a Oracle (la guía original bloqueaba palabras de T-SQL/SQL Server).

Regla de oro: la IA JAMÁS debe poder ejecutar nada que no sea SELECT.
Esta capa es la última línea de defensa, independiente de lo que el
prompt le "pida" al modelo — nunca hay que confiar solo en el prompt.
"""

import re

BLOCKED_KEYWORDS = [
    "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "TRUNCATE",
    "MERGE", "CREATE", "GRANT", "REVOKE", "EXECUTE", "EXEC", "CALL",
    "BEGIN", "DECLARE",              # bloques PL/SQL
    "DBMS_", "UTL_",                 # paquetes Oracle sensibles
]


def limpiar_sql(sql: str) -> str:
    """Quita bloques de markdown ```sql ... ``` si el modelo los incluyó."""
    sql = sql.strip()
    sql = re.sub(r'^```sql', '', sql, flags=re.IGNORECASE).strip()
    sql = sql.replace('```', '').strip()
    if sql.endswith(';'):
        sql = sql[:-1].strip()
    return sql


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
