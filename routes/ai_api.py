import hmac
import os
from typing import Any

from fastapi import APIRouter, Body, Depends, Header, HTTPException
from fastapi.responses import JSONResponse

from ia.motor_triaje import analizar_triaje
from ia.sqlgpt.servicio import consultar_pregunta

ai_api_router = APIRouter()

MAX_MESSAGE_LENGTH = 5000
MAX_QUESTION_LENGTH = 2000


def authenticate_service(
    supplied: str | None = Header(default=None, alias="X-AI-Service-Token"),
) -> None:
    expected = os.getenv("AI_SERVICE_TOKEN", "")
    if not expected:
        raise HTTPException(
            status_code=503,
            detail="Servicio IA no configurado.",
        )
    if supplied is None or not hmac.compare_digest(supplied, expected):
        raise HTTPException(status_code=401, detail="No autorizado.")


@ai_api_router.post(
    "/internal/ai/v1/triaje",
    dependencies=[Depends(authenticate_service)],
)
def analyze_triage(data: Any = Body(...)):
    if not isinstance(data, dict):
        return JSONResponse(
            status_code=400,
            content={"status": "error", "mensaje": "Payload JSON invalido."},
        )

    mensaje = data.get("mensaje")
    historial = data.get("historial", "")
    if not isinstance(mensaje, str) or not mensaje.strip():
        return JSONResponse(
            status_code=400,
            content={"status": "error", "mensaje": "El mensaje es obligatorio."},
        )
    if not isinstance(historial, str):
        return JSONResponse(
            status_code=400,
            content={"status": "error", "mensaje": "El historial debe ser texto."},
        )
    if len(mensaje) > MAX_MESSAGE_LENGTH or len(historial) > MAX_MESSAGE_LENGTH:
        return JSONResponse(
            status_code=400,
            content={"status": "error", "mensaje": "El texto excede el limite permitido."},
        )

    resultado = analizar_triaje(mensaje.strip(), historial.strip())
    return {
        "status": "success",
        "respuesta_bot": resultado["respuesta_bot"],
        "orientacion": resultado["orientacion"],
        "prioridad": resultado["prioridad"],
        "derivacion": resultado["nombre_especialidad"],
        "id_especialidad": resultado["id_especialidad"],
        "confianza": resultado["confianza"],
        "sintomas_detectados": resultado["sintomas_detectados"],
        "banderas_rojas": resultado["banderas_rojas"],
    }


@ai_api_router.post(
    "/internal/ai/v1/sqlgpt/consultar",
    dependencies=[Depends(authenticate_service)],
)
def consult_sqlgpt(data: Any = Body(...)):
    if not isinstance(data, dict):
        return JSONResponse(
            status_code=400,
            content={"status": "error", "mensaje": "Payload JSON invalido."},
        )

    pregunta = data.get("pregunta")
    if not isinstance(pregunta, str) or not pregunta.strip():
        return JSONResponse(
            status_code=400,
            content={"status": "error", "mensaje": "La pregunta es obligatoria."},
        )
    if len(pregunta) > MAX_QUESTION_LENGTH:
        return JSONResponse(
            status_code=400,
            content={"status": "error", "mensaje": "La pregunta es demasiado larga."},
        )

    resultado, status = consultar_pregunta(pregunta.strip())
    return JSONResponse(status_code=status, content=resultado)
