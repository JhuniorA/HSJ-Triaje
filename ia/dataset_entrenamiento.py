# -*- coding: utf-8 -*-
"""
Dataset de entrenamiento para el motor de Triaje Inteligente.
Cada tupla es (texto_de_ejemplo, id_especialidad).

Este dataset alimenta un clasificador de texto (TF-IDF + Machine Learning)
que reemplaza la búsqueda literal de palabras clave por un modelo entrenado
capaz de generalizar a frases nuevas, sinónimos y redacciones distintas
a las que el paciente pueda usar en el chatbot.

Los IDs son etiquetas internas del modelo y se resuelven por nombre contra
la tabla especialidad al guardar cada triaje.
"""

DATASET = [
    # 1 - Pediatría
    ("mi bebé tiene mucho llanto y no quiere comer", 1),
    ("mi hijo de 3 años tiene fiebre y está muy irritable", 1),
    ("necesito una consulta para mi niña recién nacida", 1),
    ("mi bebe no sube de peso como debería", 1),
    ("quiero llevar a mi hijo a que le pongan las vacunas", 1),
    ("mi niño pequeño no quiere comer nada hace dos días", 1),
    ("es para un control de mi bebé de 6 meses", 1),
    ("mi hija infantil tiene salpullido en la piel", 1),

    # 2 - Neumología
    ("tengo tos seca hace una semana y no se me quita", 2),
    ("siento que me falta el aire cuando subo escaleras", 2),
    ("tengo silbidos en el pecho al respirar, creo que es asma", 2),
    ("me diagnosticaron bronquitis y sigo con tos con flema", 2),
    ("tengo dificultad para respirar y opresión en el pulmón", 2),
    ("me ahogo un poco al hacer esfuerzo físico", 2),
    ("tengo tos con silbido y me cuesta respirar profundo", 2),

    # 3 - Medicina Física y Rehabilitación
    ("necesito terapia física para recuperar movilidad en el hombro", 3),
    ("el doctor me recomendó rehabilitación después de la cirugía", 3),
    ("quiero continuar mi fisioterapia por la lesión de rodilla", 3),
    ("tengo poca movilidad en el brazo desde el accidente", 3),
    ("busco terapia de rehabilitación para recuperar fuerza muscular", 3),

    # 4 - Otorrinolaringología
    ("me duele mucho la garganta y no puedo tragar bien", 4),
    ("tengo dolor de oído desde ayer y siento que no escucho bien", 4),
    ("tengo la nariz tapada y creo que es sinusitis", 4),
    ("tengo las amígdalas inflamadas y me duele al hablar", 4),
    ("siento ronquera y molestia en la garganta hace días", 4),
    ("me duele el oído y sale un poco de líquido, creo que es otitis", 4),

    # 5 - Infectología
    ("tengo fiebre alta y escalofríos desde anoche", 5),
    ("creo que tengo covid, tengo fiebre y malestar general", 5),
    ("tengo gripe fuerte con fiebre y dolor de cuerpo", 5),
    ("tengo un resfrío que no se me quita y sigo con fiebre", 5),
    ("me hicieron una prueba y salió positivo a un virus", 5),
    ("tengo fiebre intermitente hace tres días", 5),

    # 6 - Gastroenterología
    ("tengo diarrea y dolor abdominal fuerte desde la mañana", 6),
    ("he vomitado varias veces y tengo náuseas todo el día", 6),
    ("me arde el estómago y creo que tengo gastritis", 6),
    ("tengo dolor en el abdomen y mucha acidez", 6),
    ("llevo dos días con vómito y diarrea seguida", 6),
    ("siento dolor en el colon y mucha inflamación estomacal", 6),

    # 7 - Endocrinología
    ("me diagnosticaron diabetes y necesito control de mi glucosa", 7),
    ("tengo el azúcar alta en los últimos análisis", 7),
    ("creo que tengo problemas de tiroides, he subido de peso", 7),
    ("necesito ajustar mi dosis de insulina", 7),
    ("tengo desbalance hormonal y mucho cansancio últimamente", 7),

    # 8 - Medicina General
    ("me siento mal en general, con cansancio y sin energía", 8),
    ("tengo un malestar general que no puedo identificar bien", 8),
    ("quiero una consulta médica general de rutina", 8),
    ("me siento fatigado y con dolor en todo el cuerpo", 8),
    ("no me siento bien pero no sé exactamente qué tengo", 8),
    ("necesito un chequeo general porque me siento decaído", 8),

    # 9 - Medicina Interna
    ("soy adulto mayor y tengo hipertensión hace años", 9),
    ("tengo una enfermedad crónica y necesito control médico periódico", 9),
    ("necesito seguimiento de mi presión arterial alta", 9),
    ("tengo varios problemas de salud crónicos que revisar juntos", 9),
    ("quiero un control médico integral de mis enfermedades crónicas", 9),

    # 10 - Traumatología
    ("me caí y creo que tengo una fractura en el brazo", 10),
    ("me di un golpe fuerte en la rodilla y está hinchada", 10),
    ("me torcí el tobillo jugando fútbol, creo que es un esguince", 10),
    ("tengo dolor intenso en el hueso desde la caída", 10),
    ("se me luxó el hombro después de un golpe", 10),
    ("me duele mucho el brazo, no puedo moverlo bien tras la caída", 10),

    # 11 - Oncología
    ("me detectaron un tumor y necesito seguimiento oncológico", 11),
    ("estoy en tratamiento de quimioterapia y tengo molestias", 11),
    ("me diagnosticaron cáncer y busco una consulta especializada", 11),
    ("tengo un bulto que no desaparece y me preocupa que sea cáncer", 11),

    # 12 - Nefrología
    ("tengo dolor en los riñones y la orina de color oscuro", 12),
    ("me dijeron que tengo piedras en el riñón", 12),
    ("tengo insuficiencia renal y necesito control", 12),
    ("siento dolor al orinar y molestia en la zona renal", 12),
    ("tengo cálculos renales y mucho dolor en la espalda baja", 12),

    # 13 - Cardiología
    ("tengo dolor en el pecho y palpitaciones fuertes", 13),
    ("siento que el corazón me late muy rápido, taquicardia", 13),
    ("tengo la presión alta y opresión en el pecho", 13),
    ("siento el corazón acelerado y un poco de mareo", 13),
    ("tengo antecedentes de hipertensión y ahora dolor de pecho", 13),

    # 14 - Psiquiatría
    ("me siento muy ansioso y no puedo dormir bien hace días", 14),
    ("tengo síntomas de depresión, ya no tengo ganas de nada", 14),
    ("he tenido ataques de pánico últimamente", 14),
    ("tengo mucho estrés y no logro dormir en las noches", 14),
    ("siento insomnio constante y mucha ansiedad", 14),
    ("he pensado en hacerme daño y me siento muy triste", 14),

    # 15 - Cirugía General
    ("me dijeron que probablemente necesito una operación de apendicitis", 15),
    ("tengo una hernia que me molesta y creo que necesito cirugía", 15),
    ("necesito una cirugía para extraer la vesícula", 15),
    ("me diagnosticaron apendicitis y tengo mucho dolor abdominal", 15),

    # 16 - Cirugía Plástica
    ("tengo una quemadura en el brazo y quiero saber sobre reconstrucción", 16),
    ("quiero una consulta de cirugía estética", 16),
    ("tengo una cicatriz grande que quisiera mejorar", 16),
    ("sufrí una quemadura y necesito evaluación de reconstrucción de piel", 16),

    # 17 - Oftalmología
    ("tengo la vista borrosa desde hace unos días", 17),
    ("me duelen los ojos y tengo lagrimeo constante", 17),
    ("creo que tengo conjuntivitis, el ojo está rojo", 17),
    ("no veo bien de lejos últimamente", 17),
    ("tengo los ojos irritados y visión borrosa", 17),

    # 18 - Neurología
    ("tengo un dolor de cabeza muy fuerte tipo migraña", 18),
    ("tuve un episodio de mareo y hormigueo en el brazo", 18),
    ("me desmayé de repente sin razón aparente", 18),
    ("tengo convulsiones y mucho dolor de cabeza", 18),
    ("siento hormigueo en las manos y mareos frecuentes", 18),

    # 19 - Anestesiología
    ("me van a operar y tengo dudas sobre la anestesia", 19),
    ("necesito una evaluación preanestésica para mi cirugía", 19),
    ("quiero saber sobre la sedación antes de mi procedimiento quirúrgico", 19),

    # 20 - Urología
    ("siento ardor al orinar desde hace dos días", 20),
    ("creo que tengo una infección urinaria", 20),
    ("tengo molestias en la próstata y dificultad para orinar", 20),
    ("me duele al orinar y voy al baño con mucha frecuencia", 20),

    # 21 - Ginecología
    ("tengo dolor menstrual muy fuerte este mes", 21),
    ("estoy embarazada y necesito un control prenatal", 21),
    ("tengo un flujo vaginal extraño y molestias en los ovarios", 21),
    ("se me atrasó la menstruación y tengo dolor abdominal", 21),
    ("necesito una consulta ginecológica de rutina", 21),

    # 22 - CRED
    ("quiero un control de crecimiento y desarrollo para mi bebé", 22),
    ("necesito llevar a mi niño a su control de peso y talla", 22),
    ("es para el control de crecimiento infantil de mi hijo", 22),
    ("quiero programar las vacunas y el control de desarrollo de mi bebé", 22),
]


import json
import os

_PLANTILLAS = [
    "tengo {p}",
    "siento {p} desde hace dias",
    "me preocupa tener {p}",
    "presento {p} hace un par de dias",
    "vengo por {p}",
    "quisiera una consulta por {p}",
    "desde ayer tengo {p}",
    "no se me quita el {p}",
]


def _augmentar_con_sintomas_json():
    """
    Genera ejemplos adicionales combinando cada palabra clave de
    ia/sintomas.json con distintas plantillas de frase. Esto multiplica
    el tamano del dataset y refuerza la senal de las palabras clave
    dentro del propio modelo estadistico (en vez de un simple 'in' literal).
    """
    ruta = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'sintomas.json')
    ejemplos = []
    if not os.path.exists(ruta):
        return ejemplos

    with open(ruta, 'r', encoding='utf-8') as f:
        base = json.load(f)

    for id_esp, info in base.items():
        for palabra in info.get('palabras', []):
            for plantilla in _PLANTILLAS:
                ejemplos.append((plantilla.format(p=palabra), int(id_esp)))
    return ejemplos


def obtener_dataset():
    """Devuelve la lista de textos y labels lista para entrenar."""
    datos = list(DATASET) + _augmentar_con_sintomas_json()
    textos = [t for t, _ in datos]
    labels = [l for _, l in datos]
    return textos, labels
