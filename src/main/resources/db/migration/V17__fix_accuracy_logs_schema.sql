-- Fix accuracy_percent column type from INTEGER to NUMERIC
ALTER TABLE accuracy_logs
ALTER COLUMN accuracy_percent TYPE numeric(38,2);

-- Add missing columns
ALTER TABLE accuracy_logs
ADD COLUMN IF NOT EXISTS record_id UUID,
ADD COLUMN IF NOT EXISTS trigger_id UUID;
