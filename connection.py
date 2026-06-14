import os
import oracledb
from dotenv import load_dotenv

# Cargar las variables de entorno del archivo .env
load_dotenv()

def get_connection():
    try:
        # Iniciamos la conexión en modo 'Thin' (Directo a la IP y puerto)
        connection = oracledb.connect(
            user=os.getenv("DB_USER"),
            password=os.getenv("DB_PASSWORD"),
            host=os.getenv("DB_HOST"),
            port=os.getenv("DB_PORT"),
            sid=os.getenv("DB_SID")
        )
        return connection
    except Exception as e:
        print(f"❌ Error crítico de conexión local a Oracle: {e}")
        return None

# =====================================================
# AGREGA ESTE BLOQUE AL FINAL PARA HACER LA PRUEBA REAL
# =====================================================
if __name__ == "__main__":
    print("Probando conexión con Oracle 21c local...")
    conn = get_connection()
    if conn:
        print("¡Conexión exitosa! Tu base de datos local responde perfectamente.")
        conn.close()
    else:
        print("❌ La prueba falló. Revisa tu archivo .env o los servicios de Oracle.")