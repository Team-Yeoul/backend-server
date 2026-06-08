CREATE UNIQUE INDEX IF NOT EXISTS uix_daily_records_user_date
    ON daily_records (user_id, (created_at::date));
