USE hospital_san_jose;

CREATE TABLE password_reset_token (
    user_id INT NOT NULL,
    token_hash CHAR(64) NOT NULL,
    expires_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (user_id),
    KEY ix_password_reset_expires_at (expires_at),
    CONSTRAINT fk_password_reset_token_usuario
        FOREIGN KEY (user_id)
        REFERENCES usuario (id_usuario)
        ON UPDATE CASCADE
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
