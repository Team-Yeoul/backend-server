-- 기억 계층 1차: 배치 임베딩 (명세 ai_chat_inner.md §13). 번호는 V28 (V27은 온보딩 마이그레이션이 사용)
-- 임베딩은 파생 데이터라 차원 변경 시 기존 값을 비운다 (V18은 1536차원, Bedrock Titan Text Embeddings V2는 1024차원)
-- 사전 조건: V18에서 vector 확장이 이미 활성화되어 있어야 한다

DROP INDEX IF EXISTS idx_user_topics_embedding;
DROP INDEX IF EXISTS idx_user_insights_embedding;

ALTER TABLE user_topics
    ALTER COLUMN embedding TYPE vector(1024) USING NULL;

ALTER TABLE user_insights
    ALTER COLUMN embedding TYPE vector(1024) USING NULL;

CREATE INDEX IF NOT EXISTS idx_user_topics_embedding ON user_topics
    USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);

CREATE INDEX IF NOT EXISTS idx_user_insights_embedding ON user_insights
    USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);

-- 배치 임베딩: 벡터와 처리 상태 (PENDING: 아직 계산 안 함, DONE: 계산 또는 생략 완료)
ALTER TABLE ai_chat_batches
    ADD COLUMN IF NOT EXISTS embedding vector(1024);

ALTER TABLE ai_chat_batches
    ADD COLUMN IF NOT EXISTS embedding_state VARCHAR(20) NOT NULL DEFAULT 'PENDING';

CREATE INDEX IF NOT EXISTS idx_ai_chat_batches_embedding_state
    ON ai_chat_batches(status, embedding_state);
