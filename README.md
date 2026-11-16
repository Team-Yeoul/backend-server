# MetaMe Backend

메타인지 향상 다이어리 앱 **MetaMe**의 Spring Boot REST API 서버.

사용자가 온보딩 질문에 답하면 AI가 "나는 ___한 사람이다" 형태의 자기 인식 문장을 생성하고, 이후 일기/활동을 기록하며 자기 인식의 정확도가 어떻게 변화하는지를 추적한다.

---

## 기술 스택

| 분류 | 기술 |
|---|---|
| 언어 / 런타임 | Java 17 |
| 프레임워크 | Spring Boot 4.0.6, Spring Security 6.x |
| DB | PostgreSQL 18 (AWS RDS) |
| 캐시 | Redis (AWS ElastiCache) |
| ORM | Spring Data JPA + Hibernate 7.2 |
| 마이그레이션 | Flyway |
| 인증 | JWT (JJWT 0.12.6) + BCrypt |
| AI | AWS Bedrock (Claude Sonnet 5) |
| 컨테이너 | Docker + ECR |
| 배포 | CodePipeline → EC2 + ALB |
| 보안 | CloudFront + WAF + TLS 1.3 |
| 모니터링 | CloudWatch Logs + Metrics |
| 빌드 | Gradle 9 |

---

## 아키텍처

**Clean Architecture + Hexagonal Architecture (Ports & Adapters) + DDD**

```
┌─────────────────────────────────────────┐
│   Presentation (Controller, DTO)        │
├─────────────────────────────────────────┤
│   Application (UseCase, Service)        │
├─────────────────────────────────────────┤
│   Domain (Pure Business Logic)          │
├─────────────────────────────────────────┤
│   Infrastructure (Adapter, Repository)  │
└─────────────────────────────────────────┘
```

**핵심 원칙:**
- Domain: 외부 의존성 없는 순수 Java 객체
- Service: Port-out 인터페이스만 의존
- Adapter: JPA Entity ↔ Domain 변환
- AI 클라이언트: `@ConditionalOnProperty`로 `ai.provider` 환경변수에 따라 선택 (Bedrock/Claude/Stub)

---

## 환경 변수

### Database

- `METAME_DB_URL` — PostgreSQL JDBC URL
- `METAME_DB_USERNAME` — DB 유저명
- `METAME_DB_PASSWORD` — DB 비밀번호
- `METAME_REDIS_URL` — Redis URL (TLS)

### Security

- `JWT_SECRET` — JWT 서명 키 (256비트 이상)
- `METAME_ALLOWED_ORIGIN_PATTERNS` — 추가 CORS 허용 오리진 (쉼표 구분). `https://metame.kro.kr`은 항상 포함
- `GOOGLE_CLIENT_IDS` — Google OAuth 클라이언트 ID (쉼표 구분, 웹/iOS/Android). ID Token의 `aud` 검증에 사용. 비어 있으면 Google 로그인은 모두 거부

### AI (Bedrock - 프로덕션)

- `AI_PROVIDER=bedrock`
- `AWS_REGION` — AWS 리전 (기본: ap-northeast-2)
- `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` — AWS 자격증명
- `AWS_BEDROCK_MODEL_ID` — Bedrock 모델 (기본: `global.anthropic.claude-sonnet-5`)

### AI (Claude API - 개발)

- `AI_PROVIDER=claude`
- `CLAUDE_API_KEY` — Anthropic API 키
- `CLAUDE_MODEL` — Claude 모델 (기본: `claude-sonnet-4-20250514`)

### Logging

- `AWS_LOGS_GROUP` — CloudWatch Logs 그룹
- `AWS_LOGS_STREAM` — CloudWatch Logs 스트림

---

## AI Integration

**Bedrock (프로덕션)**
- AWS Bedrock Converse API 사용
- Claude Sonnet 5 모델
- AWS IAM 역할 기반 자격증명 (API 키 불필요)
- 도메인별 AI 클라이언트 (`BedrockDiaryAIClient`, `BedrockReportAIClient` 등)

**Claude API (개발)**
- Anthropic Claude API 직접 호출
- Claude Sonnet 4 모델
- API 키 기반 인증

**Stub (로컬)**
- 더미 응답 반환 (API 키 불필요)

**PII 마스킹**
- Ollama 기반 + 정규식 폴백
- Fail-closed: Ollama 실패 시 정규식으로 마스킹

---

## API 개요

모든 엔드포인트 `/v1` 프리픽스. 응답 JSON은 snake_case.

**공개 (인증 불필요):**
- `POST /v1/auth/signup` — 회원가입
- `POST /v1/auth/login` — 로그인
- `POST /v1/auth/google` — Google ID Token으로 로그인 (미가입이면 자동 회원가입)
- `POST /v1/auth/token/refresh` — Access Token 재발급
- `POST /v1/auth/password-reset` — 비밀번호 재설정 요청
- `POST /v1/auth/password-reset/confirm` — 비밀번호 재설정 확인

**인증 필요 (Bearer JWT):**
- `POST /v1/auth/logout` — 로그아웃
- `GET /v1/users/me/profile` — 내 프로필
- `POST /v1/onboarding` — 온보딩 제출
- `GET /v1/daily-records` — 일기 조회
- `POST /v1/counseling-sessions` — 상담 세션 생성
- `POST /v1/counseling-sessions/{id}/messages` — 메시지 전송

---

## 프론트 연동 계약

- 리포트 생성/목록의 `report_type`은 `WEEKLY | MONTHLY | LIFETIME`이다. 목록의 `start_date`, `end_date`는 생성일 기준이며 유형 필터와 함께 적용된다.
- 리포트 `content`의 현재 구조는 `sources/Metame_api명세서.json`의 `Report.content`를 따른다. `generated_by=stub-report-ai`는 AI 호출 실패 시의 대체 콘텐츠 또는 stub 모드 결과이다.
- 상담 메시지 POST의 JSON은 `branch_id`, `role`, `content`를 받는다. `branchId`도 호환되며 GET의 쿼리는 `branchId`이다. POST/GET 응답은 활성 본문 `content`를 포함한다.
- 상담은 `/v1/counseling-sessions`가 정식 API다. `role=USER` 메시지를 보내면(`generate_reply` 기본 true) 브랜치 최근 20개 대화로 AI 답변을 생성해 ASSISTANT 메시지로 저장하고 `assistant_message`로 함께 반환한다. AI 실패 시 USER 메시지는 저장된 채 `reply_status=FAILED`가 오며 `POST .../messages/reply`로 재시도한다. 세션 소유권과 브랜치 소속을 검사한다. `/v1/ai-counseling/*`는 미구현이며 폐기 예정이다.
- 온보딩 AI 첫 문장 생성이 실패해도 온보딩은 대체 문장으로 저장된다(실패는 ERROR 로그로 남음). 기동 시 `AI provider configured` 로그로 provider와 API 키 주입 여부를 확인할 수 있다.
- 영역별 편차 누적 조회는 `from`/`to`(양끝 포함, 기본 최근 90일, 최대 365일), `page`(0이 가장 최근), `size`(기본 50, 최대 200)를 받는다. 누적 평균과 패턴은 기간 안에서 계산한다.
- 리포트 `insight_source`는 `AI` 또는 `FALLBACK`이다. AI 실패 시 200으로 결정적 대체 문구를 주며, 편차는 항상 정확하다.
- 인증 실패는 사유별 `code`로 응답한다: `UNAUTHORIZED`(토큰 없음), `AUTH_ACCESS_TOKEN_EXPIRED`, `AUTH_ACCESS_TOKEN_INVALID`, `AUTH_TOKEN_TYPE_MISMATCH`(리프레시 토큰 사용), `AUTH_TOKEN_REVOKED`(로그아웃 토큰), `AUTH_STORE_UNAVAILABLE`(Redis 장애, 500, fail-closed). 모두 `resolution`에 조치 방법을 담는다. 공개 API는 잘못된 토큰이 있어도 막히지 않는다.
- 영역별 조회의 기간·날짜는 KST 기준이다. 생성 시각(`created_at`)도 KST 로컬 시각으로 응답한다.
- 메타인지 트리거는 `POST /v1/metacog-triggers`(사전 예측, 상태 `PREDICTED`), `PATCH /v1/metacog-triggers/{trigger_id}/result`(실제 결과, 상태 `COMPLETED`, 이미 완료되면 409), `GET /v1/metacog-triggers/{trigger_id}/report`(편차와 인사이트), `GET /v1/metacog-triggers/deviations?domain=`(영역별 누적 편차와 패턴)이다. 편차는 실제 − 예측 기준이며, 시간은 예측 대비 상대 오차(%)다. 패턴은 최근 5회 중 같은 방향 편차가 3회 이상일 때 감지한다. 다른 사용자의 트리거는 404를 반환한다.
- 회원가입/계정 수정에서 `username`(닉네임)을 받는다. 출석(`/v1/users/me/attendance`), 다이어리 임시저장(`/v1/daily-records/draft`), 친구 평가(`/v1/users/me/peer-feedback`, 비로그인 `/v1/peer-feedback/{token}`)는 명세 참고.

## 보안 & 인증

- **JWT**: Access Token 1시간, Refresh Token 7일
- **로그아웃**: RT 삭제 + AT 블랙리스트
- **CORS**: 전체 API(`/**`)에 공통 적용. `https://metame.kro.kr`은 항상 허용하고 `METAME_ALLOWED_ORIGIN_PATTERNS`로 추가 오리진을 설정한다. 기존 localhost/Amplify 목록을 유지한 채 재배포하면 운영 도메인이 함께 허용된다. `https://www.metame.kro.kr`도 사용하는 경우 환경변수에 추가한다. 오리진에는 경로나 끝의 `/`를 넣지 않는다.
- **HTTPS**: ALB + CloudFront TLS 1.3 필수
- **WAF**: CloudFront 연결 (SQL Injection, XSS, DDoS 차단)
- **Headers**: X-Content-Type-Options, X-Frame-Options, HSTS, CSP, Referrer-Policy

---

## Redis 키 패턴

| 키 | TTL |
|---|---|
| `RT:{userId}` | 7일 |
| `BL:{accessToken}` | AT 만료 시간 |
| `PR:{email}` | 10분 |

---

## 배포

**파이프라인:** GitHub Push → CodePipeline → CodeBuild (Docker) → ECR → EC2 배포 → ALB → CloudFront + WAF

**Flyway 마이그레이션:**
- 위치: `src/main/resources/db/migration/`
- 자동 실행: Spring Boot 시작 시
- 파일명 패턴: `V{번호}__{설명}.sql`

---

## 개발 규칙

- **브랜치**: `feature/*` 또는 도메인별 → `dev` (PR) → `main` (PR)
- **커밋**: `feat:` / `fix:` / `docs:` / `refactor:` 프리픽스
- **JPA DDL**: `ddl-auto: validate` (프로덕션 안전성)
- **Domain**: 외부 의존성 제거 (순수 Java 객체)
- **에러**: `BusinessException(ErrorCode)` → `GlobalExceptionHandler`
- **AI 프로바이더**: `ai.provider` 환경변수로 선택 (Bedrock/Claude/Stub)
