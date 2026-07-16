-- Esquema inicial de la carta de postres.

CREATE TABLE postre (
    id                  BIGSERIAL PRIMARY KEY,
    nombre              VARCHAR(255)   NOT NULL,
    descripcion         TEXT,
    precio              NUMERIC(10, 2) NOT NULL,
    alergenos           VARCHAR(255),
    imagen_url          VARCHAR(512),
    activo              BOOLEAN        NOT NULL DEFAULT TRUE,
    orden               INTEGER        NOT NULL DEFAULT 0,
    fecha_creacion      TIMESTAMP      NOT NULL,
    fecha_actualizacion TIMESTAMP      NOT NULL,
    CONSTRAINT chk_postre_precio_no_negativo CHECK (precio >= 0)
);

-- Da soporte a findByActivoTrueOrderByOrdenAsc(), la consulta de la carta publica.
CREATE INDEX idx_postre_activo_orden ON postre (activo, orden);

CREATE TABLE usuario (
    id             BIGSERIAL PRIMARY KEY,
    username       VARCHAR(100) NOT NULL,
    -- Hash BCrypt ($2a$...), 60 caracteres. Nunca password en claro.
    password       VARCHAR(100) NOT NULL,
    nombre         VARCHAR(255),
    activo         BOOLEAN      NOT NULL DEFAULT TRUE,
    fecha_creacion TIMESTAMP    NOT NULL,
    CONSTRAINT uq_usuario_username UNIQUE (username)
);
