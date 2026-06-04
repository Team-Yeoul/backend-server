CREATE TABLE IF NOT EXISTS tail_questions (
    tail_id            UUID      PRIMARY KEY DEFAULT gen_random_uuid(),
    parent_question_id UUID      NOT NULL REFERENCES daily_questions(question_id) ON DELETE CASCADE,
    question_text      TEXT      NOT NULL,
    user_answer        TEXT,
    created_at         TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_tail_questions_parent ON tail_questions(parent_question_id);
