-- 사용자 동의 현재 상태 (종류별 최신 한 건)와 변경 이력.
-- 동의 종류: SERVICE, PRIVACY(필수), SENSITIVE(민감정보 AI 처리), MARKETING(선택).
CREATE TABLE IF NOT EXISTS user_consents (
    user_id        UUID        NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    consent_type   VARCHAR(20) NOT NULL,
    agreed         BOOLEAN     NOT NULL,
    terms_version  VARCHAR(20) NOT NULL,
    changed_at     TIMESTAMP   NOT NULL,
    PRIMARY KEY (user_id, consent_type),
    CONSTRAINT user_consents_type_check CHECK (consent_type IN ('SERVICE', 'PRIVACY', 'SENSITIVE', 'MARKETING'))
);

-- 변경 이력은 추가만 한다. 사용자 삭제(탈퇴 배치) 때 함께 지운다.
CREATE TABLE IF NOT EXISTS user_consent_histories (
    history_id     UUID        PRIMARY KEY,
    user_id        UUID        NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    consent_type   VARCHAR(20) NOT NULL,
    agreed         BOOLEAN     NOT NULL,
    terms_version  VARCHAR(20) NOT NULL,
    changed_at     TIMESTAMP   NOT NULL,
    CONSTRAINT user_consent_histories_type_check CHECK (consent_type IN ('SERVICE', 'PRIVACY', 'SENSITIVE', 'MARKETING'))
);

CREATE INDEX IF NOT EXISTS idx_user_consent_histories_user ON user_consent_histories(user_id, changed_at);
