import unittest
from unittest.mock import patch

from ia.motor_triaje import analizar_triaje


class MotorTriajePresentacionTests(unittest.TestCase):
    def test_response_text_only_names_detected_symptoms(self):
        base_sintomas = {
            "8": {"nombre": "Medicina General", "palabras": ["fiebre"]},
        }
        with (
            patch("ia.motor_triaje._cargar_modelo", return_value=None),
            patch("ia.motor_triaje._cargar_sintomas", return_value=base_sintomas),
            patch(
                "ia.motor_triaje.calcular_prioridad",
                return_value={"prioridad": "MEDIA", "banderas": []},
            ),
        ):
            resultado = analizar_triaje("Tengo fiebre")

        self.assertIn("Síntomas detectados", resultado["respuesta_bot"])
        self.assertIn("fiebre", resultado["respuesta_bot"])
        self.assertNotIn("confianza", resultado["respuesta_bot"].lower())
        self.assertEqual("MEDIA", resultado["prioridad"])
        self.assertEqual("Medicina General", resultado["nombre_especialidad"])


if __name__ == "__main__":
    unittest.main()
