# -*- coding: utf-8 -*-
"""
Módulo de estimación de URGENCIA (prioridad de triaje).

Se separa intencionalmente de la clasificación de especialidad porque
son dos problemas distintos:
  - ¿A qué especialidad debo derivar? -> Clasificador ML (motor_triaje.py)
  - ¿Qué tan urgente es la atención?  -> Motor de reglas ponderadas
    inspirado en escalas de triaje reales (tipo Manchester / ESI), donde
    ciertas combinaciones de síntomas ("banderas rojas") elevan la
    prioridad de forma independiente a la especialidad detectada.

Esto imita cómo funciona el triaje en un hospital real: una enfermera no
prioriza según la especialidad, sino según el riesgo vital inmediato.
"""

import re
import unicodedata

# ── Normalización de texto ──────────────────────────────────────────
def normalizar(texto: str) -> str:
    """minúsculas + sin tildes, para robustez ante variaciones del usuario."""
    texto = texto.lower().strip()
    texto = unicodedata.normalize('NFD', texto)
    texto = ''.join(c for c in texto if unicodedata.category(c) != 'Mn')
    texto = re.sub(r'[^a-z0-9\s]', ' ', texto)
    texto = re.sub(r'\s+', ' ', texto)
    return texto


# ── Banderas rojas: presencia = urgencia CRÍTICA inmediata ─────────
# Cada bandera roja representa un signo de alarma reconocido clínicamente.
BANDERAS_ROJAS = {
    "dolor en el pecho": "posible cuadro cardiaco agudo",
    "dolor pecho": "posible cuadro cardiaco agudo",
    "opresion en el pecho": "posible cuadro cardiaco agudo",
    "dificultad para respirar": "posible insuficiencia respiratoria",
    "no puedo respirar": "posible insuficiencia respiratoria severa",
    "me ahogo": "posible insuficiencia respiratoria",
    "perdida de conciencia": "posible evento neurológico grave",
    "me desmaye": "posible evento neurológico grave",
    "convulsion": "posible crisis convulsiva",
    "sangrado abundante": "posible hemorragia activa",
    "sangro mucho": "posible hemorragia activa",
    "vomito con sangre": "posible hemorragia digestiva",
    "hacerme dano": "riesgo de autolesión",
    "quiero morir": "riesgo de ideación suicida",
    "no quiero vivir": "riesgo de ideación suicida",
    "hormigueo en un lado del cuerpo": "posible evento cerebrovascular",
    "se me durmio la mitad del cuerpo": "posible evento cerebrovascular",
    "fiebre muy alta": "posible cuadro infeccioso severo",
    "labios morados": "posible hipoxia",
}

# ── Palabras clave con peso de severidad (para score MEDIA/ALTA) ───
PESO_SINTOMAS = {
    "fiebre": 2, "dolor": 1, "vomito": 2, "diarrea": 1, "mareo": 2,
    "sangre": 3, "hinchazon": 2, "hinchado": 2, "fractura": 3,
    "golpe fuerte": 2, "quemadura": 2, "infeccion": 2, "palpitaciones": 3,
    "taquicardia": 3, "presion alta": 2, "convulsion": 4, "desmayo": 3,
    "ansiedad": 1, "panico": 2, "insomnio": 1, "tos": 1, "asma": 2,
    "fuerte": 1, "intenso": 2, "severo": 2, "no puedo": 2,
}


def detectar_banderas_rojas(texto_normalizado: str):
    """Devuelve la lista de banderas rojas detectadas en el texto."""
    encontradas = []
    for frase, motivo in BANDERAS_ROJAS.items():
        if frase in texto_normalizado:
            encontradas.append({"frase": frase, "motivo": motivo})
    return encontradas


def calcular_score_severidad(texto_normalizado: str) -> int:
    """Suma ponderada de palabras/expresiones de severidad presentes."""
    score = 0
    for palabra, peso in PESO_SINTOMAS.items():
        if palabra in texto_normalizado:
            score += peso
    return score


def calcular_prioridad(texto_original: str):
    """
    Determina la prioridad de triaje (BAJA / MEDIA / ALTA / CRITICA)
    a partir del texto acumulado de la conversación.

    Retorna un dict con:
        prioridad, score, banderas (detalle de banderas rojas activadas)
    """
    texto_normalizado = normalizar(texto_original)

    banderas = detectar_banderas_rojas(texto_normalizado)
    if banderas:
        return {
            "prioridad": "CRITICA",
            "score": 99,
            "banderas": banderas,
        }

    score = calcular_score_severidad(texto_normalizado)

    if score >= 7:
        prioridad = "ALTA"
    elif score >= 3:
        prioridad = "MEDIA"
    else:
        prioridad = "BAJA"

    return {
        "prioridad": prioridad,
        "score": score,
        "banderas": [],
    }
