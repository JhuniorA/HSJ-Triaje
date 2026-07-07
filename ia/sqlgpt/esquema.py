# -*- coding: utf-8 -*-
"""
Descripción del esquema de la base de datos SJ_HOSPITAL_USER (Oracle).

Equivale a SCHEMA_SQLGPT de la guía original, pero con las tablas reales
del Hospital San José en lugar de Clientes/Productos/Ventas.

Esta descripción se inyecta en el prompt para que la IA sepa exactamente
qué tablas y columnas existen — sin esto, el modelo "alucina" columnas
que no existen y el SQL generado falla al ejecutarse.
"""

ESQUEMA_HOSPITAL = """
Tabla USUARIO:
- id_usuario NUMBER (PK)
- nombres VARCHAR2
- apellidos VARCHAR2
- correo VARCHAR2
- telefono VARCHAR2
- tipo_usuario VARCHAR2  (valores: 'PACIENTE', 'MEDICO', 'ADMIN')
- estado VARCHAR2        (valores: 'ACTIVO', 'INACTIVO')
- fecha_registro TIMESTAMP

Tabla PACIENTE:
- id_paciente NUMBER (PK)
- id_usuario NUMBER (FK -> USUARIO)
- dni VARCHAR2
- fecha_nacimiento DATE
- sexo VARCHAR2           (valores: 'MASCULINO', 'FEMENINO', 'OTRO')
- direccion VARCHAR2
- tipo_seguro VARCHAR2    (valores: 'SIS', 'PARTICULAR')
- nro_seguro VARCHAR2

Tabla MEDICO:
- id_medico NUMBER (PK)
- id_usuario NUMBER (FK -> USUARIO)
- id_especialidad NUMBER (FK -> ESPECIALIDAD)
- id_consultorio NUMBER (FK -> CONSULTORIO)
- cmp VARCHAR2 (colegiatura medica)

Tabla ESPECIALIDAD:
- id_especialidad NUMBER (PK)
- nombre VARCHAR2         (ej: 'Pediatria', 'Cardiologia', 'Traumatologia')
- descripcion VARCHAR2
- precio_base NUMBER(10,2)

Tabla CONSULTORIO:
- id_consultorio NUMBER (PK)
- nombre VARCHAR2
- ubicacion VARCHAR2
- capacidad NUMBER
- estado VARCHAR2         (valores: 'ACTIVO', 'INACTIVO', 'MANTENIMIENTO')

Tabla SERVICIO:
- id_servicio NUMBER (PK)
- nombre VARCHAR2
- descripcion VARCHAR2
- precio NUMBER(10,2)

Tabla CITA:
- id_cita NUMBER (PK)
- id_paciente NUMBER (FK -> PACIENTE)
- id_medico NUMBER (FK -> MEDICO)
- fecha_cita DATE
- hora_cita VARCHAR2      (formato 'HH24:MI:SS')
- motivo VARCHAR2
- estado VARCHAR2         (valores: 'PENDIENTE', 'CONFIRMADA', 'ATENDIDA', 'CANCELADA')

Tabla CITA_SERVICIO (tabla puente):
- id_cita_servicio NUMBER (PK)
- id_cita NUMBER (FK -> CITA)
- id_servicio NUMBER (FK -> SERVICIO)

Tabla DISPONIBILIDAD:
- id_disponibilidad NUMBER (PK)
- id_medico NUMBER (FK -> MEDICO)
- fecha DATE
- hora_inicio VARCHAR2
- hora_fin VARCHAR2
- estado VARCHAR2         (valores: 'DISPONIBLE', 'OCUPADO', 'INACTIVO')

Tabla FACTURA:
- id_factura NUMBER (PK)
- id_cita NUMBER (FK -> CITA, UNIQUE)
- fecha_factura DATE
- tipo_cobertura VARCHAR2 (valores: 'SIS', 'PARTICULAR')
- monto_total NUMBER(10,2)
- monto_cubierto NUMBER(10,2)
- monto_paciente NUMBER(10,2)
- estado VARCHAR2         (valores: 'PENDIENTE', 'PAGADA', 'ANULADA')

Tabla PAGO:
- id_pago NUMBER (PK)
- id_factura NUMBER (FK -> FACTURA)
- fecha_pago DATE
- metodo_pago VARCHAR2    (valores: 'EFECTIVO', 'YAPE', 'TRANSFERENCIA', 'TARJETA')
- monto_pagado NUMBER(10,2)
- estado_pago VARCHAR2    (valores: 'PAGADO', 'PENDIENTE', 'RECHAZADO')

Tabla HISTORIAL_CITA:
- id_historial NUMBER (PK)
- id_cita NUMBER (FK -> CITA, UNIQUE)
- diagnostico VARCHAR2
- tratamiento VARCHAR2
- observaciones VARCHAR2
- calificacion NUMBER     (1 a 5)
- comentarios VARCHAR2

Tabla TRIAJE_CHATBOT (triaje generado por el motor de IA del chatbot):
- id_triaje NUMBER (PK)
- id_paciente NUMBER (FK -> PACIENTE)
- fecha_interaccion TIMESTAMP
- transcripcion_raw CLOB
- sintomas_clave VARCHAR2
- prioridad_ia VARCHAR2   (valores: 'BAJA', 'MEDIA', 'ALTA', 'CRITICA')
- recomendacion_especialidad NUMBER (FK -> ESPECIALIDAD)

Tabla NOTIFICACION:
- id_notificacion NUMBER (PK)
- id_usuario NUMBER (FK -> USUARIO)
- mensaje VARCHAR2
- tipo VARCHAR2
- leida NUMBER(1)
- fecha TIMESTAMP

Tabla LOG_SISTEMA:
- id_log NUMBER (PK)
- id_usuario NUMBER (FK -> USUARIO, puede ser NULL)
- accion VARCHAR2
- detalle VARCHAR2
- ip VARCHAR2
- fecha TIMESTAMP

Tabla SOLICITUD_INFORMACION (formulario publico de contacto):
- id_solicitud NUMBER (PK)
- nombres VARCHAR2
- apellidos VARCHAR2
- correo VARCHAR2
- telefono VARCHAR2
- mensaje VARCHAR2
- fecha_envio TIMESTAMP
- estado VARCHAR2         (valores: 'PENDIENTE', 'ATENDIDO')

Vista recomendada para consultas analiticas de citas (usarla cuando sea posible
en vez de hacer JOIN manual, para simplificar el SQL generado):

VW_CITAS_DETALLE(
    ID_CITA, FECHA_CITA, HORA_CITA, PACIENTE, DNI_PACIENTE, TIPO_SEGURO,
    MEDICO, ESPECIALIDAD, MOTIVO, ESTADO_CITA,
    MONTO_TOTAL, MONTO_PACIENTE, ESTADO_FACTURA
)
"""
