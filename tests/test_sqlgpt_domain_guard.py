import unittest
from unittest.mock import patch

from ia.sqlgpt.seguridad import (
    MENSAJE_RECHAZO_DOMINIO,
    SQL_RECHAZO_DOMINIO,
    es_rechazo_dominio,
)
from ia.sqlgpt.servicio import consultar_pregunta


class SQLGPTDomainGuardTests(unittest.TestCase):
    def test_recognizes_exact_refusal_statement(self):
        self.assertTrue(es_rechazo_dominio(SQL_RECHAZO_DOMINIO + ";"))
        self.assertFalse(es_rechazo_dominio("SELECT 1"))

    def test_out_of_domain_refusal_is_not_executed(self):
        with (
            patch("ia.sqlgpt.servicio.generar_texto", return_value=SQL_RECHAZO_DOMINIO),
            patch("ia.sqlgpt.servicio.ejecutar_sql") as ejecutar_sql,
        ):
            response, status = consultar_pregunta("¿Cuál es la capital de Francia?")

        self.assertEqual(status, 400)
        self.assertEqual(response["status"], "error")
        self.assertEqual(response["mensaje"], MENSAJE_RECHAZO_DOMINIO)
        ejecutar_sql.assert_not_called()


if __name__ == "__main__":
    unittest.main()
