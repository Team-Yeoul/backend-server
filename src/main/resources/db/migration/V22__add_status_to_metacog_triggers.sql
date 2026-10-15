-- Add missing status column to metacog_triggers table
ALTER TABLE metacog_triggers
ADD COLUMN IF NOT EXISTS status VARCHAR(50) NOT NULL DEFAULT 'PREDICTED';
