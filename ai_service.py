import json
import logging
import os
import time
from datetime import datetime, timezone
from pathlib import Path

import uvicorn
from dotenv import load_dotenv
from fastapi import FastAPI, HTTPException, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

load_dotenv(Path(__file__).resolve().with_name(".env"), override=False)

MAX_CONTENT_LENGTH = 20 * 1024
logger = logging.getLogger("hospital.ai")


class JsonLogFormatter(logging.Formatter):
    def format(self, record: logging.LogRecord) -> str:
        entry = {
            "timestamp": datetime.now(timezone.utc).isoformat(),
            "level": record.levelname,
            "logger": record.name,
            "message": record.getMessage(),
        }
        for field in ("method", "path", "status_code", "duration_ms"):
            if hasattr(record, field):
                entry[field] = getattr(record, field)
        return json.dumps(entry, ensure_ascii=False)


if not logger.handlers:
    handler = logging.StreamHandler()
    handler.setFormatter(JsonLogFormatter())
    logger.addHandler(handler)
    logger.propagate = False
logger.setLevel(os.getenv("LOG_LEVEL", "INFO").upper())


def create_app() -> FastAPI:
    from routes.ai_api import ai_api_router

    app = FastAPI(
        title="Hospital San Jose AI Service",
        docs_url=None,
        redoc_url=None,
        openapi_url=None,
    )
    app.include_router(ai_api_router)

    @app.middleware("http")
    async def log_requests(request: Request, call_next):
        started = time.perf_counter()
        response = await call_next(request)
        logger.info(
            "request_completed",
            extra={
                "method": request.method,
                "path": request.url.path,
                "status_code": response.status_code,
                "duration_ms": round((time.perf_counter() - started) * 1000, 2),
            },
        )
        return response

    @app.middleware("http")
    async def enforce_content_length(request: Request, call_next):
        content_length = request.headers.get("content-length")
        if content_length:
            try:
                body_size = int(content_length)
            except ValueError:
                return JSONResponse(
                    status_code=400,
                    content={"status": "error", "mensaje": "Content-Length invalido."},
                )
            if body_size > MAX_CONTENT_LENGTH:
                return JSONResponse(
                    status_code=413,
                    content={"status": "error", "mensaje": "El cuerpo excede el limite permitido."},
                )
        return await call_next(request)

    @app.exception_handler(HTTPException)
    async def handle_http_error(_request: Request, exception: HTTPException):
        return JSONResponse(
            status_code=exception.status_code,
            content={"status": "error", "mensaje": str(exception.detail)},
            headers=exception.headers,
        )

    @app.exception_handler(RequestValidationError)
    async def handle_invalid_request(_request: Request, _exception: RequestValidationError):
        return JSONResponse(
            status_code=400,
            content={"status": "error", "mensaje": "Payload JSON invalido."},
        )

    @app.get("/health")
    def health():
        if not os.getenv("AI_SERVICE_TOKEN", "").strip():
            return JSONResponse(
                status_code=503,
                content={
                    "status": "error",
                    "mensaje": "AI_SERVICE_TOKEN no está configurado.",
                },
            )
        return {"status": "ok"}

    return app


app = create_app()


if __name__ == "__main__":
    uvicorn.run(
        app,
        host=os.getenv("AI_SERVICE_HOST", "127.0.0.1"),
        port=int(os.getenv("AI_SERVICE_PORT", "5001")),
        log_level="info",
        log_config=None,
    )
