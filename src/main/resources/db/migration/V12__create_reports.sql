CREATE TABLE IF NOT EXISTS reports (
    report_id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id           UUID        NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    report_type       VARCHAR(30) NOT NULL,
    content           JSONB       NOT NULL DEFAULT '{}'::jsonb,
    target_start_date DATE        NOT NULL,
    target_end_date   DATE        NOT NULL,
    accuracy          DOUBLE PRECISION,
    nickname_unlocked BOOLEAN     NOT NULL DEFAULT false,
    nickname_self     VARCHAR(255),
    nickname_others   VARCHAR(255),
    nickname_ai       VARCHAR(255),
    day_zero_unlocked BOOLEAN     NOT NULL DEFAULT false,
    created_at        TIMESTAMP   NOT NULL DEFAULT now(),
    updated_at        TIMESTAMP   NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_reports_user_id ON reports(user_id);
CREATE INDEX IF NOT EXISTS idx_reports_user_type ON reports(user_id, report_type);
CREATE INDEX IF NOT EXISTS idx_reports_user_created_at ON reports(user_id, created_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS ux_reports_user_type_target_range
    ON reports(user_id, report_type, target_start_date, target_end_date);
