import unittest
from unittest.mock import patch

from ia.sqlgpt.seguridad import (
    MENSAJE_RECHAZO_DOMINIO,
    SQL_RECHAZO_DOMINIO,
    es_rechazo_dominio,
    validar_sql_seguro,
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

    def test_blocks_mutations_and_multiple_statements(self):
        for statement in (
            "DELETE FROM cita",
            "SELECT 1; DROP TABLE usuario",
        ):
            with self.subTest(statement=statement):
                es_seguro, _ = validar_sql_seguro(statement)
                self.assertFalse(es_seguro)

    def test_allows_a_read_only_select(self):
        es_seguro, statement = validar_sql_seguro("SELECT COUNT(*) FROM cita")

        self.assertTrue(es_seguro)
        self.assertEqual(statement, "SELECT COUNT(*) FROM cita")


if __name__ == "__main__":
    unittest.main()
