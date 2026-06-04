CREATE TABLE IF NOT EXISTS daily_questions (
    question_id        UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    record_id          UUID         NOT NULL REFERENCES daily_records(record_id) ON DELETE CASCADE,
    question_type      VARCHAR(30)  NOT NULL,
    question_text      TEXT         NOT NULL,
    answer_type        VARCHAR(10)  NOT NULL DEFAULT 'TEXT',
    user_answer        TEXT,
    user_answer_tags   TEXT,
    emotion_tag        VARCHAR(50),
    scene_description  TEXT,
    is_myself_moment   BOOLEAN      NOT NULL DEFAULT false,
    myself_moment_desc TEXT,
    depth_score        INTEGER      NOT NULL DEFAULT 1
);

CREATE INDEX IF NOT EXISTS idx_daily_questions_record_id ON daily_questions(record_id);
