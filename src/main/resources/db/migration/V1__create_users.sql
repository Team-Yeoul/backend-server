CREATE TABLE IF NOT EXISTS users (
    user_id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email           VARCHAR(255) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(20)  NOT NULL DEFAULT 'USER',
    birth_date      DATE,
    subscription_tier VARCHAR(20) NOT NULL DEFAULT 'FREE',
    created_at      TIMESTAMP    NOT NULL DEFAULT now()
);
