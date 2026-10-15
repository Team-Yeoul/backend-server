-- Create pgvector extension
-- Prerequisites: pgvector must be enabled in RDS parameter group (rds.allowed_extensions)
CREATE EXTENSION IF NOT EXISTS vector;

-- Add embedding columns for semantic search
ALTER TABLE user_topics
ADD COLUMN IF NOT EXISTS embedding vector(1536);

ALTER TABLE user_insights
ADD COLUMN IF NOT EXISTS embedding vector(1536);

-- Create indexes for vector similarity search
CREATE INDEX IF NOT EXISTS idx_user_topics_embedding ON user_topics
USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);

CREATE INDEX IF NOT EXISTS idx_user_insights_embedding ON user_insights
USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);
