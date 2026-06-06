CREATE TABLE roles (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_roles_code UNIQUE (code)
);

CREATE TABLE app_users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role_id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_app_users_username UNIQUE (username),
    CONSTRAINT fk_app_users_role FOREIGN KEY (role_id) REFERENCES roles (id)
);

CREATE INDEX idx_app_users_role_id ON app_users (role_id);

INSERT INTO roles (code)
VALUES
    ('ADMIN'),
    ('USER');

-- 本機開發／整合測試用種子帳號 明文密碼皆為 test1234，以下為 BCrypt hash）
INSERT INTO app_users (username, password_hash, role_id)
VALUES
    (
        'admin',
        '$2y$10$tGPRljTfx1yPIZ7cJ/Y.jODG7vRfkaxYycT/jS/EcpJPfwnxMf9A.',
        (SELECT id FROM roles WHERE code = 'ADMIN')
    ),
    (
        'user',
        '$2y$10$tGPRljTfx1yPIZ7cJ/Y.jODG7vRfkaxYycT/jS/EcpJPfwnxMf9A.',
        (SELECT id FROM roles WHERE code = 'USER')
    ),
    (
        'user2',
        '$2y$10$tGPRljTfx1yPIZ7cJ/Y.jODG7vRfkaxYycT/jS/EcpJPfwnxMf9A.',
        (SELECT id FROM roles WHERE code = 'USER')
    ),
    (
        'user3',
        '$2y$10$tGPRljTfx1yPIZ7cJ/Y.jODG7vRfkaxYycT/jS/EcpJPfwnxMf9A.',
        (SELECT id FROM roles WHERE code = 'USER')
    ),
    (
        'user4',
        '$2y$10$tGPRljTfx1yPIZ7cJ/Y.jODG7vRfkaxYycT/jS/EcpJPfwnxMf9A.',
        (SELECT id FROM roles WHERE code = 'USER')
    ),
    (
        'user5',
        '$2y$10$tGPRljTfx1yPIZ7cJ/Y.jODG7vRfkaxYycT/jS/EcpJPfwnxMf9A.',
        (SELECT id FROM roles WHERE code = 'USER')
    );
