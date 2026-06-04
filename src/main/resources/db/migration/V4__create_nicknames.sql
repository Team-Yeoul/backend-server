CREATE TABLE IF NOT EXISTS nicknames (
    nickname_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID        NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    nickname_type VARCHAR(20) NOT NULL,
    nickname      VARCHAR(50) NOT NULL,
    reason        VARCHAR(200) NOT NULL,
    created_by    UUID,
    created_at    TIMESTAMP   NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_nicknames_user_id ON nicknames(user_id);
