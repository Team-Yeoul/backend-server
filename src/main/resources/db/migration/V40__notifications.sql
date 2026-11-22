-- 알림함. 서버 이벤트(친구 평가, 새 코그니, 리포트 완료, 기록 리마인더)를 저장하고 기기와 무관하게 조회한다.
CREATE TABLE IF NOT EXISTS notifications (
    notification_id  UUID         PRIMARY KEY,
    user_id          UUID         NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    type             VARCHAR(30)  NOT NULL,
    title            VARCHAR(100) NOT NULL,
    body             VARCHAR(300) NOT NULL,
    target_id        VARCHAR(100),
    dedupe_key       VARCHAR(100),
    created_at       TIMESTAMP    NOT NULL,
    read_at          TIMESTAMP,
    CONSTRAINT notifications_type_check CHECK (type IN ('FRIEND_RESPONSE', 'COGNI_FOUND', 'REPORT_READY', 'RECORD_REMINDER'))
);

CREATE INDEX IF NOT EXISTS idx_notifications_user_created ON notifications(user_id, created_at DESC, notification_id DESC);

-- 같은 사용자에게 같은 리마인더가 두 번 쌓이지 않게 한다.
CREATE UNIQUE INDEX IF NOT EXISTS uq_notifications_user_type_dedupe
    ON notifications(user_id, type, dedupe_key) WHERE dedupe_key IS NOT NULL;
