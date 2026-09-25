-- AI Counseling Sessions
CREATE TABLE IF NOT EXISTS ai_chat_sessions (
    session_id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    title VARCHAR(255) NOT NULL,
    active_branch_id UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_ai_chat_sessions_user_id ON ai_chat_sessions(user_id);

-- AI Chat Branches
CREATE TABLE IF NOT EXISTS ai_chat_branches (
    branch_id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    parent_branch_id UUID,
    fork_message_id UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (session_id) REFERENCES ai_chat_sessions(session_id) ON DELETE CASCADE
);

CREATE INDEX idx_ai_chat_branches_session_id ON ai_chat_branches(session_id);

-- Side Threads
CREATE TABLE IF NOT EXISTS ai_chat_side_threads (
    side_thread_id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    anchor_message_id UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (session_id) REFERENCES ai_chat_sessions(session_id) ON DELETE CASCADE,
    FOREIGN KEY (branch_id) REFERENCES ai_chat_branches(branch_id) ON DELETE CASCADE
);

CREATE INDEX idx_ai_chat_side_threads_branch_id ON ai_chat_side_threads(branch_id);

-- AI Chat Messages
CREATE TABLE IF NOT EXISTS ai_chat_messages (
    message_id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    side_thread_id UUID,
    role VARCHAR(20) NOT NULL,
    active_revision_id UUID,
    selected_generation_id UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (session_id) REFERENCES ai_chat_sessions(session_id) ON DELETE CASCADE,
    FOREIGN KEY (branch_id) REFERENCES ai_chat_branches(branch_id) ON DELETE CASCADE,
    FOREIGN KEY (side_thread_id) REFERENCES ai_chat_side_threads(side_thread_id) ON DELETE CASCADE
);

CREATE INDEX idx_ai_chat_messages_branch_id ON ai_chat_messages(branch_id);
CREATE INDEX idx_ai_chat_messages_session_id ON ai_chat_messages(session_id);

-- Message Revisions
CREATE TABLE IF NOT EXISTS ai_chat_message_revisions (
    revision_id UUID PRIMARY KEY,
    message_id UUID NOT NULL,
    revision_no INT NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (message_id) REFERENCES ai_chat_messages(message_id) ON DELETE CASCADE,
    UNIQUE (message_id, revision_no)
);

CREATE INDEX idx_ai_chat_message_revisions_message_id ON ai_chat_message_revisions(message_id);

-- Message Generations (AI Response Variations)
CREATE TABLE IF NOT EXISTS ai_chat_message_generations (
    generation_id UUID PRIMARY KEY,
    message_id UUID NOT NULL,
    generation_no INT NOT NULL,
    content TEXT NOT NULL,
    is_selected BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (message_id) REFERENCES ai_chat_messages(message_id) ON DELETE CASCADE,
    UNIQUE (message_id, generation_no)
);

CREATE INDEX idx_ai_chat_message_generations_message_id ON ai_chat_message_generations(message_id);

-- Chat Batches (Semantic Grouping of Messages)
CREATE TABLE IF NOT EXISTS ai_chat_batches (
    batch_id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    side_thread_id UUID,
    status VARCHAR(20) NOT NULL,
    summary TEXT,
    semantic_traits JSONB,
    interaction_traits JSONB,
    embedding vector(1536),
    analysis_version VARCHAR(50),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (session_id) REFERENCES ai_chat_sessions(session_id) ON DELETE CASCADE,
    FOREIGN KEY (branch_id) REFERENCES ai_chat_branches(branch_id) ON DELETE CASCADE,
    FOREIGN KEY (side_thread_id) REFERENCES ai_chat_side_threads(side_thread_id) ON DELETE CASCADE
);

CREATE INDEX idx_ai_chat_batches_branch_id ON ai_chat_batches(branch_id);

-- Batch-Message Junction
CREATE TABLE IF NOT EXISTS batch_messages (
    batch_id UUID NOT NULL,
    message_id UUID NOT NULL,
    sequence_no INT NOT NULL,
    relevance_score NUMERIC(5,4),
    PRIMARY KEY (batch_id, message_id),
    FOREIGN KEY (batch_id) REFERENCES ai_chat_batches(batch_id) ON DELETE CASCADE,
    FOREIGN KEY (message_id) REFERENCES ai_chat_messages(message_id) ON DELETE CASCADE
);

-- User Topics (Long-term Subject Tracking)
CREATE TABLE IF NOT EXISTS user_topics (
    topic_id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    title VARCHAR(255) NOT NULL,
    summary TEXT,
    traits JSONB,
    status VARCHAR(20) NOT NULL,
    merged_into_topic_id UUID,
    embedding vector(1536),
    analysis_version VARCHAR(50),
    first_observed_at TIMESTAMP,
    last_observed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_user_topics_user_id ON user_topics(user_id);

-- Message-Topic Junction
CREATE TABLE IF NOT EXISTS message_topics (
    message_id UUID NOT NULL,
    topic_id UUID NOT NULL,
    relevance_score NUMERIC(5,4),
    PRIMARY KEY (message_id, topic_id),
    FOREIGN KEY (message_id) REFERENCES ai_chat_messages(message_id) ON DELETE CASCADE,
    FOREIGN KEY (topic_id) REFERENCES user_topics(topic_id) ON DELETE CASCADE
);

-- Topic Relations (DAG Structure)
CREATE TABLE IF NOT EXISTS topic_relations (
    relation_id UUID PRIMARY KEY,
    from_topic_id UUID NOT NULL,
    to_topic_id UUID NOT NULL,
    relation_type VARCHAR(50) NOT NULL,
    confidence NUMERIC(5,4),
    relation_summary TEXT,
    analysis_version VARCHAR(50),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (from_topic_id) REFERENCES user_topics(topic_id) ON DELETE CASCADE,
    FOREIGN KEY (to_topic_id) REFERENCES user_topics(topic_id) ON DELETE CASCADE,
    UNIQUE (from_topic_id, to_topic_id, relation_type)
);

CREATE INDEX idx_topic_relations_from_topic_id ON topic_relations(from_topic_id);
CREATE INDEX idx_topic_relations_to_topic_id ON topic_relations(to_topic_id);

-- Topic Occurrences (Session-Specific Topic Manifestations)
CREATE TABLE IF NOT EXISTS topic_occurrences (
    occurrence_id UUID PRIMARY KEY,
    topic_id UUID NOT NULL,
    session_id UUID NOT NULL,
    branch_id UUID NOT NULL,
    side_thread_id UUID,
    local_summary TEXT,
    local_traits JSONB,
    confidence NUMERIC(5,4),
    first_observed_at TIMESTAMP,
    last_observed_at TIMESTAMP,
    analysis_version VARCHAR(50),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (topic_id) REFERENCES user_topics(topic_id) ON DELETE CASCADE,
    FOREIGN KEY (session_id) REFERENCES ai_chat_sessions(session_id) ON DELETE CASCADE,
    FOREIGN KEY (branch_id) REFERENCES ai_chat_branches(branch_id) ON DELETE CASCADE,
    FOREIGN KEY (side_thread_id) REFERENCES ai_chat_side_threads(side_thread_id) ON DELETE CASCADE
);

CREATE INDEX idx_topic_occurrences_topic_id ON topic_occurrences(topic_id);
CREATE INDEX idx_topic_occurrences_session_id ON topic_occurrences(session_id);

-- Occurrence-Batch Junction
CREATE TABLE IF NOT EXISTS occurrence_batches (
    occurrence_id UUID NOT NULL,
    batch_id UUID NOT NULL,
    relevance_score NUMERIC(5,4),
    PRIMARY KEY (occurrence_id, batch_id),
    FOREIGN KEY (occurrence_id) REFERENCES topic_occurrences(occurrence_id) ON DELETE CASCADE,
    FOREIGN KEY (batch_id) REFERENCES ai_chat_batches(batch_id) ON DELETE CASCADE
);

-- User Insights (Evidence-Based Understanding)
CREATE TABLE IF NOT EXISTS user_insights (
    insight_id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    insight_type VARCHAR(50) NOT NULL,
    content TEXT NOT NULL,
    confidence NUMERIC(5,4),
    stability NUMERIC(5,4),
    status VARCHAR(20) NOT NULL,
    embedding vector(1536),
    analysis_version VARCHAR(50),
    first_observed_at TIMESTAMP,
    last_reinforced_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_user_insights_user_id ON user_insights(user_id);

-- Insight Evidences
CREATE TABLE IF NOT EXISTS insight_evidences (
    evidence_id UUID PRIMARY KEY,
    insight_id UUID NOT NULL,
    message_id UUID,
    batch_id UUID,
    record_id UUID,
    trigger_id UUID,
    mirror_id UUID,
    polarity VARCHAR(20) NOT NULL,
    source_reliability NUMERIC(5,4),
    explicitness NUMERIC(5,4),
    independence_group_id UUID,
    weight NUMERIC(7,4),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (insight_id) REFERENCES user_insights(insight_id) ON DELETE CASCADE,
    FOREIGN KEY (message_id) REFERENCES ai_chat_messages(message_id) ON DELETE CASCADE,
    FOREIGN KEY (batch_id) REFERENCES ai_chat_batches(batch_id) ON DELETE CASCADE,
    CHECK (
        (message_id IS NOT NULL)::INT +
        (batch_id IS NOT NULL)::INT +
        (record_id IS NOT NULL)::INT +
        (trigger_id IS NOT NULL)::INT +
        (mirror_id IS NOT NULL)::INT = 1
    )
);

CREATE INDEX idx_insight_evidences_insight_id ON insight_evidences(insight_id);

-- Message Feedbacks
CREATE TABLE IF NOT EXISTS ai_message_feedbacks (
    feedback_id UUID PRIMARY KEY,
    message_id UUID NOT NULL UNIQUE,
    rating VARCHAR(20) NOT NULL,
    reason_tags TEXT[],
    feedback_text TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (message_id) REFERENCES ai_chat_messages(message_id) ON DELETE CASCADE
);

CREATE INDEX idx_ai_message_feedbacks_message_id ON ai_message_feedbacks(message_id);

-- Response Traces
CREATE TABLE IF NOT EXISTS ai_response_traces (
    trace_id UUID PRIMARY KEY,
    assistant_message_id UUID NOT NULL UNIQUE,
    intent_hypotheses JSONB,
    selected_intent VARCHAR(255),
    ambiguity_score NUMERIC(5,4),
    context_resolution_level SMALLINT,
    response_depth SMALLINT,
    retrieved_context JSONB,
    execution_route VARCHAR(255),
    model_provider VARCHAR(50),
    model_id VARCHAR(255),
    model_role VARCHAR(100),
    context_router_version VARCHAR(50),
    retrieval_policy_version VARCHAR(50),
    model_router_version VARCHAR(50),
    prompt_version VARCHAR(50),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (assistant_message_id) REFERENCES ai_chat_messages(message_id) ON DELETE CASCADE
);

CREATE INDEX idx_ai_response_traces_assistant_message_id ON ai_response_traces(assistant_message_id);

-- Model Runs
CREATE TABLE IF NOT EXISTS ai_model_runs (
    run_id UUID PRIMARY KEY,
    parent_run_id UUID,
    request_id UUID,
    purpose VARCHAR(255),
    provider VARCHAR(50),
    model_id VARCHAR(255),
    role VARCHAR(100),
    input_token_count BIGINT,
    output_token_count BIGINT,
    latency_ms BIGINT,
    status VARCHAR(50),
    prompt_version VARCHAR(50),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (parent_run_id) REFERENCES ai_model_runs(run_id) ON DELETE SET NULL
);

CREATE INDEX idx_ai_model_runs_parent_run_id ON ai_model_runs(parent_run_id);
CREATE INDEX idx_ai_model_runs_request_id ON ai_model_runs(request_id);
