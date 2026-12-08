import os
from pathlib import Path

import uvicorn
from dotenv import load_dotenv
from fastapi import FastAPI, HTTPException, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

load_dotenv(Path(__file__).resolve().with_name(".env"), override=False)

MAX_CONTENT_LENGTH = 20 * 1024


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
    )
