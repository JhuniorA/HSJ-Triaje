# Motor de Triaje Inteligente — Documentación técnica

El motor se expone mediante el microservicio FastAPI de `ai_service.py`.
Spring Boot consume sus endpoints internos; la aplicación web no usa Flask.

## Problema con la versión anterior
El motor original (`motor_triaje.py`) solo hacía búsqueda literal:
`if palabra in mensaje.lower()`. Eso **no es un sistema inteligente**: no
generaliza a redacciones nuevas, no tiene noción de urgencia real
(todo lo que hacía match quedaba en prioridad "MEDIA" fija), y no da
ningún grado de confianza en la recomendación.

## Nueva arquitectura (2 componentes de IA)

### 1. Clasificación de especialidad — Machine Learning supervisado
- **Técnica:** TF-IDF (vectorización de texto, n-gramas 1-2) + Regresión
  Logística multinomial (`scikit-learn`).
- **Dataset:** `ia/dataset_entrenamiento.py` — frases curadas a mano +
  aumento de datos generado a partir de `ia/sintomas.json` mediante
  plantillas (`"tengo {síntoma}"`, `"vengo por {síntoma}"`, etc.).
- **Entrenamiento:** `ia/entrenar_modelo.py`. Se separa 80/20
  train/test de forma estratificada y se reporta `accuracy`,
  `precision`, `recall` y `f1-score` por clase (evidencia real de
  desempeño, no solo "funciona en la demo").
  - Accuracy actual en test: **~95%** sobre 22 especialidades.
- **Modelo entrenado:** se serializa con `joblib` en
  `ia/model/modelo_triaje.joblib` y se carga una sola vez en memoria
  (carga perezosa) cuando arranca el microservicio Python de IA.
- Para reentrenar tras editar el dataset:
  ```bash
  cd Hospital_San_Jose
  python -m ia.entrenar_modelo
  ```

### 2. Estimación de urgencia — Sistema de reglas ponderado (`ia/urgencia.py`)
Se resolvió **por separado** de la especialidad porque son problemas
distintos (igual que en un triaje hospitalario real: la urgencia no
depende de la especialidad, depende del riesgo vital inmediato):

- **Banderas rojas:** frases que fuerzan `CRITICA` sin importar nada
  más (dolor de pecho + dificultad respiratoria, pérdida de
  conciencia, ideación suicida, sangrado abundante, convulsiones, etc.).
- **Score ponderado:** si no hay bandera roja, se suma un puntaje según
  palabras de severidad presentes (fiebre, dolor, vómito, mareo, etc.)
  y se traduce a `BAJA / MEDIA / ALTA`.

### 3. Explicabilidad
El motor no solo devuelve una etiqueta: devuelve también
`confianza` (probabilidad del modelo para la clase elegida),
`sintomas_detectados` (con manejo simple de negación: "no tengo
fiebre" no cuenta como síntoma) y `banderas_rojas` (motivo clínico de
cada alarma activada). Todo esto se muestra en el chat
(`backend-spring/src/main/resources/templates/paciente/chatbot.html`) para que el paciente entienda
*por qué* el sistema recomienda lo que recomienda.

### 4. Contexto conversacional
El frontend ahora envía el historial de mensajes previos del paciente
(`historial`) junto con el mensaje actual, para que el modelo
clasifique con más contexto conforme avanza la conversación, en vez de
evaluar cada mensaje de forma aislada.

## Limitaciones conocidas (para la sustentación del curso)
- El dataset de entrenamiento es pequeño y en parte sintético (frases
  generadas por plantilla); en producción real se debería reentrenar
  con transcripciones reales de pacientes.
- Clases con vocabulario muy similar (p. ej. Pediatría vs. CRED)
  presentan más confusión entre sí — es esperable y está reflejado en
  las métricas del `classification_report`.
- El modelo de urgencia es un sistema experto basado en reglas, no un
  modelo entrenado; es una decisión de diseño deliberada por
  seguridad clínica (mayor auditabilidad y menor riesgo de que un
  modelo "aprenda" a subestimar una emergencia).
