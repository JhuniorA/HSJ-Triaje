import os

import mysql.connector
from dotenv import load_dotenv

load_dotenv()


def get_connection():
    try:
        return mysql.connector.connect(
            user=os.getenv("DB_USER", "root"),
            password=os.getenv("DB_PASSWORD"),
            host=os.getenv("DB_HOST", "127.0.0.1"),
            port=int(os.getenv("DB_PORT", "3306")),
            database=os.getenv("DB_NAME", "hospital_san_jose"),
            charset="utf8mb4",
        )
    except mysql.connector.Error as e:
        print(f"Error de conexión a MySQL: {e}")
        return None


if __name__ == "__main__":
    print("Probando conexión a MySQL...")
    conn = get_connection()
    if conn:
        print("Conexión exitosa.")
        conn.close()
    else:
        print("La prueba falló. Revisa las variables de entorno y el servicio MySQL.")
