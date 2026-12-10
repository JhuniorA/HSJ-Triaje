import unittest
from unittest.mock import patch

import pandas as pd

from ia.sqlgpt.formato_insights import formatear_insights
from ia.sqlgpt.servicio import consultar_pregunta


class SqlGptInsightsFormatTests(unittest.TestCase):
    def test_renders_headings_emphasis_and_lists_as_html(self):
        rendered = formatear_insights(
            "### Hallazgos\n"
            "Las citas **aumentaron**.\n"
            "- Hubo 12 citas.\n"
            "### Recomendaciones\n"
            "1. Revisar la disponibilidad."
        )

        self.assertIn("<h3", rendered)
        self.assertIn("<strong", rendered)
        self.assertIn("<ul", rendered)
        self.assertIn("<ol", rendered)
        self.assertNotIn("###", rendered)
        self.assertNotIn("**", rendered)

    def test_escapes_model_html_instead_of_rendering_it(self):
        rendered = formatear_insights("### Hallazgo\n<script>alert(1)</script>")

        self.assertIn("&lt;script&gt;", rendered)
        self.assertNotIn("<script>", rendered)

    def test_empty_output_has_a_clear_fallback(self):
        rendered = formatear_insights("")

        self.assertIn("No se encontraron hallazgos concretos", rendered)

    def test_sqlgpt_pipeline_returns_formatted_insights(self):
        with (
            patch(
                "ia.sqlgpt.servicio.generar_texto",
                side_effect=["SELECT 1", "### Hallazgos\n- Se registraron 2 citas."],
            ),
            patch(
                "ia.sqlgpt.servicio.ejecutar_sql",
                return_value=pd.DataFrame({"total": [2]}),
            ),
        ):
            response, status = consultar_pregunta("Conteo de citas")

        self.assertEqual(200, status)
        self.assertIn("<h3", response["insights"])
        self.assertIn("<ul", response["insights"])
        self.assertNotIn("###", response["insights"])


if __name__ == "__main__":
    unittest.main()
