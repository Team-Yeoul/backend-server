-- 온보딩 첫 코그니(몬스터) 배정
-- first_monster_id: 온보딩 시 배정된 몬스터. 기존 계정은 NULL (테스트 계정 초기화 전제)
ALTER TABLE user_profiles
ADD COLUMN IF NOT EXISTS first_monster_id UUID REFERENCES mirror_monsters(monster_id);

-- first_cogni_features: 이 사용자가 이 코그니로 배정된 근거 문구 목록 (AI 감지 1건마다의 이유). 무작위 배정이면 빈 배열
ALTER TABLE user_profiles
ADD COLUMN IF NOT EXISTS first_cogni_features JSONB;

-- 밸런스 게임 경로로 제출하면 한 문장 소개 관련 항목이 비어 있다
ALTER TABLE user_profiles ALTER COLUMN self_strength DROP NOT NULL;
ALTER TABLE user_profiles ALTER COLUMN others_feedback DROP NOT NULL;
ALTER TABLE user_profiles ALTER COLUMN favorite_thing DROP NOT NULL;
