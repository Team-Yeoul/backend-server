-- 밸런스 게임 경로로 제출하면 한 문장 소개 관련 항목(강점, 남이 보는 나, 좋아하는 것)이 비어 있다
ALTER TABLE user_profiles ALTER COLUMN self_strength DROP NOT NULL;
ALTER TABLE user_profiles ALTER COLUMN others_feedback DROP NOT NULL;
ALTER TABLE user_profiles ALTER COLUMN favorite_thing DROP NOT NULL;
