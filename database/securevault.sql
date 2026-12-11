-- MySQL 8.0.18+. Ejecutar con una cuenta administradora de MySQL.
CREATE DATABASE IF NOT EXISTS securevault CHARACTER SET utf8mb4;
USE securevault;

CREATE TABLE IF NOT EXISTS roles (
    codigo VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS usuarios (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    login VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    nombre VARCHAR(80) NOT NULL,
    apellido_paterno VARCHAR(80) NOT NULL,
    apellido_materno VARCHAR(80),
    correo VARCHAR(254) NOT NULL UNIQUE,
    rol_codigo VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    verificador_contrasena VARBINARY(255) NOT NULL,
    clave_publica_rsa VARBINARY(2048) NOT NULL,
    secreto_mfa_cifrado VARBINARY(512) NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    FOREIGN KEY (rol_codigo) REFERENCES roles (codigo)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS ordenes (
    id BINARY(16) PRIMARY KEY,
    solicitante_id BIGINT UNSIGNED NOT NULL,
    supervisor_id BIGINT UNSIGNED,
    estado ENUM('PENDIENTE', 'AUTORIZADA', 'RECHAZADA') NOT NULL DEFAULT 'PENDIENTE',
    datos_cifrados MEDIUMBLOB NOT NULL,
    respaldo_cifrado MEDIUMBLOB NOT NULL,
    huella_respaldo BINARY(32) NOT NULL,
    firma_solicitante VARBINARY(1024) NOT NULL,
    firma_supervisor VARBINARY(1024),
    creada_en TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    resuelta_en TIMESTAMP(6) NULL,
    INDEX (estado, creada_en),
    FOREIGN KEY (solicitante_id) REFERENCES usuarios (id),
    FOREIGN KEY (supervisor_id) REFERENCES usuarios (id),
    CONSTRAINT ck_orden_segregacion CHECK (supervisor_id IS NULL OR supervisor_id <> solicitante_id),
    CONSTRAINT ck_orden_resolucion CHECK (
        (estado = 'PENDIENTE' AND supervisor_id IS NULL AND firma_supervisor IS NULL AND resuelta_en IS NULL)
        OR (estado <> 'PENDIENTE' AND supervisor_id IS NOT NULL AND firma_supervisor IS NOT NULL AND resuelta_en IS NOT NULL)
    )
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS tokens_revocados (
    token_id BINARY(16) PRIMARY KEY,
    vence_en TIMESTAMP(6) NOT NULL,
    revocado_en TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS bitacora_seguridad (
    secuencia BIGINT UNSIGNED PRIMARY KEY,
    evento_en TIMESTAMP(6) NOT NULL,
    actor_id BIGINT UNSIGNED,
    tipo VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    resultado VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    referencia BINARY(16),
    hash_anterior BINARY(32) NOT NULL,
    hash_evento BINARY(32) NOT NULL UNIQUE,
    FOREIGN KEY (actor_id) REFERENCES usuarios (id)
) ENGINE = InnoDB;

INSERT IGNORE INTO roles (codigo) VALUES ('OPERADOR'), ('SUPERVISOR'), ('AUDITOR');

-- Cuenta dedicada. MySQL devuelve una contraseña aleatoria al crearla.
-- Guardar esa contraseña fuera del repositorio. En despliegue remoto, aprovisionar
-- la cuenta para la IP del Core y exigir TLS antes de usarla.
CREATE USER IF NOT EXISTS 'securevault_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT ON securevault.roles TO 'securevault_app'@'localhost';
GRANT SELECT ON securevault.usuarios TO 'securevault_app'@'localhost';
GRANT SELECT, INSERT ON securevault.ordenes TO 'securevault_app'@'localhost';
GRANT UPDATE (supervisor_id, estado, firma_supervisor, resuelta_en)
    ON securevault.ordenes TO 'securevault_app'@'localhost';
GRANT SELECT, INSERT ON securevault.tokens_revocados TO 'securevault_app'@'localhost';
GRANT SELECT, INSERT ON securevault.bitacora_seguridad TO 'securevault_app'@'localhost';
