USE hospital_san_jose;

ALTER TABLE especialidad
    ADD COLUMN estado ENUM('ACTIVO', 'INACTIVO') NOT NULL DEFAULT 'ACTIVO';
