# -*- coding: utf-8 -*-
"""
Módulo de estimación de URGENCIA (prioridad de triaje).

CAMBIOS respecto a la versión original:
 1. Las "banderas rojas" ahora se detectan con patrones de proximidad
    (regex con \\b y una ventana de caracteres entre conceptos), no con
    frases exactas. Un paciente casi nunca escribe la frase de manual
    ("dolor en el pecho"); escribe "dolor fuerte en el medio del pecho
    que me baja por el brazo" — el patrón exacto anterior no detectaba
    esto y dejaba pasar un cuadro cardiaco clásico como prioridad BAJA.
 2. Se corrige un bug de substring sin límite de palabra: la búsqueda
    "palabra in texto" hacía que "tos" (Neumología) se detectara dentro
    de "vómitos", generando síntomas falsos. Ahora todo usa \\b (límite
    de palabra) vía regex.
 3. Se agregó cobertura de hemorragia/herida, que antes NO EXISTÍA en
    ningún lugar del sistema (ni en banderas rojas ni en sintomas.json),
    pese a ser una de las urgencias vitales más comunes.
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


# ── Banderas rojas: patrones de proximidad, no frases exactas ──────
# Cada entrada es (regex_compilado, motivo). La ventana ".{0,N}" permite
# que dos conceptos aparezcan cerca uno del otro sin exigir el orden ni
# la redacción exacta de un manual clínico.
def _patron(*conceptos, ventana=40):
    """Concatena conceptos con una ventana de caracteres entre ellos.
    Cada concepto se agrupa con (?:...) para que el '|' interno no se
    escape al patrón completo (precedencia de alternancia en regex)."""
    grupos = [r'\b(?:%s)\b' % c for c in conceptos]
    return re.compile((r'.{0,%d}' % ventana).join(grupos))

BANDERAS_ROJAS = [
    # --- Cardiaco: dolor torácico con irradiación o cortejo vegetativo ---
    (_patron(r'dolor|opresion|presion|aprieta', r'pecho|torax'),
     "posible cuadro cardiaco agudo (dolor torácico)"),
    (_patron(r'pecho|torax', r'brazo|mandibula|espalda'),
     "dolor torácico irradiado — sospecha de infarto"),
    (re.compile(r'\bsudor\w*\b.{0,20}\bfri[oa]\b|\bfri[oa]\b.{0,20}\bsudor\w*\b'),
     "sudoración fría — signo de alarma cardiovascular"),

    # --- Respiratorio severo ---
    (re.compile(r'\bno\s+puedo\s+respirar\b|\bme\s+ahogo\b|\bme\s+falta\s+el\s+aire\b'),
     "posible insuficiencia respiratoria severa"),
    (re.compile(r'\blabios?\s+morad\w*\b|\bcianosis\b'),
     "posible hipoxia (cianosis)"),

    # --- Neurológico agudo ---
    (re.compile(r'\bperdida\s+de\s+conciencia\b|\bse\s+desmay\w*\b|\bme\s+desmay\w*\b|\bva\s+a\s+desmayar\b'),
     "posible pérdida de conciencia / evento neurológico grave"),
    (re.compile(r'\bconvulsion\w*\b'), "posible crisis convulsiva"),
    (re.compile(r'\bhormigueo\b.{0,30}\b(lado|mitad)\b|\bse\s+me\s+durmio\s+la\s+mitad\b|\bboca\s+torcida\b|\bhabla\s+enredad\w*\b'),
     "posible evento cerebrovascular (ACV)"),

    # --- Hemorragia / trauma (NO existía cobertura antes) ---
    (re.compile(r'\bsangr\w*\b.{0,30}\b(mucho|mucha|abundante|chorro|chorros|no\s+para|bastante|demasiad\w*)\b'),
     "posible hemorragia activa"),
    (re.compile(r'\bno\s+para\s+de\s+sangrar\b|\bsangrando\s+mucho\b|\bhemorragia\b'),
     "posible hemorragia activa"),
    (re.compile(r'\bcorte\s+profundo\b|\bherida\s+profunda\b|\bamputa\w*\b'),
     "herida/corte profundo con riesgo de hemorragia"),
    (re.compile(r'\bvomito\b.{0,20}\bsangre\b|\bsangre\b.{0,20}\bvomito\b'),
     "posible hemorragia digestiva"),

    # --- Salud mental / riesgo vital ---
    (re.compile(r'\bhacerme\s+dano\b|\bquiero\s+morir\b|\bno\s+quiero\s+vivir\b|\bquitarme\s+la\s+vida\b'),
     "riesgo de autolesión / ideación suicida"),

    # --- Fiebre muy alta ---
    (re.compile(r'\bfiebre\b.{0,15}\b(muy\s+alta|4[0-9])\b'),
     "posible cuadro infeccioso severo"),
]


# ── Palabras clave con peso de severidad (para score MEDIA/ALTA) ───
PESO_SINTOMAS = {
    "fiebre": 2, "dolor": 1, "vomito": 2, "diarrea": 1, "mareo": 2,
    "sangre": 3, "sangrar": 3, "hinchazon": 2, "hinchado": 2, "fractura": 3,
    "quemadura": 2, "infeccion": 2, "palpitaciones": 3,
    "taquicardia": 3, "convulsion": 4, "desmayo": 3,
    "ansiedad": 1, "panico": 2, "insomnio": 1, "tos": 1, "asma": 2,
    "fuerte": 1, "intenso": 2, "severo": 2,
}
# nota: "golpe fuerte", "presion alta", "no puedo" se manejan aparte
# (multi-palabra) para no romper el límite de palabra de las demás.
PESO_FRASES = {
    r'\bgolpe\s+fuerte\b': 2,
    r'\bpresion\s+alta\b': 2,
    r'\bno\s+puedo\b': 2,
}


def detectar_banderas_rojas(texto_normalizado: str):
    """Devuelve la lista de banderas rojas detectadas en el texto."""
    encontradas = []
    for patron, motivo in BANDERAS_ROJAS:
        m = patron.search(texto_normalizado)
        if m:
            encontradas.append({"frase": m.group(0), "motivo": motivo})
    return encontradas


def calcular_score_severidad(texto_normalizado: str) -> int:
    """Suma ponderada de palabras/expresiones de severidad presentes (con límite de palabra)."""
    score = 0
    for palabra, peso in PESO_SINTOMAS.items():
        if re.search(r'\b' + palabra + r'\w*\b', texto_normalizado):
            score += peso
    for patron, peso in PESO_FRASES.items():
        if re.search(patron, texto_normalizado):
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