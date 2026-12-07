# -*- coding: utf-8 -*-
"""
Motor de Triaje Inteligente — Hospital San José.

Arquitectura (2 componentes de IA que colaboran, cada uno resolviendo
un problema distinto, tal como se haría en un sistema experto real):

 1) CLASIFICACIÓN DE ESPECIALIDAD → Machine Learning supervisado
    (TF-IDF + Complement Naive Bayes, entrenado en entrenar_modelo.py).
    Reemplaza la búsqueda literal `if palabra in texto` por un modelo
    estadístico capaz de generalizar a redacciones no vistas.

 2) ESTIMACIÓN DE URGENCIA → Motor de reglas ponderado con "banderas
    rojas" (ia/urgencia.py), igual que un sistema experto de triaje
    hospitalario real (tipo Manchester / ESI), independiente de la
    especialidad.

Ambos combinados producen una recomendación con nivel de confianza,
en vez de una respuesta binaria de "coincide o no coincide".
"""

import os
import re
import json
import joblib

from .urgencia import normalizar, calcular_prioridad

_DIR_ACTUAL = os.path.dirname(os.path.abspath(__file__))
_RUTA_MODELO = os.path.join(_DIR_ACTUAL, 'model', 'modelo_triaje.joblib')
_RUTA_SINTOMAS = os.path.join(_DIR_ACTUAL, 'sintomas.json')

# ── Carga perezosa y única del modelo entrenado y del diccionario ──
_modelo = None
_base_sintomas = None


def _cargar_modelo():
    global _modelo
    if _modelo is None:
        if os.path.exists(_RUTA_MODELO):
            _modelo = joblib.load(_RUTA_MODELO)
        else:
            _modelo = False  # marcador de "no disponible", evita reintentar disco
    return _modelo or None


def _cargar_sintomas():
    global _base_sintomas
    if _base_sintomas is None:
        _base_sintomas = {}
        if os.path.exists(_RUTA_SINTOMAS):
            with open(_RUTA_SINTOMAS, 'r', encoding='utf-8') as f:
                _base_sintomas = json.load(f)
    return _base_sintomas


def _extraer_sintomas_detectados(texto_normalizado: str):
    """
    Extrae qué palabras clave del diccionario aparecen en el texto,
    con manejo simple de negación ("no tengo fiebre" no debe contar
    como síntoma de fiebre). Se usa solo para mostrarle al paciente
    qué detectó el sistema (explicabilidad), no para clasificar.
    """
    base = _cargar_sintomas()
    detectados = []

    for _, info in base.items():
        for sintoma in info.get('palabras', []):
            sintoma_norm = normalizar(sintoma)
            if not sintoma_norm:
                continue
            # \b = límite de palabra real, evita que "tos" coincida
            # dentro de "vomitos" (bug del matching por substring plano).
            match = re.search(r'\b' + re.escape(sintoma_norm) + r'\b', texto_normalizado)
            if match:
                idx = match.start()
                prefijo = texto_normalizado[:idx].split()[-3:]
                if 'no' in prefijo or 'sin' in prefijo:
                    continue  # negado, se ignora
                if sintoma not in detectados:
                    detectados.append(sintoma)
    return detectados


def analizar_triaje(mensaje: str, historial: str = ""):
    """
    Analiza el mensaje (y opcionalmente el historial acumulado de la
    conversación) para determinar especialidad recomendada y prioridad.

    Parámetros:
        mensaje:   último mensaje del paciente.
        historial: texto concatenado de mensajes previos del paciente
                   en la misma sesión de chat (da más contexto al
                   clasificador conforme avanza la conversación).
    """
    texto_contexto = f"{historial} {mensaje}".strip()
    texto_normalizado = normalizar(texto_contexto)

    modelo = _cargar_modelo()
    base = _cargar_sintomas()

    # ── 1) Urgencia: reglas + banderas rojas (siempre se calcula) ──
    info_urgencia = calcular_prioridad(texto_contexto)
    prioridad = info_urgencia['prioridad']
    banderas = info_urgencia['banderas']

    # ── 2) Especialidad: modelo ML si está disponible ──────────────
    id_especialidad = 8
    nombre_especialidad = "Medicina General"
    confianza = 0.0

    if modelo is not None:
        try:
            proba = modelo.predict_proba([texto_contexto])[0]
            clases = modelo.classes_
            mejor_idx = proba.argmax()
            id_especialidad = int(clases[mejor_idx])
            confianza = float(proba[mejor_idx])
            nombre_especialidad = base.get(str(id_especialidad), {}).get(
                'nombre', 'Medicina General'
            )
        except Exception:
            modelo = None  # fallback abajo si algo falla en runtime

    if modelo is None:
        # Fallback: búsqueda literal de palabras clave (comportamiento
        # original), por si el modelo no fue entrenado o falta el archivo.
        for id_esp, info in base.items():
            for sintoma in info.get('palabras', []):
                if normalizar(sintoma) in texto_normalizado:
                    id_especialidad = int(id_esp)
                    nombre_especialidad = info.get('nombre', 'Medicina General')
                    confianza = 0.5
                    break

    sintomas_detectados = _extraer_sintomas_detectados(texto_normalizado)

    # ── 3) Construcción de la respuesta conversacional del bot ─────
    if banderas:
        motivos = ", ".join(b['motivo'] for b in banderas)
        respuesta_bot = (
            f"⚠️ <strong>He detectado señales de alarma</strong> ({motivos}). "
            f"Te recomiendo <strong>buscar atención de emergencia inmediata</strong>, "
            f"no esperes una cita programada."
        )
    elif sintomas_detectados:
        lista = ", ".join(f"<strong>{s}</strong>" for s in sintomas_detectados[:4])
        pct = f"{confianza:.0%}" if confianza else "moderada"
        UMBRAL_CONFIANZA_BAJA = 0.35
        if confianza and confianza < UMBRAL_CONFIANZA_BAJA:
            respuesta_bot = (
                f"He detectado: {lista}, pero no tengo suficiente certeza "
                f"({pct}) para recomendarte una especialidad todavía. "
                f"¿Puedes contarme un poco más sobre cómo empezó y si tienes "
                f"otras molestias asociadas?"
            )
        else:
            respuesta_bot = (
                f"He detectado: {lista}. Según el análisis, te recomiendo "
                f"<strong>{nombre_especialidad}</strong> (confianza del modelo: {pct})."
            )
    else:
        respuesta_bot = (
            "Entendido. Por favor, descríbeme si presentas algún otro síntoma "
            "o malestar para poder orientarte mejor."
        )

    return {
        'respuesta_bot': respuesta_bot,
        'prioridad': prioridad,
        'nombre_especialidad': nombre_especialidad,
        'id_especialidad': id_especialidad,
        'confianza': round(confianza, 4),
        'sintomas_detectados': sintomas_detectados,
        'banderas_rojas': [b['motivo'] for b in banderas],
    }


def resolver_id_especialidad_db(conn, id_modelo: int) -> int:
    """Translate a model label to the matching MySQL specialty primary key."""
    especialidad = _cargar_sintomas().get(str(id_modelo))
    if not especialidad:
        raise ValueError(f"El modelo devolvió una especialidad desconocida: {id_modelo}")

    cursor = conn.cursor()
    try:
        cursor.execute(
            "SELECT id_especialidad FROM especialidad WHERE nombre = %s",
            [especialidad["nombre"]]
        )
        fila = cursor.fetchone()
    finally:
        cursor.close()

    if not fila:
        raise LookupError(
            f"No existe la especialidad '{especialidad['nombre']}' en MySQL."
        )
    return fila[0]


def guardar_triaje_clob(conn, id_paciente, transcripcion, sintomas_texto, prioridad, id_especialidad):
    """
    Guarda la conversación en la columna LONGTEXT de MySQL.
    (sin cambios respecto al comportamiento original)
    """
    cursor = conn.cursor()
    try:
        sql = """
            INSERT INTO triaje_chatbot (id_paciente, transcripcion_raw, sintomas_clave, prioridad_ia, recomendacion_especialidad, fecha_interaccion)
            VALUES (%s, %s, %s, %s, %s, CURRENT_TIMESTAMP)
        """

        cursor.execute(sql, [id_paciente, transcripcion, sintomas_texto, prioridad, id_especialidad])
        conn.commit()
        return True
    except Exception as e:
        conn.rollback()
        raise e
    finally:
        cursor.close()