import os
import unittest
from unittest.mock import patch

from fastapi.testclient import TestClient

from ai_service import app


class InternalAiApiTests(unittest.TestCase):
    def setUp(self):
        self.client = TestClient(app)
        self.headers = {"X-AI-Service-Token": "test-service-token"}

    def test_health_is_available_when_the_service_token_is_configured(self):
        with patch.dict(os.environ, {"AI_SERVICE_TOKEN": "test-service-token"}):
            response = self.client.get("/health")

        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json(), {"status": "ok"})

    def test_health_reports_missing_service_configuration(self):
        with patch.dict(os.environ, {"AI_SERVICE_TOKEN": ""}):
            response = self.client.get("/health")

        self.assertEqual(response.status_code, 503)
        self.assertEqual(response.json()["status"], "error")

    def test_requires_configured_service_token(self):
        with patch.dict(os.environ, {"AI_SERVICE_TOKEN": ""}):
            response = self.client.post(
                "/internal/ai/v1/triaje",
                json={"mensaje": "Tengo fiebre"},
                headers=self.headers,
            )

        self.assertEqual(response.status_code, 503)

    def test_rejects_invalid_service_token(self):
        with patch.dict(os.environ, {"AI_SERVICE_TOKEN": "expected-token"}):
            response = self.client.post(
                "/internal/ai/v1/triaje",
                json={"mensaje": "Tengo fiebre"},
                headers=self.headers,
            )

        self.assertEqual(response.status_code, 401)

    def test_triage_returns_the_shared_engine_result(self):
        expected = {
            "respuesta_bot": "Respuesta de prueba",
            "orientacion": "Busca atención médica pronto.",
            "prioridad": "BAJA",
            "nombre_especialidad": "Medicina General",
            "id_especialidad": 8,
            "confianza": 0.0,
            "sintomas_detectados": [],
            "banderas_rojas": [],
        }
        with (
            patch.dict(os.environ, {"AI_SERVICE_TOKEN": "test-service-token"}),
            patch("routes.ai_api.analizar_triaje", return_value=expected) as analyze,
        ):
            response = self.client.post(
                "/internal/ai/v1/triaje",
                json={"mensaje": " Tengo fiebre ", "historial": ""},
                headers=self.headers,
            )

        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["respuesta_bot"], "Respuesta de prueba")
        self.assertEqual(response.json()["orientacion"], "Busca atención médica pronto.")
        analyze.assert_called_once_with("Tengo fiebre", "")

    def test_rejects_oversized_triage_input_before_calling_engine(self):
        with (
            patch.dict(os.environ, {"AI_SERVICE_TOKEN": "test-service-token"}),
            patch("routes.ai_api.analizar_triaje") as analyze,
        ):
            response = self.client.post(
                "/internal/ai/v1/triaje",
                json={"mensaje": "x" * 5001},
                headers=self.headers,
            )

        self.assertEqual(response.status_code, 400)
        analyze.assert_not_called()

    def test_rejects_malformed_json(self):
        with patch.dict(os.environ, {"AI_SERVICE_TOKEN": "test-service-token"}):
            response = self.client.post(
                "/internal/ai/v1/triaje",
                content="{",
                headers={
                    **self.headers,
                    "Content-Type": "application/json",
                },
            )

        self.assertEqual(response.status_code, 400)
        self.assertEqual(response.json()["status"], "error")

    def test_sqlgpt_uses_shared_pipeline(self):
        expected = {"status": "success", "sql": "SELECT 1", "columnas": ["1"], "filas": [[1]]}
        with (
            patch.dict(os.environ, {"AI_SERVICE_TOKEN": "test-service-token"}),
            patch("routes.ai_api.consultar_pregunta", return_value=(expected, 200)) as consult,
        ):
            response = self.client.post(
                "/internal/ai/v1/sqlgpt/consultar",
                json={"pregunta": "Conteo de citas"},
                headers=self.headers,
            )

        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json(), expected)
        consult.assert_called_once_with("Conteo de citas")


if __name__ == "__main__":
    unittest.main()
