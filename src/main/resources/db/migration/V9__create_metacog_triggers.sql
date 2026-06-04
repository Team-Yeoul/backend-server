CREATE TABLE IF NOT EXISTS metacog_triggers (
    trigger_id             UUID             PRIMARY KEY DEFAULT gen_random_uuid(),
    record_id              UUID             NOT NULL REFERENCES daily_records(record_id) ON DELETE CASCADE,
    user_id                UUID             NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    domain                 VARCHAR(20)      NOT NULL,
    predicted_score        DOUBLE PRECISION NOT NULL,
    predicted_time_min     DOUBLE PRECISION NOT NULL,
    predicted_satisfaction DOUBLE PRECISION NOT NULL,
    actual_score           DOUBLE PRECISION,
    actual_time_min        DOUBLE PRECISION,
    actual_satisfaction    DOUBLE PRECISION,
    mae_score              DOUBLE PRECISION,
    mae_time               DOUBLE PRECISION,
    mae_satisfaction       DOUBLE PRECISION,
    created_at             TIMESTAMP        NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_metacog_triggers_user_id ON metacog_triggers(user_id);
CREATE INDEX IF NOT EXISTS idx_metacog_triggers_record_id ON metacog_triggers(record_id);
