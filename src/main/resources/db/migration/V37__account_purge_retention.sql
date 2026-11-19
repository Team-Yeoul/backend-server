-- 계정 탈퇴 보존 정책 분리 (명세 ai_chat_inner.md §87: "계정 탈퇴 시 파생 데이터 포함 삭제",
-- "위기 감지 데이터와 일반 Memory 데이터의 보존 정책 분리").
--
-- 결정:
--  1) 위기 감지 로그(crisis_logs)와 구독(subscriptions)은 계정 삭제 후에도 행 자체는 남긴다.
--     안전 대응과 세무·환불·분쟁 대응에 기록이 필요하기 때문이다. 대신 users 삭제 시 user_id를 NULL로 만들어
--     신원을 제거한다 (ON DELETE SET NULL). 익명화된 행은 사용자와 연결되지 않는다.
--  2) 일반 Memory 데이터(상담 세션, 토픽, 인사이트, 객관화 미러 등)는 계정 삭제 시 완전 삭제한다.
--     이 테이블들은 users에 FK가 없으므로 애플리케이션 purge 단계(UserRepositoryAdapter.purge)에서 명시적으로 지운다.
--  3) payments는 user_id가 없고 subscription_id로만 구독에 연결된다. 구독 행의 user_id가 NULL이 되므로
--     결제 행은 별도 처리하지 않아도 식별자와 연결되지 않는다.
--
-- 주의: 이 마이그레이션 이전에 이미 삭제된 계정의 고아 행은 FK를 추가하기 전에 user_id를 NULL로 바꾼다.
-- 식별자 제거라는 결정과 결과가 같다.

ALTER TABLE crisis_logs
    ALTER COLUMN user_id DROP NOT NULL;

UPDATE crisis_logs c
SET user_id = NULL
WHERE c.user_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM users u WHERE u.user_id = c.user_id);

ALTER TABLE crisis_logs
    ADD CONSTRAINT fk_crisis_logs_user
        FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE SET NULL;

ALTER TABLE subscriptions
    ALTER COLUMN user_id DROP NOT NULL;

UPDATE subscriptions s
SET user_id = NULL
WHERE s.user_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM users u WHERE u.user_id = s.user_id);

ALTER TABLE subscriptions
    ADD CONSTRAINT fk_subscriptions_user
        FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE SET NULL;
