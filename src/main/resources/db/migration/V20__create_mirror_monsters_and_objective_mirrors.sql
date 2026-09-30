-- Mirror Monsters (Cognitive Pattern Library)
CREATE TABLE IF NOT EXISTS mirror_monsters (
    monster_id UUID PRIMARY KEY,
    monster_code VARCHAR(50) NOT NULL UNIQUE,
    stage_titles JSONB,
    monster_description TEXT NOT NULL,
    category VARCHAR(50) NOT NULL DEFAULT 'COGNITIVE',
    awareness_level SMALLINT NOT NULL DEFAULT 1,
    activeness SMALLINT NOT NULL DEFAULT 1,
    universality SMALLINT NOT NULL DEFAULT 1,
    maturity SMALLINT NOT NULL DEFAULT 1,
    base_rarity_score SMALLINT NOT NULL DEFAULT 4,
    base_rarity VARCHAR(30) NOT NULL DEFAULT 'COMMON',
    condition_type VARCHAR(50) NOT NULL,
    condition_value JSONB NOT NULL,
    icon_url VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_mirror_monsters_monster_code ON mirror_monsters(monster_code);

-- Objective Mirrors (User Reflections)
CREATE TABLE IF NOT EXISTS objective_mirrors (
    mirror_id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    record_id UUID NOT NULL,
    original_emotion TEXT NOT NULL,
    objective_fact TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_objective_mirrors_user_id ON objective_mirrors(user_id);
CREATE INDEX IF NOT EXISTS idx_objective_mirrors_record_id ON objective_mirrors(record_id);
