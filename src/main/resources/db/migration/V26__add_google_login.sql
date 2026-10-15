-- Google 소셜 로그인 지원
-- google_sub: Google 계정의 고유 식별자(ID Token의 sub). 탈퇴 시 애플리케이션에서 비워서 재가입을 허용한다.
-- password_hash: 소셜 전용 계정은 비밀번호가 없으므로 NULL 허용
ALTER TABLE users
ADD COLUMN IF NOT EXISTS google_sub VARCHAR(255) UNIQUE;

ALTER TABLE users
ALTER COLUMN password_hash DROP NOT NULL;
