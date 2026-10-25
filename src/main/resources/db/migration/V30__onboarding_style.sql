-- 상담 말투와 피드백 방식 (온보딩에서 정함). 값은 counseling의 ConversationStyle enum 이름과 같다.
-- 값이 없으면 NULL. 조회하는 쪽이 기본값을 적용한다.
ALTER TABLE user_profiles
ADD COLUMN IF NOT EXISTS speech_level VARCHAR(20);

ALTER TABLE user_profiles
ADD COLUMN IF NOT EXISTS feedback_style VARCHAR(20);
