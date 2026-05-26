# MetaMe Backend

메타인지 향상 다이어리 앱 **MetaMe**의 Spring Boot REST API 서버.

사용자가 온보딩 질문에 답하면 AI가 "나는 ___한 사람이다" 형태의 자기 인식 문장을 생성하고, 이후 일기/활동을 기록하며 자기 인식의 정확도가 어떻게 변화하는지를 추적한다.

---

## 목차

- [핵심 개념](#핵심-개념)
- [기술 스택](#기술-스택)
- [아키텍처](#아키텍처)
- [프로젝트 구조](#프로젝트-구조)
- [빠른 시작](#빠른-시작)
- [환경 변수](#환경-변수)
- [AI 프로바이더 설정](#ai-프로바이더-설정)
- [API 개요](#api-개요)
- [보안 & 인증](#보안--인증)
- [Redis 키 패턴](#redis-키-패턴)
- [도메인 모델](#도메인-모델)
- [개발 규칙](#개발-규칙)

---

## 핵심 개념

MetaMe는 3가지 "거울"을 통해 자기 인식을 돕는다.

| 거울 타입 | 설명 |
|---|---|
| `SELF` | 내가 나를 어떻게 보는가 |
| `AI` | AI가 나를 어떻게 분석하는가 |
| `OTHERS` | 타인이 나를 어떻게 보는가 |

**정확도(Accuracy)**: 자기 인식이 실제와 얼마나 일치하는지를 0~100%로 추적. 온보딩 시 12%에서 시작하며, 일기 기록 등 활동에 따라 갱신된다. 80% 달성 시 별명(Nickname) 언락.

**계획된 도메인** (일부는 미구현):
- `user` — 인증, 온보딩, 닉네임, 정확도 로그 **(구현 완료)**
- `diary` — 데일리 기록, 꼬리 질문, 메타인지 트리거
- `objective` — 객관화 미러, 미러 몬스터
- `dictionary` — 몬스터 도감
- `report` — 주간/월간 리포트, 퀘스트
- `crisis` — 위기 로그

---

## 기술 스택

| 분류 | 기술 |
|---|---|
| 언어 / 런타임 | Java 17 |
| 프레임워크 | Spring Boot 4.0.6 |
| DB | PostgreSQL (Supabase 호스팅) |
| 캐시 / 토큰 저장 | Redis (Upstash TLS) |
| ORM | Spring Data JPA + Hibernate |
| 인증 | JWT (JJWT 0.12.6) + BCrypt |
| 비동기 HTTP | Spring WebFlux (`WebClient`) |
| AI | Anthropic Claude API / OpenAI API / Stub |
| 빌드 | Gradle 9 |
| 모니터링 | Spring Actuator + Micrometer Prometheus |

---

## 아키텍처

**Hexagonal Architecture (Ports & Adapters) + DDD** 를 도메인 단위로 적용.

```
Controller (표현 계층)
    ↓ calls
UseCase Interface (port/in)
    ↓ implemented by
Service (응용 계층)
    ↓ calls
RepositoryPort / AIGenerationPort (port/out)  ←  Domain Model (순수 비즈니스 로직)
    ↓ implemented by
JPA Repository / AI Client (인프라 계층)
```

**핵심 규칙**:
- `domain/` 패키지는 외부 의존성(JPA, Spring 등) 없는 순수 Java 객체
- Service는 `port/out` 인터페이스만 의존, JPA Entity 직접 참조 금지 (현재 일부 미준수 — 개선 중)
- AI 클라이언트는 `@ConditionalOnProperty`로 `AI_PROVIDER` 환경변수에 따라 런타임에 선택

---

## 프로젝트 구조

```
src/main/java/com/example/metame_backend/
├── MetaMeBackendApplication.java
│
├── global/                          # 프로젝트 전역 공통
│   ├── config/
│   │   ├── SecurityConfig.java      # CORS, JWT 필터, 공개/보호 엔드포인트 설정
│   │   └── JpaConfig.java
│   ├── security/
│   │   ├── JwtProvider.java         # JWT 생성/검증/파싱
│   │   ├── AuthorizationFilter.java # 요청마다 JWT 검증 → SecurityContext 주입
│   │   ├── CustomUserDetails.java   # userId(UUID) + role 보관
│   │   └── JwtConstants.java
│   ├── exception/
│   │   ├── ErrorCode.java           # 모든 에러 코드 열거 (HTTP 상태 + 메시지)
│   │   ├── BusinessException.java   # 도메인 예외 (ErrorCode 기반)
│   │   └── GlobalExceptionHandler.java
│   └── dto/
│       ├── ErrorResponse.java
│       ├── MessageResponse.java     # { "message": "success" } 공통 응답
│       └── PageInfo.java
│
└── domain/
    └── user/
        ├── presentation/
        │   ├── controller/
        │   │   ├── AuthController.java       # POST /v1/auth/**
        │   │   ├── UserController.java       # GET/PATCH /v1/users/me
        │   │   ├── OnboardingController.java # POST/GET /v1/users/me/onboarding
        │   │   └── NicknameController.java   # POST/GET /v1/users/{id}/nicknames
        │   └── dto/
        │       ├── request/   # SignUpRequest, LoginRequest, OnboardingRequest 등
        │       └── response/  # AuthResponse, OnboardingResultResponse 등
        │
        ├── application/
        │   ├── port/
        │   │   ├── in/   # AuthUseCase, OnboardingUseCase, NicknameUseCase, UserUseCase
        │   │   └── out/  # UserRepositoryPort, AIGenerationPort, AccuracyLogRepositoryPort 등
        │   └── service/
        │       ├── AuthService.java        # 회원가입/로그인/토큰/비밀번호 재설정
        │       ├── OnboardingService.java  # 온보딩 제출 → AI 문장 생성 → 정확도 초기화
        │       ├── NicknameService.java    # 3거울 별명 CRUD
        │       └── UserService.java        # 프로필 조회/수정, 탈퇴
        │
        ├── domain/
        │   ├── User.java           # isAdult(), isAdmin(), isPremiumOrHigher()
        │   ├── UserProfile.java    # hasDivergence(), isOnboardingComplete()
        │   ├── AccuracyLog.java    # meetsThreshold(), canUnlockNickname(), hasPositiveGrowth()
        │   ├── Nickname.java       # isAiGenerated(), isSelfAssigned(), isFromOthers()
        │   ├── NicknameType.java   # SELF | AI | OTHERS
        │   ├── UserRole.java       # USER | ADMIN
        │   ├── SubscriptionTier.java # FREE | PREMIUM | SUPER
        │   └── ScoreBasis.java     # 정확도 점수 산출 근거 열거
        │
        └── infrastructure/
            ├── entity/             # JPA 엔티티 (UserEntity, UserProfileEntity 등)
            ├── repository/         # JpaUserRepository 등 (Spring Data JPA)
            └── ai_client/
                ├── StubAIGenerationClient.java   # 개발용 더미 (기본값)
                ├── ClaudeAIGenerationClient.java # Anthropic Claude API
                └── OpenAIGenerationClient.java   # OpenAI GPT API
```

---

## 빠른 시작

```bash
# 1. 저장소 클론
git clone <repo-url>
cd MetaMe_Backend

# 2. 환경 변수 파일 생성 (.env 섹션 참고)
cp .env.example .env

# 3. 실행 (Gradle Wrapper 사용)
./gradlew bootRun
```

- 기본 포트: `8080` (`SERVER_PORT` 환경변수로 변경 가능)
- 개발 시 `AI_PROVIDER=stub`으로 두면 AI API 키 없이 실행 가능
- DB는 Supabase PostgreSQL, 캐시는 Upstash Redis에 연결 (`.env` 설정 필요)

---

## 환경 변수

`.env` 파일에 설정. `application.yml`이 `optional:file:.env[.properties]`로 자동 로드.

| 변수명 | 필수 | 설명 |
|---|---|---|
| `METAME_DB_URL` | O | PostgreSQL JDBC URL (Supabase pooler) |
| `METAME_DB_USERNAME` | O | DB 유저명 |
| `METAME_DB_PASSWORD` | O | DB 비밀번호 |
| `METAME_REDIS_URL` | O | Redis URL (TLS: `rediss://`) |
| `JWT_SECRET` | O | JWT 서명 키 (256비트 이상 권장) |
| `AI_PROVIDER` | - | `stub` (기본) \| `claude` \| `openai` |
| `CLAUDE_API_KEY` | AI_PROVIDER=claude 시 | Anthropic API 키 |
| `CLAUDE_MODEL` | - | 기본값: `claude-sonnet-4-20250514` |
| `OPENAI_API_KEY` | AI_PROVIDER=openai 시 | OpenAI API 키 |
| `OPENAI_MODEL` | - | 기본값: `gpt-4o-mini` |
| `METAME_ALLOWED_ORIGIN_PATTERNS` | - | CORS 허용 오리진 (쉼표 구분, 기본: localhost:3000,5173) |

---

## AI 프로바이더 설정

`AI_PROVIDER` 환경변수 하나로 AI 클라이언트를 교체할 수 있다.

```
AI_PROVIDER=stub    → StubAIGenerationClient (더미 응답, API 키 불필요)
AI_PROVIDER=claude  → ClaudeAIGenerationClient (Anthropic Claude API)
AI_PROVIDER=openai  → OpenAIGenerationClient (OpenAI GPT API)
```

`@ConditionalOnProperty` + `@Primary`로 구현. 새 프로바이더 추가 시 `AIGenerationPort`를 구현하고 `@ConditionalOnProperty(name = "ai.provider", havingValue = "xxx")`를 붙이면 된다.

---

## API 개요

모든 엔드포인트는 `/v1` 프리픽스. 응답 JSON은 snake_case (`jackson.property-naming-strategy: SNAKE_CASE`).

### 공개 엔드포인트 (인증 불필요)

| Method | Path | 설명 |
|---|---|---|
| `POST` | `/v1/auth/signup` | 회원가입 → accessToken + refreshToken 반환 |
| `POST` | `/v1/auth/login` | 로그인 |
| `POST` | `/v1/auth/token/refresh` | Access Token 재발급 |
| `POST` | `/v1/auth/password-reset` | 비밀번호 재설정 요청 (이메일 발송 미구현, 토큰 로그 출력) |
| `POST` | `/v1/auth/password-reset/confirm` | 비밀번호 재설정 확인 |

### 인증 필요 엔드포인트 (Bearer JWT)

| Method | Path | 설명 |
|---|---|---|
| `POST` | `/v1/auth/logout` | 로그아웃 (RT 삭제 + AT 블랙리스트) |
| `DELETE` | `/v1/auth/me` | 회원 탈퇴 |
| `GET` | `/v1/users/me` | 내 계정 정보 조회 |
| `PATCH` | `/v1/users/me` | 계정 정보 수정 |
| `POST` | `/v1/users/me/onboarding` | 온보딩 제출 (한 번만 가능) |
| `GET` | `/v1/users/me/onboarding` | 온보딩 결과 조회 |
| `POST` | `/v1/users/{userId}/nicknames` | 별명 생성 (SELF 또는 OTHERS 타입만) |
| `GET` | `/v1/users/{userId}/nicknames` | 별명 목록 조회 (타입 필터 + 페이징) |

### 어드민 전용

| Path | 설명 |
|---|---|
| `/v1/admin/**` | `ROLE_ADMIN`만 접근 가능 |

---

## 보안 & 인증

- **JWT Access Token**: 유효기간 1시간. 요청 헤더 `Authorization: Bearer <token>`
- **JWT Refresh Token**: 유효기간 7일. Redis에 `RT:{userId}` 키로 저장
- **로그아웃**: Redis에서 RT 삭제 + AT를 `BL:{token}` 키로 블랙리스트 등록
- **비밀번호 재설정**: UUID 토큰 생성 → `PR:{token}` 키로 Redis에 15분 보관
- **만 14세 미만**: 회원가입 시 `User.isAdult()` 검증 (개인정보보호법 제22조)
- **CORS**: `METAME_ALLOWED_ORIGIN_PATTERNS` 환경변수로 제어

---

## Redis 키 패턴

| 키 | 값 | TTL |
|---|---|---|
| `RT:{userId}` | refreshToken 문자열 | 7일 |
| `BL:{accessToken}` | `"logout"` | AT 잔여 만료 시간 |
| `PR:{resetToken}` | userId 문자열 | 15분 |

---

## 도메인 모델

### User
- `userId` (UUID PK), `email`, `passwordHash`, `role`, `birthDate`, `subscriptionTier`
- `SubscriptionTier`: `FREE` | `PREMIUM` | `SUPER`

### UserProfile (온보딩 데이터)
- `selfStrength` — 내가 생각하는 내 장점
- `othersFeedback` — 남한테 자주 듣는 말
- `favoriteThing` — 내가 좋아한다고 생각하는 것
- `userFirstSentence` — 사용자가 직접 쓴 첫 문장
- `aiFirstSentence` — AI가 위 3가지를 분석해 생성한 문장

### AccuracyLog (정확도 시계열)
- `accuracyPercent` — 현재 정확도 스냅샷 (0~100)
- `xpDelta` — 이번 기록으로 인한 XP 증감
- `maeDelta` — MAE(Mean Absolute Error) 편차 감소량
- `scoreBasis` — 점수 산출 근거 (`RECORD_DEPTH` 등)

### Nickname (3거울 별명)
- `nicknameType`: `SELF` | `AI` | `OTHERS`
- `nickname` — 별명 텍스트
- `reason` — 별명 이유
- `createdBy` — 작성자 UUID (AI 생성 시 null)

---

## 개발 규칙

- **브랜치 전략**: `feature/*` → `dev` (PR) → `main` (PR)
- **JPA DDL**: `ddl-auto: update` — 운영 전 `validate` 또는 Flyway 전환 필요
- **이메일 발송**: `requestPasswordReset()`은 현재 토큰을 로그로만 출력 (TODO: 실제 메일 연동)
- **JSON**: 전체 응답 snake_case, null 필드 미포함 (`non_null`)
- **에러**: 모든 비즈니스 예외는 `BusinessException(ErrorCode)` 던지기 → `GlobalExceptionHandler`가 처리
