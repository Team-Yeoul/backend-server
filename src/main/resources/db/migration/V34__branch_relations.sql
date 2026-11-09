-- 브랜치 관계 (명세 §9). 같은 세션의 두 브랜치가 같은 주제를 다룰 때 의미 관계를 저장한다.
CREATE TABLE IF NOT EXISTS branch_relations (
    relation_id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    branch_a_id UUID NOT NULL,
    branch_b_id UUID NOT NULL,
    topic_id UUID NOT NULL,
    relation_type VARCHAR(50) NOT NULL,
    confidence NUMERIC(5,4),
    relation_summary TEXT,
    analysis_version VARCHAR(50),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (branch_a_id <> branch_b_id),
    UNIQUE (branch_a_id, branch_b_id, topic_id, relation_type)
);

CREATE INDEX IF NOT EXISTS idx_branch_relations_session ON branch_relations (session_id);
