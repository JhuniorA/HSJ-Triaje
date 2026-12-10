# -*- coding: utf-8 -*-
"""Descripción del esquema MySQL usada por SQLGPT."""

ESQUEMA_HOSPITAL = """
Tabla usuario:
- id_usuario INT (PK)
- nombres, apellidos, correo, clave, telefono
- tipo_usuario ('PACIENTE', 'MEDICO', 'ADMIN')
- estado ('ACTIVO', 'INACTIVO'), fecha_registro

Tabla paciente:
- id_paciente INT (PK), id_usuario INT (FK -> usuario)
- dni, fecha_nacimiento, sexo, direccion, tipo_seguro, nro_seguro

Tabla medico:
- id_medico INT (PK), id_usuario INT (FK -> usuario)
- id_especialidad INT (FK -> especialidad)
- id_consultorio INT (FK -> consultorio, nullable), cmp

Tabla especialidad:
- id_especialidad INT (PK), nombre, descripcion, precio_base

Tabla consultorio:
- id_consultorio INT (PK), nombre, ubicacion, capacidad, estado

Tabla servicio:
- id_servicio INT (PK), nombre, descripcion, precio

Tabla disponibilidad:
- id_disponibilidad INT (PK), id_medico INT (FK -> medico)
- fecha, hora_inicio, hora_fin, estado

Tabla cita:
- id_cita INT (PK), id_paciente INT (FK -> paciente)
- id_medico INT (FK -> medico), fecha_cita, hora_cita, motivo, estado

Tabla cita_servicio:
- id_cita_servicio INT (PK), id_cita INT (FK -> cita)
- id_servicio INT (FK -> servicio)

Tabla factura:
- id_factura INT (PK), id_cita INT (FK -> cita, unique)
- fecha_factura, tipo_cobertura, monto_total, monto_cubierto,
  monto_paciente, estado

Tabla pago:
- id_pago INT (PK), id_factura INT (FK -> factura)
- fecha_pago, metodo_pago, monto_pagado, estado_pago

Tabla historial_cita:
- id_historial INT (PK), id_cita INT (FK -> cita, unique)
- diagnostico, tratamiento, observaciones, calificacion, comentarios

Tabla solicitud_informacion:
- id_solicitud INT (PK), nombres, apellidos, correo, telefono, mensaje
- fecha_envio, estado

Tabla triaje_chatbot:
- id_triaje INT (PK), id_paciente INT (FK -> paciente)
- fecha_interaccion, transcripcion_raw, sintomas_clave, prioridad_ia
- recomendacion_especialidad INT (FK -> especialidad)

Tabla notificacion:
- id_notificacion INT (PK), id_usuario INT (FK -> usuario)
- mensaje, tipo, leida, fecha

Tabla log_sistema:
- id_log INT (PK), id_usuario INT (FK -> usuario, nullable)
- accion, detalle, ip, fecha

La tabla password_reset_token es interna de autenticación y no forma parte
del contexto de consultas SQL-GPT.

La vista vw_citas_detalle contiene:
id_cita, fecha_cita, hora_cita, paciente, dni_paciente, tipo_seguro,
medico, especialidad, motivo, estado_cita, monto_total, monto_paciente,
estado_factura.
"""
