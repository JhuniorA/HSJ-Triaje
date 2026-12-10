# -*- coding: utf-8 -*-
"""
Prompts para el módulo SQLGPT del Hospital San José.
Prompts para generar consultas MySQL sobre el dominio hospitalario.
"""

from .esquema import ESQUEMA_HOSPITAL
from .seguridad import SQL_RECHAZO_DOMINIO


def generar_prompt_sql(pregunta: str) -> str:
    return f"""
Actúa como Arquitecto de Bases de Datos MySQL Senior y Analista de Datos.

Objetivo:
Generar una consulta SQL válida para MySQL 8 que responda la
pregunta del usuario sobre el sistema del Hospital San José.

Reglas obligatorias:
1. Devuelve únicamente código SQL, sin explicación, sin markdown y sin comillas triples.
2. Genera SOLO consultas SELECT (o WITH ... SELECT).
3. Está PROHIBIDO generar INSERT, UPDATE, DELETE, DROP, ALTER, TRUNCATE,
   MERGE, CREATE, GRANT, REVOKE, EXECUTE o cualquier bloque PL/SQL.
4. Usa sintaxis MySQL 8: LIMIT para limitar filas, CURDATE() para la fecha
   actual, DATE_FORMAT() para fechas y CONCAT() para unir textos.
5. Cuando sea posible, usa la vista VW_CITAS_DETALLE para simplificar el análisis.
6. Si el usuario pide una tendencia, agrupa por mes (DATE_FORMAT(fecha,'%Y-%m')).
7. Si el usuario pide "mayores" o "top", ordena de mayor a menor y usa
   LIMIT 10 salvo que se indique otra cantidad.
8. Si la pregunta es ejecutiva o de resumen, genera una consulta agregada
   (COUNT, SUM, AVG, GROUP BY) útil para un reporte gerencial de salud.
9. Nunca inventes nombres de columnas o tablas que no estén en el esquema.
10. Solo responde preguntas que se puedan contestar con este esquema y que
    estén relacionadas con los datos o la gestión del Hospital San José.
    Rechaza cultura general, matemáticas ajenas a esos datos, programación,
    deportes, chistes y cualquier otro tema fuera de dominio.
11. Si la pregunta está fuera de dominio o no puede responderse usando el
    esquema disponible, devuelve exactamente esta consulta y nada más:
    {SQL_RECHAZO_DOMINIO};

Esquema disponible:
{ESQUEMA_HOSPITAL}

Pregunta del usuario:
{pregunta}
"""


def generar_prompt_insights(pregunta: str, datos: str) -> str:
    return f"""
Analiza los resultados para responder de forma directa a la pregunta.

Pregunta original del usuario:
{pregunta}

Resultados obtenidos desde la base de datos MySQL del hospital:
{datos}

Devuelve solo hallazgos concretos y recomendaciones prácticas en Markdown:
### Hallazgos
- Indica qué muestran los datos, con cifras cuando estén disponibles.
### Recomendaciones
- Propón acciones concretas que se desprendan de esos resultados.

Condiciones:
- Máximo 120 palabras, frases breves y lenguaje claro.
- Omite una sección si los resultados no permiten sustentarla.
- No agregues introducciones, conclusiones genéricas ni explicaciones técnicas.
- No incluyas SQL ni bloques de código.
- No inventes datos ni recomendaciones que no se desprendan de los resultados.
"""
