# -*- coding: utf-8 -*-
"""
Entrenamiento del modelo de Machine Learning para el Triaje Inteligente.

Técnica utilizada: TF-IDF (vectorización de texto) + Regresión Logística
multinomial, un clasificador lineal probabilístico que en la práctica ofrece
mejor separación de clases y probabilidades más informativas que Naive Bayes
sobre vectores TF-IDF en datasets pequeños de dominio médico.

Se separan datos de entrenamiento/prueba para poder reportar métricas reales
(accuracy, precision, recall, f1) tal como se exige en un curso de Sistemas
Inteligentes, en vez de simplemente afirmar que "funciona".

Ejecutar:  python entrenar_modelo.py
Genera:    ia/model/modelo_triaje.joblib
"""

import os
import joblib
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.pipeline import Pipeline
from sklearn.model_selection import train_test_split
from sklearn.metrics import classification_report, accuracy_score

# IMPORTANTE: se usan imports relativos (paquete ia) a propósito.
# joblib serializa la ruta del módulo de la función `normalizar` usada como
# preprocessor del TfidfVectorizer; debe coincidir exactamente con la ruta
# usada al cargar el modelo en motor_triaje.py (ia.urgencia), o el
# unpickling fallará. Por eso este script se ejecuta como módulo:
#   python -m ia.entrenar_modelo   (desde la carpeta Hospital_San_Jose)
from .dataset_entrenamiento import obtener_dataset
from .urgencia import normalizar

RUTA_MODELO = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'model', 'modelo_triaje.joblib')

STOPWORDS_ES = [
    "el", "la", "los", "las", "un", "una", "unos", "unas", "de", "del", "al",
    "y", "o", "que", "en", "por", "con", "para", "es", "muy", "mi", "me",
    "se", "su", "sus", "lo", "le", "les", "a", "desde", "hace", "hoy",
    "creo", "tengo", "siento", "quiero", "necesito", "esta", "estoy", "ya",
]


def construir_pipeline():
    vectorizador = TfidfVectorizer(
        preprocessor=normalizar,
        ngram_range=(1, 2),
        min_df=1,
        stop_words=STOPWORDS_ES,
    )
    clasificador = LogisticRegression(max_iter=1000, C=5, class_weight='balanced')
    return Pipeline([
        ('tfidf', vectorizador),
        ('clf', clasificador),
    ])


def entrenar():
    textos, labels = obtener_dataset()

    X_train, X_test, y_train, y_test = train_test_split(
        textos, labels, test_size=0.2, random_state=42, stratify=labels
    )

    pipeline = construir_pipeline()
    pipeline.fit(X_train, y_train)

    y_pred = pipeline.predict(X_test)
    acc = accuracy_score(y_test, y_pred)

    print("=" * 60)
    print(f"Accuracy en set de prueba: {acc:.2%}")
    print("=" * 60)
    print(classification_report(y_test, y_pred, zero_division=0))

    # Reentrenamos con el 100% del dataset para maximizar el modelo final
    pipeline_final = construir_pipeline()
    pipeline_final.fit(textos, labels)

    os.makedirs(os.path.dirname(RUTA_MODELO), exist_ok=True)
    ruta_temporal = f"{RUTA_MODELO}.tmp"
    try:
        joblib.dump(pipeline_final, ruta_temporal)
        os.replace(ruta_temporal, RUTA_MODELO)
    finally:
        if os.path.exists(ruta_temporal):
            os.remove(ruta_temporal)
    print(f"\nModelo guardado en: {RUTA_MODELO}")


if __name__ == "__main__":
    entrenar()

