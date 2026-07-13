CREATE EXTENSION IF NOT EXISTS pgcrypto;

ALTER TABLE IF EXISTS users
    ADD COLUMN IF NOT EXISTS username varchar(255);

ALTER TABLE IF EXISTS user_profiles
    ADD COLUMN IF NOT EXISTS accumulated_insight jsonb,
    ADD COLUMN IF NOT EXISTS insight_updated_at timestamp;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'daily_records' AND column_name = 'created_at')
       AND NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'daily_records' AND column_name = 'recorded_at') THEN
        ALTER TABLE daily_records RENAME COLUMN created_at TO recorded_at;
    END IF;
END $$;

ALTER TABLE IF EXISTS daily_records
    ADD COLUMN IF NOT EXISTS recorded_at timestamp,
    ADD COLUMN IF NOT EXISTS recorded_date date;

UPDATE daily_records
SET recorded_date = recorded_at::date
WHERE recorded_date IS NULL
  AND recorded_at IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_daily_records_user_recorded_date
    ON daily_records(user_id, recorded_date);

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'reports' AND column_name = 'target_start_date')
       AND NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'reports' AND column_name = 'period_start') THEN
        ALTER TABLE reports RENAME COLUMN target_start_date TO period_start;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'reports' AND column_name = 'target_end_date')
       AND NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'reports' AND column_name = 'period_end') THEN
        ALTER TABLE reports RENAME COLUMN target_end_date TO period_end;
    END IF;
END $$;

ALTER TABLE IF EXISTS reports
    ADD COLUMN IF NOT EXISTS period_start date,
    ADD COLUMN IF NOT EXISTS period_end date;

UPDATE reports
SET report_type = CASE report_type
    WHEN 'WEEK' THEN 'WEEKLY'
    WHEN 'MONTH' THEN 'MONTHLY'
    WHEN 'MY_REPORT' THEN 'LIFETIME'
    WHEN 'OBJECTIVE_FEEDBACK' THEN 'LIFETIME'
    ELSE report_type
END
WHERE report_type IN ('WEEK', 'MONTH', 'MY_REPORT', 'OBJECTIVE_FEEDBACK');

CREATE UNIQUE INDEX IF NOT EXISTS uk_reports_user_type_period_start
    ON reports(user_id, report_type, period_start);

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'user_notification_settings')
       AND NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'user_settings') THEN
        ALTER TABLE user_notification_settings RENAME TO user_settings;
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS user_settings (
    setting_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL UNIQUE,
    push_enabled boolean NOT NULL DEFAULT true,
    daily_question_time time NOT NULL DEFAULT '21:00',
    timezone varchar(255) NOT NULL DEFAULT 'Asia/Seoul',
    marketing_consent boolean NOT NULL DEFAULT false,
    updated_at timestamp NOT NULL DEFAULT now()
);

ALTER TABLE IF EXISTS user_settings
    ADD COLUMN IF NOT EXISTS setting_id uuid DEFAULT gen_random_uuid(),
    ADD COLUMN IF NOT EXISTS push_enabled boolean NOT NULL DEFAULT true,
    ADD COLUMN IF NOT EXISTS daily_question_time time NOT NULL DEFAULT '21:00',
    ADD COLUMN IF NOT EXISTS timezone varchar(255) NOT NULL DEFAULT 'Asia/Seoul',
    ADD COLUMN IF NOT EXISTS marketing_consent boolean NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS updated_at timestamp NOT NULL DEFAULT now();

UPDATE user_settings
SET setting_id = gen_random_uuid()
WHERE setting_id IS NULL;

DO $$
DECLARE
    pk_name text;
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'user_settings') THEN
        IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'user_settings' AND column_name = 'daily_question_enabled') THEN
            EXECUTE 'UPDATE user_settings SET push_enabled = COALESCE(daily_question_enabled, true) OR COALESCE(report_enabled, true)';
        END IF;
        IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'user_settings' AND column_name = 'marketing_enabled') THEN
            EXECUTE 'UPDATE user_settings SET marketing_consent = COALESCE(marketing_enabled, false)';
        END IF;
        SELECT conname INTO pk_name
        FROM pg_constraint
        WHERE conrelid = 'user_settings'::regclass
          AND contype = 'p'
        LIMIT 1;
        IF pk_name IS NOT NULL THEN
            EXECUTE format('ALTER TABLE user_settings DROP CONSTRAINT %I', pk_name);
        END IF;
        ALTER TABLE user_settings ALTER COLUMN setting_id SET NOT NULL;
        ALTER TABLE user_settings ADD PRIMARY KEY (setting_id);
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uk_user_settings_user_id
    ON user_settings(user_id);

CREATE TABLE IF NOT EXISTS device_tokens (
    device_token_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL,
    token varchar(255) NOT NULL UNIQUE,
    platform varchar(30) NOT NULL,
    last_used_at timestamp NOT NULL DEFAULT now()
);

ALTER TABLE IF EXISTS objective_mirrors
    ALTER COLUMN objective_fact DROP NOT NULL;

ALTER TABLE IF EXISTS mirror_monsters
    ADD COLUMN IF NOT EXISTS stage_titles jsonb,
    ADD COLUMN IF NOT EXISTS category varchar(50) NOT NULL DEFAULT 'COGNITIVE',
    ADD COLUMN IF NOT EXISTS awareness_level smallint NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS activeness smallint NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS universality smallint NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS maturity smallint NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS base_rarity_score smallint NOT NULL DEFAULT 4,
    ADD COLUMN IF NOT EXISTS base_rarity varchar(30) NOT NULL DEFAULT 'COMMON';

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'mirror_monsters' AND column_name = 'rarity') THEN
        EXECUTE 'UPDATE mirror_monsters SET base_rarity = rarity WHERE base_rarity IS NULL';
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS mirror_monster_detections (
    monster_detection_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    mirror_id uuid NOT NULL,
    monster_id uuid NOT NULL,
    detected_monster_count bigint NOT NULL DEFAULT 1
);

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_name = 'user_mirror_monsters') THEN
        EXECUTE 'INSERT INTO mirror_monster_detections (mirror_id, monster_id, detected_monster_count)
                 SELECT mirror_id, monster_id, 1 FROM user_mirror_monsters
                 ON CONFLICT DO NOTHING';
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS user_monsters (
    user_monster_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL,
    monster_id uuid NOT NULL,
    monster_count bigint NOT NULL DEFAULT 0,
    title_stage smallint NOT NULL DEFAULT 1,
    effective_rarity varchar(30),
    UNIQUE(user_id, monster_id)
);

ALTER TABLE IF EXISTS nicknames
    ADD COLUMN IF NOT EXISTS monster_id uuid;
