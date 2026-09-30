-- Create pgvector extension
-- Prerequisites: pgvector must be enabled in RDS parameter group (rds.allowed_extensions)
CREATE EXTENSION IF NOT EXISTS vector;

-- Add embedding column to ai_chat_batches for semantic search
ALTER TABLE ai_chat_batches
ADD COLUMN IF NOT EXISTS embedding vector(1536);

-- Create index for vector similarity search
CREATE INDEX IF NOT EXISTS idx_ai_chat_batches_embedding ON ai_chat_batches
USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);
