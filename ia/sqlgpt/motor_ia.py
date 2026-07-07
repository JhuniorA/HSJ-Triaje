# -*- coding: utf-8 -*-
"""
Cliente de IA Generativa — equivalente a la parte de app.py de la guía
que llama a `client.responses.create(...)`.

Se separa en su propio módulo para poder reutilizarlo desde la ruta Flask
(routes/sqlgpt.py) sin mezclar lógica de IA con lógica de Flask.

Requiere en .env:
    OPENAI_API_KEY=sk-...

Nota: si prefieres usar Gemini en vez de OpenAI (como la variante
SQL.zip de tu guía), solo tienes que reemplazar el contenido de la
función `generar_texto()` por la llamada a `google.genai`, manteniendo
la misma firma (recibe un string, devuelve un string). El resto del
proyecto (prompts.py, seguridad.py, routes/sqlgpt.py) no cambia.
"""

import os
from openai import OpenAI

_client = None


def _get_client():
    global _client
    if _client is None:
        api_key = os.getenv("OPENAI_API_KEY", "")
        if not api_key:
            raise RuntimeError(
                "Falta OPENAI_API_KEY en el archivo .env del proyecto."
            )
        _client = OpenAI(api_key=api_key)
    return _client


def generar_texto(prompt: str, modelo: str = "gpt-4o-mini") -> str:
    """Llama al modelo de IA y devuelve el texto de la respuesta."""
    client = _get_client()
    respuesta = client.responses.create(
        model=modelo,
        input=prompt
    )
    return respuesta.output_text
