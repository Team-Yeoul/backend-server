CREATE TABLE IF NOT EXISTS metacog_bettings (
    betting_id   UUID             PRIMARY KEY DEFAULT gen_random_uuid(),
    trigger_id   UUID             NOT NULL REFERENCES metacog_triggers(trigger_id) ON DELETE CASCADE,
    user_id      UUID             NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    betting_coin INTEGER          NOT NULL,
    error_margin DOUBLE PRECISION,
    is_bankrupt  BOOLEAN,
    reward_coin  INTEGER,
    created_at   TIMESTAMP        NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_metacog_bettings_user_id ON metacog_bettings(user_id);
CREATE INDEX IF NOT EXISTS idx_metacog_bettings_trigger_id ON metacog_bettings(trigger_id);
