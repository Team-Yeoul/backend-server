-- 영역별 편차 누적 조회(사용자 + 상태 + 기간 범위, 생성 시각 정렬)용 복합 인덱스
CREATE INDEX IF NOT EXISTS idx_metacog_triggers_user_status_created
    ON metacog_triggers (user_id, status, created_at);
