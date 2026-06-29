import oracledb
import json
import os

def analizar_triaje(mensaje):
    """
    Analiza de forma básica el mensaje usando ia/sintomas.json (Punto 1)
    """
    mensaje_lower = mensaje.lower()
    ruta_sintomas = os.path.join('ia', 'sintomas.json')
    
    # Valores por defecto si no hay coincidencias
    respuesta_bot = "Entendido. Por favor, descríbeme si presentas algún otro síntoma o malestar."
    prioridad = "BAJA"
    nombre_especialidad = "Medicina General"
    id_especialidad = 8
    
    if os.path.exists(ruta_sintomas):
        with open(ruta_sintomas, 'r', encoding='utf-8') as f:
            base_sintomas = json.load(f)
            for id_esp, info in base_sintomas.items():
                for sintoma in info.get('palabras', []):
                    if sintoma.lower() in mensaje_lower:
                        nombre_esp = info.get('nombre', 'Medicina General')
                        respuesta_bot = (
                            f"He detectado: <strong>{sintoma}</strong>. "
                            f"Te recomiendo consultar <strong>{nombre_esp}</strong>."
                        )
                        return {
                            'respuesta_bot': respuesta_bot,
                            'prioridad': 'MEDIA',
                            'nombre_especialidad': nombre_esp,
                            'id_especialidad': int(id_esp)
                        }
                        
    return {
        'respuesta_bot': respuesta_bot,
        'prioridad': prioridad,
        'nombre_especialidad': nombre_especialidad,
        'id_especialidad': id_especialidad
    }

def guardar_triaje_clob(conn, id_paciente, transcripcion, sintomas_texto, prioridad, id_especialidad):
    """
    Inserta el texto gigante de la conversación usando el truco del CLOB en Oracle
    """
    cursor = conn.cursor()
    try:
        # El truco maestro: Avisamos a Oracle que el segundo parámetro es un CLOB gigante.
        # Los parámetros mapean en orden: id_paciente, transcripcion (CLOB), sintomas_texto, prioridad, id_especialidad
        cursor.setinputsizes(None, oracledb.DB_TYPE_CLOB, None, None, None)
        
        sql = """
            INSERT INTO triaje_chatbot (id_paciente, transcripcion_raw, sintomas_clave, prioridad_ia, recomendacion_especialidad, fecha_interaccion)
            VALUES (:1, :2, :3, :4, :5, SYSTIMESTAMP)
        """
        
        cursor.execute(sql, [id_paciente, transcripcion, sintomas_texto, prioridad, id_especialidad])
        conn.commit()
        return True
    except Exception as e:
        conn.rollback()
        raise e
    finally:
        cursor.close()