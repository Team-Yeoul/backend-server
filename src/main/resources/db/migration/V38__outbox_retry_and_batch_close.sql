-- 아웃박스 재시도와 실패 확정 (명세 §85). 한 이벤트가 계속 실패해도 뒤 이벤트가 막히지 않도록
-- 시도 횟수와 마지막 오류를 남기고, 한도를 넘으면 failed_at을 찍어 더 이상 재시도하지 않는다.
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS attempt_count INT NOT NULL DEFAULT 0;
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS last_error VARCHAR(500);
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS failed_at TIMESTAMP;

-- 유휴 배치 닫기 (명세 §13, §94): 열려 있고 마지막 활동이 오래된 배치를 찾는다
CREATE INDEX IF NOT EXISTS idx_ai_chat_batches_status_updated ON ai_chat_batches(status, updated_at);
