CREATE TABLE IF NOT EXISTS reports (
    report_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID        NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    report_type VARCHAR(20) NOT NULL,
    content     JSONB       NOT NULL DEFAULT '{}'::jsonb,
    created_at  TIMESTAMP   NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_reports_user_id ON reports(user_id);
CREATE INDEX IF NOT EXISTS idx_reports_user_type ON reports(user_id, report_type);
CREATE INDEX IF NOT EXISTS idx_reports_user_created_at ON reports(user_id, created_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS uk_reports_user_type_period
    ON reports (
        user_id,
        report_type,
        ((content -> 'period' ->> 'start_date')),
        ((content -> 'period' ->> 'end_date'))
    )
    WHERE content ? 'period';
