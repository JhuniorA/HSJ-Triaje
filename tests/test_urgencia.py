import unittest

from ia.urgencia import calcular_prioridad, normalizar


class UrgenciaTests(unittest.TestCase):
    def test_normalizes_accents_and_case(self):
        self.assertEqual(normalizar("FIEBRE y DOLOR"), "fiebre y dolor")

    def test_red_flag_escalates_to_critical(self):
        result = calcular_prioridad("Tengo dolor fuerte en el pecho y me falta el aire")

        self.assertEqual(result["prioridad"], "CRITICA")
        self.assertTrue(result["banderas"])

    def test_severity_score_maps_to_high_priority(self):
        result = calcular_prioridad(
            "fiebre dolor intenso vómito diarrea mareo"
        )

        self.assertEqual(result["prioridad"], "ALTA")
        self.assertEqual(result["banderas"], [])


if __name__ == "__main__":
    unittest.main()
