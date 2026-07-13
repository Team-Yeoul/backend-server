CREATE TABLE IF NOT EXISTS metacognition_tags (
    tag_id                UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id               UUID        NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    record_id             UUID        REFERENCES daily_records(record_id) ON DELETE CASCADE,
    source_type           VARCHAR(30) NOT NULL,
    source_id             UUID        NOT NULL,
    lens                  VARCHAR(40) NOT NULL,
    depth                 INTEGER     NOT NULL CHECK (depth BETWEEN 0 AND 3),
    depth_reason          TEXT        NOT NULL,
    evidence_spans        JSONB       NOT NULL DEFAULT '[]'::jsonb,
    somatic_trigger       BOOLEAN     NOT NULL DEFAULT false,
    conflict_lenses       JSONB       NOT NULL DEFAULT '[]'::jsonb,
    tie_break_rule        VARCHAR(80),
    llm_confidence        DOUBLE PRECISION NOT NULL,
    calibrated_confidence DOUBLE PRECISION,
    importance_weight     DOUBLE PRECISION NOT NULL,
    reliability_weight    DOUBLE PRECISION NOT NULL,
    psychological_score   DOUBLE PRECISION NOT NULL,
    observed_score        DOUBLE PRECISION NOT NULL,
    needs_human_review    BOOLEAN     NOT NULL DEFAULT false,
    created_at            TIMESTAMP   NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_metacognition_tags_user_created_at
    ON metacognition_tags(user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_metacognition_tags_source
    ON metacognition_tags(source_type, source_id);
CREATE INDEX IF NOT EXISTS idx_metacognition_tags_user_lens
    ON metacognition_tags(user_id, lens);
CREATE UNIQUE INDEX IF NOT EXISTS ux_metacognition_tags_source_lens
    ON metacognition_tags(source_type, source_id, lens);
