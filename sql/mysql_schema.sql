CREATE DATABASE IF NOT EXISTS hospital_san_jose
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE hospital_san_jose;

CREATE TABLE IF NOT EXISTS usuario (
    id_usuario INT NOT NULL AUTO_INCREMENT,
    nombres VARCHAR(100) NOT NULL,
    apellidos VARCHAR(100) NOT NULL,
    correo VARCHAR(120) NOT NULL,
    clave VARCHAR(255) NOT NULL,
    telefono VARCHAR(20),
    tipo_usuario ENUM('PACIENTE', 'MEDICO', 'ADMIN') NOT NULL,
    estado ENUM('ACTIVO', 'INACTIVO') DEFAULT 'ACTIVO',
    fecha_registro DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_usuario),
    UNIQUE KEY uq_usuario_correo (correo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS paciente (
    id_paciente INT NOT NULL AUTO_INCREMENT,
    id_usuario INT NOT NULL,
    dni VARCHAR(15),
    fecha_nacimiento DATE,
    sexo ENUM('MASCULINO', 'FEMENINO', 'OTRO'),
    direccion VARCHAR(200),
    tipo_seguro ENUM('SIS', 'PARTICULAR') DEFAULT 'PARTICULAR',
    nro_seguro VARCHAR(50),
    PRIMARY KEY (id_paciente),
    UNIQUE KEY uq_paciente_usuario (id_usuario),
    UNIQUE KEY uq_paciente_dni (dni),
    CONSTRAINT fk_paciente_usuario FOREIGN KEY (id_usuario)
        REFERENCES usuario (id_usuario)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS especialidad (
    id_especialidad INT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(100) NOT NULL,
    descripcion VARCHAR(200),
    precio_base DECIMAL(10, 2) DEFAULT 0.00,
    estado ENUM('ACTIVO', 'INACTIVO') NOT NULL DEFAULT 'ACTIVO',
    PRIMARY KEY (id_especialidad),
    UNIQUE KEY uq_especialidad_nombre (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS consultorio (
    id_consultorio INT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(100) NOT NULL,
    ubicacion VARCHAR(150),
    capacidad INT DEFAULT 1,
    estado ENUM('ACTIVO', 'INACTIVO', 'MANTENIMIENTO') DEFAULT 'ACTIVO',
    PRIMARY KEY (id_consultorio),
    UNIQUE KEY uq_consultorio_nombre (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS servicio (
    id_servicio INT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(100) NOT NULL,
    descripcion VARCHAR(255),
    precio DECIMAL(10, 2) NOT NULL,
    PRIMARY KEY (id_servicio)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS medico (
    id_medico INT NOT NULL AUTO_INCREMENT,
    id_usuario INT NOT NULL,
    id_especialidad INT NOT NULL,
    id_consultorio INT,
    cmp VARCHAR(30),
    PRIMARY KEY (id_medico),
    UNIQUE KEY uq_medico_usuario (id_usuario),
    UNIQUE KEY uq_medico_cmp (cmp),
    KEY ix_medico_especialidad (id_especialidad),
    KEY ix_medico_consultorio (id_consultorio),
    CONSTRAINT fk_medico_usuario FOREIGN KEY (id_usuario)
        REFERENCES usuario (id_usuario)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_medico_especialidad FOREIGN KEY (id_especialidad)
        REFERENCES especialidad (id_especialidad)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_medico_consultorio FOREIGN KEY (id_consultorio)
        REFERENCES consultorio (id_consultorio)
        ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS disponibilidad (
    id_disponibilidad INT NOT NULL AUTO_INCREMENT,
    id_medico INT NOT NULL,
    fecha DATE NOT NULL,
    hora_inicio TIME NOT NULL,
    hora_fin TIME NOT NULL,
    estado ENUM('DISPONIBLE', 'OCUPADO', 'INACTIVO') DEFAULT 'DISPONIBLE',
    PRIMARY KEY (id_disponibilidad),
    KEY ix_disponibilidad_medico_fecha (id_medico, fecha),
    CONSTRAINT fk_disponibilidad_medico FOREIGN KEY (id_medico)
        REFERENCES medico (id_medico)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS cita (
    id_cita INT NOT NULL AUTO_INCREMENT,
    id_paciente INT NOT NULL,
    id_medico INT NOT NULL,
    fecha_cita DATE NOT NULL,
    hora_cita TIME NOT NULL,
    motivo VARCHAR(255),
    estado ENUM('PENDIENTE', 'CONFIRMADA', 'ATENDIDA', 'CANCELADA')
        DEFAULT 'PENDIENTE',
    PRIMARY KEY (id_cita),
    KEY ix_cita_paciente (id_paciente),
    KEY ix_cita_medico (id_medico),
    CONSTRAINT fk_cita_paciente FOREIGN KEY (id_paciente)
        REFERENCES paciente (id_paciente)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_cita_medico FOREIGN KEY (id_medico)
        REFERENCES medico (id_medico)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS cita_servicio (
    id_cita_servicio INT NOT NULL AUTO_INCREMENT,
    id_cita INT NOT NULL,
    id_servicio INT NOT NULL,
    PRIMARY KEY (id_cita_servicio),
    KEY ix_cita_servicio_cita (id_cita),
    KEY ix_cita_servicio_servicio (id_servicio),
    CONSTRAINT fk_cita_servicio_cita FOREIGN KEY (id_cita)
        REFERENCES cita (id_cita)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_cita_servicio_servicio FOREIGN KEY (id_servicio)
        REFERENCES servicio (id_servicio)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS factura (
    id_factura INT NOT NULL AUTO_INCREMENT,
    id_cita INT NOT NULL,
    fecha_factura DATE NOT NULL,
    tipo_cobertura ENUM('SIS', 'PARTICULAR') NOT NULL,
    monto_total DECIMAL(10, 2) NOT NULL,
    monto_cubierto DECIMAL(10, 2) DEFAULT 0.00,
    monto_paciente DECIMAL(10, 2) NOT NULL,
    estado ENUM('PENDIENTE', 'PAGADA', 'ANULADA') DEFAULT 'PENDIENTE',
    PRIMARY KEY (id_factura),
    UNIQUE KEY uq_factura_cita (id_cita),
    CONSTRAINT fk_factura_cita FOREIGN KEY (id_cita)
        REFERENCES cita (id_cita)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS pago (
    id_pago INT NOT NULL AUTO_INCREMENT,
    id_factura INT NOT NULL,
    fecha_pago DATE NOT NULL,
    metodo_pago ENUM('EFECTIVO', 'YAPE', 'TRANSFERENCIA', 'TARJETA') NOT NULL,
    monto_pagado DECIMAL(10, 2) NOT NULL,
    estado_pago ENUM('PAGADO', 'PENDIENTE', 'RECHAZADO') DEFAULT 'PAGADO',
    PRIMARY KEY (id_pago),
    KEY ix_pago_factura (id_factura),
    CONSTRAINT fk_pago_factura FOREIGN KEY (id_factura)
        REFERENCES factura (id_factura)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS historial_cita (
    id_historial INT NOT NULL AUTO_INCREMENT,
    id_cita INT NOT NULL,
    diagnostico VARCHAR(255),
    tratamiento VARCHAR(255),
    observaciones VARCHAR(500),
    calificacion INT,
    comentarios VARCHAR(500),
    PRIMARY KEY (id_historial),
    UNIQUE KEY uq_historial_cita (id_cita),
    CONSTRAINT fk_historial_cita FOREIGN KEY (id_cita)
        REFERENCES cita (id_cita)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS solicitud_informacion (
    id_solicitud INT NOT NULL AUTO_INCREMENT,
    nombres VARCHAR(100) NOT NULL,
    apellidos VARCHAR(100),
    correo VARCHAR(120),
    telefono VARCHAR(20),
    mensaje VARCHAR(500) NOT NULL,
    fecha_envio DATETIME DEFAULT CURRENT_TIMESTAMP,
    estado ENUM('PENDIENTE', 'ATENDIDO') DEFAULT 'PENDIENTE',
    PRIMARY KEY (id_solicitud)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS triaje_chatbot (
    id_triaje INT NOT NULL AUTO_INCREMENT,
    id_paciente INT NOT NULL,
    transcripcion_raw LONGTEXT NOT NULL,
    sintomas_clave VARCHAR(500),
    prioridad_ia VARCHAR(20) NOT NULL,
    recomendacion_especialidad INT,
    fecha_interaccion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_triaje),
    KEY ix_triaje_paciente_fecha (id_paciente, fecha_interaccion),
    CONSTRAINT fk_triaje_paciente FOREIGN KEY (id_paciente)
        REFERENCES paciente (id_paciente)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_triaje_especialidad FOREIGN KEY (recomendacion_especialidad)
        REFERENCES especialidad (id_especialidad)
        ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS notificacion (
    id_notificacion INT NOT NULL AUTO_INCREMENT,
    id_usuario INT NOT NULL,
    mensaje VARCHAR(300) NOT NULL,
    tipo VARCHAR(30) NOT NULL DEFAULT 'info',
    leida TINYINT(1) NOT NULL DEFAULT 0,
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_notificacion),
    KEY ix_notificacion_usuario_fecha (id_usuario, fecha),
    CONSTRAINT fk_notificacion_usuario FOREIGN KEY (id_usuario)
        REFERENCES usuario (id_usuario)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS log_sistema (
    id_log INT NOT NULL AUTO_INCREMENT,
    id_usuario INT,
    accion VARCHAR(100) NOT NULL,
    detalle VARCHAR(500),
    ip VARCHAR(45),
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_log),
    KEY ix_log_fecha (fecha),
    CONSTRAINT fk_log_usuario FOREIGN KEY (id_usuario)
        REFERENCES usuario (id_usuario)
        ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT IGNORE INTO especialidad (nombre, descripcion, precio_base)
VALUES
    ('Pediatría', 'Atención médica infantil', 50.00),
    ('Neumología', 'Enfermedades respiratorias', 50.00),
    ('Medicina Física y Rehabilitación', 'Rehabilitación y fisioterapia', 50.00),
    ('Otorrinolaringología', 'Oído, nariz y garganta', 50.00),
    ('Infectología', 'Enfermedades infecciosas', 50.00),
    ('Gastroenterología', 'Aparato digestivo', 50.00),
    ('Endocrinología', 'Sistema endocrino', 50.00),
    ('Medicina General', 'Atención médica general', 50.00),
    ('Medicina Interna', 'Atención integral de adultos', 50.00),
    ('Traumatología', 'Lesiones del sistema musculoesquelético', 50.00),
    ('Oncología', 'Prevención y tratamiento del cáncer', 50.00),
    ('Nefrología', 'Enfermedades renales', 50.00),
    ('Cardiología', 'Enfermedades cardiovasculares', 50.00),
    ('Psiquiatría', 'Salud mental', 50.00),
    ('Cirugía General', 'Atención quirúrgica general', 50.00),
    ('Cirugía Plástica', 'Cirugía plástica y reconstructiva', 50.00),
    ('Oftalmología', 'Salud visual', 50.00),
    ('Neurología', 'Sistema nervioso', 50.00),
    ('Anestesiología', 'Anestesia y sedación', 50.00),
    ('Urología', 'Sistema urinario', 50.00),
    ('Ginecología', 'Salud ginecológica', 50.00),
    ('CRED', 'Crecimiento y desarrollo infantil', 50.00);

CREATE OR REPLACE VIEW vw_citas_detalle AS
SELECT
    c.id_cita,
    c.fecha_cita,
    c.hora_cita,
    CONCAT(up.nombres, ' ', up.apellidos) AS paciente,
    p.dni AS dni_paciente,
    p.tipo_seguro,
    CONCAT(um.nombres, ' ', um.apellidos) AS medico,
    e.nombre AS especialidad,
    c.motivo,
    c.estado AS estado_cita,
    f.monto_total,
    f.monto_paciente,
    f.estado AS estado_factura
FROM cita c
JOIN paciente p ON p.id_paciente = c.id_paciente
JOIN usuario up ON up.id_usuario = p.id_usuario
JOIN medico m ON m.id_medico = c.id_medico
JOIN usuario um ON um.id_usuario = m.id_usuario
JOIN especialidad e ON e.id_especialidad = m.id_especialidad
LEFT JOIN factura f ON f.id_cita = c.id_cita;
