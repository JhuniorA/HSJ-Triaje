# -*- coding: utf-8 -*-
"""
Prompts para el módulo SQLGPT del Hospital San José.
Equivale a prompts.py de la guía original (generar_prompt_sql /
generar_prompt_insights), adaptado a Oracle y al dominio hospitalario.
"""

from .esquema import ESQUEMA_HOSPITAL


def generar_prompt_sql(pregunta: str) -> str:
    return f"""
Actúa como Arquitecto de Bases de Datos Oracle Senior y Analista de Datos.

Objetivo:
Generar una consulta SQL válida para Oracle Database que responda la
pregunta del usuario sobre el sistema del Hospital San José.

Reglas obligatorias:
1. Devuelve únicamente código SQL, sin explicación, sin markdown y sin comillas triples.
2. Genera SOLO consultas SELECT (o WITH ... SELECT).
3. Está PROHIBIDO generar INSERT, UPDATE, DELETE, DROP, ALTER, TRUNCATE,
   MERGE, CREATE, GRANT, REVOKE, EXECUTE o cualquier bloque PL/SQL.
4. Usa sintaxis compatible con Oracle (FETCH FIRST n ROWS ONLY en vez de
   TOP o LIMIT; TRUNC(SYSDATE) para la fecha actual; concatenación con ||).
5. Cuando sea posible, usa la vista VW_CITAS_DETALLE para simplificar el análisis.
6. Si el usuario pide una tendencia, agrupa por mes (TO_CHAR(fecha,'YYYY-MM')).
7. Si el usuario pide "mayores" o "top", ordena de mayor a menor y usa
   FETCH FIRST 10 ROWS ONLY salvo que se indique otra cantidad.
8. Si la pregunta es ejecutiva o de resumen, genera una consulta agregada
   (COUNT, SUM, AVG, GROUP BY) útil para un reporte gerencial de salud.
9. Nunca inventes nombres de columnas o tablas que no estén en el esquema.

Esquema disponible:
{ESQUEMA_HOSPITAL}

Pregunta del usuario:
{pregunta}
"""


def generar_prompt_insights(pregunta: str, datos: str) -> str:
    return f"""
Actúa como Consultor Senior en Analítica de Datos e Inteligencia Artificial
aplicada a la gestión hospitalaria.

Pregunta original del usuario:
{pregunta}

Resultados obtenidos desde la base de datos Oracle del hospital:
{datos}

Genera una respuesta profesional con esta estructura:
1. Resumen Ejecutivo
2. Hallazgos Clave
3. Recomendaciones Estratégicas

Condiciones:
- Máximo 200 palabras.
- Lenguaje claro, ejecutivo y orientado a la gestión hospitalaria (dirección médica / administración).
- No inventes datos que no aparezcan en los resultados.
"""
