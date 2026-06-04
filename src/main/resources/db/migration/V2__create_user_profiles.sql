CREATE TABLE IF NOT EXISTS user_profiles (
    profile_id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID NOT NULL UNIQUE REFERENCES users(user_id) ON DELETE CASCADE,
    user_first_sentence VARCHAR(500),
    self_strength       VARCHAR(200) NOT NULL,
    others_feedback     VARCHAR(200) NOT NULL,
    favorite_thing      VARCHAR(200) NOT NULL,
    ai_first_sentence   TEXT
);
