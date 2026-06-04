CREATE TABLE IF NOT EXISTS accuracy_logs (
    log_id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID         NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    accuracy_percent INTEGER      NOT NULL,
    xp_delta         DOUBLE PRECISION NOT NULL DEFAULT 0,
    mae_delta        DOUBLE PRECISION NOT NULL DEFAULT 0,
    score_basis      VARCHAR(30)  NOT NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_accuracy_logs_user_id ON accuracy_logs(user_id);
