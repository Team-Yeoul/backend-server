-- Add missing columns to users table to match UserEntity schema
-- (username was already added in V14__sync_latest_erd.sql)
ALTER TABLE users
ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;

ALTER TABLE users
ADD COLUMN IF NOT EXISTS fast_delete_requested BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE users
ADD COLUMN IF NOT EXISTS guardian_consent_at TIMESTAMP;
