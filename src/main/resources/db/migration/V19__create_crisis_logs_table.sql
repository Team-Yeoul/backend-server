-- Crisis Logs for detecting and tracking crisis keywords
CREATE TABLE IF NOT EXISTS crisis_logs (
    log_id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    detected_keyword VARCHAR(255) NOT NULL,
    filter_stage VARCHAR(20) NOT NULL,
    action_taken VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_crisis_logs_user_id ON crisis_logs(user_id);
CREATE INDEX IF NOT EXISTS idx_crisis_logs_created_at ON crisis_logs(created_at);
