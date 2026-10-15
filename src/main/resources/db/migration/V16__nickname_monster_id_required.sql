ALTER TABLE nicknames
    DROP COLUMN IF EXISTS nickname;

ALTER TABLE nicknames
    ALTER COLUMN monster_id SET NOT NULL;
