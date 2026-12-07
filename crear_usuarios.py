"""Interactively create user accounts in the MySQL usuario table only."""

from getpass import getpass

import mysql.connector
import bcrypt

from connection import get_connection

ROLES = ("ADMIN", "MEDICO", "PACIENTE")


def _read_required(label: str) -> str:
    while True:
        value = input(f"{label}: ").strip()
        if value:
            return value
        print("Este campo es obligatorio.")


def _read_role() -> str:
    while True:
        role = input("Rol (ADMIN, MEDICO o PACIENTE): ").strip().upper()
        if role in ROLES:
            return role
        print("Rol no válido. Elige ADMIN, MEDICO o PACIENTE.")


def _read_password() -> str:
    while True:
        password = getpass("Contraseña (mínimo 8 caracteres): ")
        confirmation = getpass("Confirma la contraseña: ")
        if password != confirmation:
            print("Las contraseñas no coinciden.")
        elif len(password) < 8:
            print("La contraseña debe tener al menos 8 caracteres.")
        else:
            return password


def crear_usuarios() -> None:
    conn = get_connection()
    if not conn:
        raise RuntimeError("No se pudo conectar a MySQL. Revisa el archivo .env.")

    cursor = None
    try:
        cursor = conn.cursor()
        print("Crear cuentas en la tabla usuario (no se crean perfiles relacionados).")

        while True:
            nombres = _read_required("Nombres")
            apellidos = _read_required("Apellidos")
            correo = _read_required("Correo").lower()
            telefono = input("Teléfono (opcional): ").strip() or None
            rol = _read_role()

            cursor.execute(
                "SELECT id_usuario FROM usuario WHERE correo = %s",
                (correo,),
            )
            if cursor.fetchone():
                print("Ese correo ya existe; no se modificó ninguna cuenta.")
                continuar = input("¿Crear otra cuenta? (s/n): ").strip().lower()
                if continuar != "s":
                    break
                continue

            password_hash = bcrypt.hashpw(
                _read_password().encode("utf-8"),
                bcrypt.gensalt(rounds=12),
            ).decode("ascii")
            try:
                cursor.execute(
                    """
                    INSERT INTO usuario
                        (nombres, apellidos, correo, clave, telefono,
                         tipo_usuario, estado)
                    VALUES (%s, %s, %s, %s, %s, %s, 'ACTIVO')
                    """,
                    (nombres, apellidos, correo, password_hash, telefono, rol),
                )
                conn.commit()
            except mysql.connector.IntegrityError:
                conn.rollback()
                print("No se pudo crear la cuenta: el correo ya está registrado.")
                continuar = input("¿Crear otra cuenta? (s/n): ").strip().lower()
                if continuar != "s":
                    break
                continue

            print(f"Cuenta creada. ID: {cursor.lastrowid}; rol: {rol}.")
            if rol in ("MEDICO", "PACIENTE"):
                print(
                    "Nota: para usar el panel de este rol, un administrador "
                    "debe completar su registro relacionado en medico o paciente."
                )

            continuar = input("¿Crear otra cuenta? (s/n): ").strip().lower()
            if continuar != "s":
                break
    except Exception:
        conn.rollback()
        raise
    finally:
        if cursor:
            cursor.close()
        conn.close()


if __name__ == "__main__":
    try:
        crear_usuarios()
    except (mysql.connector.Error, RuntimeError) as error:
        print(f"No se pudo completar la operación: {error}")
        raise SystemExit(1) from error
