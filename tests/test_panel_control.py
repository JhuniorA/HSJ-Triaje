import queue
import unittest
from unittest.mock import patch

import panel_control
from panel_control import HospitalControlPanel


class FakeResponse:
    status = 200

    def __init__(self, body):
        self.body = body

    def __enter__(self):
        return self

    def __exit__(self, *_args):
        return False

    def read(self):
        import json

        return json.dumps(self.body).encode("utf-8")


class ControlPanelTests(unittest.TestCase):
    def setUp(self):
        self.panel = HospitalControlPanel.__new__(HospitalControlPanel)
        self.panel.events = queue.Queue()

    def test_requires_matching_nonempty_service_configuration(self):
        config = {
            "AI_SERVICE_TOKEN": "local-test-token",
            "AI_SERVICE_BASE_URL": "http://127.0.0.1:5001",
        }
        with patch("panel_control.dotenv_values", side_effect=[config, config]):
            self.assertEqual(
                self.panel._load_ai_config(),
                ("local-test-token", "http://127.0.0.1:5001"),
            )

        mismatched_config = {**config, "AI_SERVICE_TOKEN": "different-token"}
        with patch(
            "panel_control.dotenv_values",
            side_effect=[config, mismatched_config],
        ):
            with self.assertRaisesRegex(RuntimeError, "no coincide"):
                self.panel._load_ai_config()

    def test_triage_smoke_requires_a_valid_specialty(self):
        valid_result = {
            "status": "success",
            "id_especialidad": 5,
            "derivacion": "Infectologia",
            "prioridad": "MEDIA",
        }
        with patch(
            "panel_control.urllib.request.urlopen",
            return_value=FakeResponse(valid_result),
        ):
            self.panel._test_triage_endpoint("local-test-token")
        log_entry = self.panel.events.get_nowait()[1]
        self.assertIn("HTTP 200", log_entry)
        self.assertIn("ID 5", log_entry)

        invalid_result = {**valid_result, "id_especialidad": 99}
        with patch(
            "panel_control.urllib.request.urlopen",
            return_value=FakeResponse(invalid_result),
        ):
            with self.assertRaisesRegex(RuntimeError, "respuesta inesperada"):
                self.panel._test_triage_endpoint("local-test-token")

    def test_spring_uses_path_command_from_backend_directory(self):
        self.panel.events = queue.Queue()
        self.panel.processes = {"Spring": None}
        with (
            patch.object(self.panel, "_spring_status", return_value="DETENIDO"),
            patch.object(self.panel, "_port_open", return_value=False),
            patch(
                "panel_control.shutil.which",
                side_effect=lambda command: (
                    None if command == "mvn" else r"C:\Maven\bin\mvn.cmd"
                ),
            ),
            patch.object(self.panel, "_spawn") as spawn,
            patch.object(self.panel, "_wait_for_service", return_value=True),
        ):
            self.panel._start_spring()

        args, _ = spawn.call_args
        self.assertEqual(args[0], "Spring")
        self.assertEqual(args[1][-1], "mvn spring-boot:run")
        self.assertEqual(args[2], panel_control.ROOT / "backend-spring")


if __name__ == "__main__":
    unittest.main()
