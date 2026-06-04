CREATE TABLE IF NOT EXISTS user_notification_settings (
    user_id                  UUID    PRIMARY KEY REFERENCES users(user_id) ON DELETE CASCADE,
    daily_question_enabled   BOOLEAN NOT NULL DEFAULT true,
    report_enabled           BOOLEAN NOT NULL DEFAULT true,
    marketing_enabled        BOOLEAN NOT NULL DEFAULT false
);
