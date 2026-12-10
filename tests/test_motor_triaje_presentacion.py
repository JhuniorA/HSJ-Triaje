import unittest
from unittest.mock import patch

from ia.motor_triaje import analizar_triaje


class MotorTriajePresentacionTests(unittest.TestCase):
    def test_response_includes_detected_symptoms_and_practical_guidance(self):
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

        self.assertIn("Gracias por compartirlo", resultado["respuesta_bot"])
        self.assertEqual(["fiebre"], resultado["sintomas_detectados"])
        self.assertIn("consulta médica pronto", resultado["orientacion"])
        self.assertNotIn("<strong>", resultado["respuesta_bot"])
        self.assertNotIn("confianza", resultado["respuesta_bot"].lower())
        self.assertNotIn("modelo", resultado["orientacion"].lower())
        self.assertNotIn("NLP", resultado["orientacion"])
        self.assertEqual("MEDIA", resultado["prioridad"])
        self.assertEqual("Medicina General", resultado["nombre_especialidad"])

    def test_unrecognized_or_misspelled_symptom_invites_a_clearer_description(self):
        base_sintomas = {
            "8": {"nombre": "Medicina General", "palabras": ["fiebre", "dolor de cabeza"]},
        }
        with (
            patch("ia.motor_triaje._cargar_modelo", return_value=None),
            patch("ia.motor_triaje._cargar_sintomas", return_value=base_sintomas),
            patch(
                "ia.motor_triaje.calcular_prioridad",
                return_value={"prioridad": "MEDIA", "banderas": []},
            ),
        ):
            resultado = analizar_triaje("me duele la cabesa")

        self.assertEqual([], resultado["sintomas_detectados"])
        self.assertIn("dolor de cabeza", resultado["orientacion"])
        self.assertIn("dolor en un dedo", resultado["orientacion"])
        self.assertIn("consulta médica pronto", resultado["orientacion"])

    def test_critical_guidance_prioritizes_immediate_care_when_symptoms_are_unclear(self):
        with (
            patch("ia.motor_triaje._cargar_modelo", return_value=None),
            patch("ia.motor_triaje._cargar_sintomas", return_value={}),
            patch(
                "ia.motor_triaje.calcular_prioridad",
                return_value={"prioridad": "CRITICA", "banderas": []},
            ),
        ):
            resultado = analizar_triaje("no sé cómo describirlo")

        self.assertEqual([], resultado["sintomas_detectados"])
        self.assertLess(
            resultado["orientacion"].index("urgencia ahora"),
            resultado["orientacion"].index("describe dónde te molesta"),
        )

    def test_follow_up_with_unrecognized_complaint_still_asks_for_more_detail(self):
        base_sintomas = {
            "8": {"nombre": "Medicina General", "palabras": ["fiebre", "dolor de cabeza"]},
        }
        with (
            patch("ia.motor_triaje._cargar_modelo", return_value=None),
            patch("ia.motor_triaje._cargar_sintomas", return_value=base_sintomas),
            patch(
                "ia.motor_triaje.calcular_prioridad",
                return_value={"prioridad": "MEDIA", "banderas": []},
            ),
        ):
            resultado = analizar_triaje("también me duele la cabesa", "tengo fiebre")

        self.assertIn("fiebre", resultado["sintomas_detectados"])
        self.assertIn("dolor de cabeza", resultado["orientacion"])
        self.assertIn("describe dónde te molesta", resultado["orientacion"])


if __name__ == "__main__":
    unittest.main()
