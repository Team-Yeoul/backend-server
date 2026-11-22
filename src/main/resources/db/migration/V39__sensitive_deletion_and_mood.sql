-- 민감정보 삭제 유예(1개월 보관) 동의 종류와 예약 삭제, 날짜별 기분 기록.

-- 동의 종류에 삭제 유예 동의(DELAYED_DELETION) 추가
ALTER TABLE user_consents DROP CONSTRAINT IF EXISTS user_consents_type_check;
ALTER TABLE user_consents ADD CONSTRAINT user_consents_type_check
    CHECK (consent_type IN ('SERVICE', 'PRIVACY', 'SENSITIVE', 'MARKETING', 'DELAYED_DELETION'));

ALTER TABLE user_consent_histories DROP CONSTRAINT IF EXISTS user_consent_histories_type_check;
ALTER TABLE user_consent_histories ADD CONSTRAINT user_consent_histories_type_check
    CHECK (consent_type IN ('SERVICE', 'PRIVACY', 'SENSITIVE', 'MARKETING', 'DELAYED_DELETION'));

-- 민감정보 삭제 예약. 철회 후 보관 기간(1개월)이 지나면 배치가 파기하고 행을 지운다.
CREATE TABLE IF NOT EXISTS sensitive_deletion_schedules (
    user_id       UUID      PRIMARY KEY REFERENCES users(user_id) ON DELETE CASCADE,
    requested_at  TIMESTAMP NOT NULL,
    execute_at    TIMESTAMP NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_sensitive_deletion_schedules_execute ON sensitive_deletion_schedules(execute_at);

-- 날짜별 기분(하루 한 건). 민감정보로 취급한다.
CREATE TABLE IF NOT EXISTS mood_records (
    user_id     UUID        NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    mood_date   DATE        NOT NULL,
    mood        VARCHAR(30) NOT NULL,
    updated_at  TIMESTAMP   NOT NULL,
    PRIMARY KEY (user_id, mood_date),
    CONSTRAINT mood_records_mood_check CHECK (mood IN ('VERY_UNPLEASANT', 'UNPLEASANT', 'NEUTRAL', 'PLEASANT', 'VERY_PLEASANT'))
);
