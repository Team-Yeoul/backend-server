-- 사용자 진술 근거 (명세 §34): 사용자가 직접 말하거나 정정한 내용을 근거로 남긴다.
-- 분석 추론 근거는 message_id 또는 batch_id를 쓴다. 사용자 진술 근거는 메시지 없이 user_statement_kind만 쓴다.

ALTER TABLE insight_evidences ADD COLUMN IF NOT EXISTS user_statement_kind VARCHAR(30);

-- V15의 출처 CHECK는 이름 없이 만들어졌으므로 이름을 찾아 제거한다
DO $$
DECLARE r RECORD;
BEGIN
    FOR r IN SELECT conname FROM pg_constraint
             WHERE conrelid = 'insight_evidences'::regclass AND contype = 'c' LOOP
        EXECUTE format('ALTER TABLE insight_evidences DROP CONSTRAINT %I', r.conname);
    END LOOP;
END $$;

ALTER TABLE insight_evidences ADD CONSTRAINT insight_evidences_source_check CHECK (
    (message_id IS NOT NULL)::INT +
    (batch_id IS NOT NULL)::INT +
    (record_id IS NOT NULL)::INT +
    (trigger_id IS NOT NULL)::INT +
    (mirror_id IS NOT NULL)::INT +
    (user_statement_kind IS NOT NULL)::INT = 1
);

ALTER TABLE insight_evidences ADD CONSTRAINT insight_evidences_user_statement_kind_check CHECK (
    user_statement_kind IS NULL OR user_statement_kind IN ('EXPLICIT_STATEMENT', 'EXPLICIT_CORRECTION')
);
