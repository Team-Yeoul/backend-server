# MetaMe Backend

메타인지 향상 다이어리 앱 **MetaMe**의 Spring Boot REST API 서버.

사용자가 온보딩 질문에 답하면 AI가 "나는 ___한 사람이다" 형태의 자기 인식 문장을 생성하고, 이후 일기/활동을 기록하며 자기 인식의 정확도가 어떻게 변화하는지를 추적한다.

---

## 목차

- [핵심 개념](#핵심-개념)
- [기술 스택](#기술-스택)
- [아키텍처](#아키텍처)
- [프로젝트 구조](#프로젝트-구조)
- [환경 변수](#환경-변수)
- [AI Integration](#ai-integration)
- [API 개요](#api-개요)
- [보안 & 인증](#보안--인증)
- [Redis 키 패턴](#redis-키-패턴)
- [도메인 모델](#도메인-모델)
- [배포](#배포)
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

**계획된 도메인**:
- `user` — 인증, 온보딩, 닉네임, 정확도 로그 **(구현 완료)**
- `diary` — 데일리 기록, 꼬리 질문, 메타인지 트리거, 메타인지 베팅 **(구현 완료)**
- `objective` — 객관화 미러, 미러 몬스터 **(구현 완료)**
- `dictionary` — 몬스터 도감 **(구현 완료)**
- `counseling` — AI 상담 세션, 메시지 관리 **(구현 완료)**
- `report` — 주간/월간 리포트, 퀘스트
- `crisis` — 위기 로그

---

## 기술 스택

| 분류 | 기술 |
|---|---|
| 언어 / 런타임 | Java 17 |
| 프레임워크 | Spring Boot 4.0.6, Spring Security 6.x |
| DB | PostgreSQL 18 (AWS RDS) |
| 캐시 / 토큰 저장 | Redis (AWS ElastiCache) |
| ORM | Spring Data JPA + Hibernate 7.2 |
| 마이그레이션 | Flyway |
| 인증 | JWT (JJWT 0.12.6) + BCrypt |
| 비동기 HTTP | Spring WebFlux (`WebClient`) |
| AI | AWS Bedrock (Claude 5) / Anthropic API / OpenAI / Stub |
| 컨테이너 | Docker + ECR (AWS) |
| 배포 | CodePipeline + CodeBuild → EC2 + ALB |
| 보안 | AWS WAF + CloudFront + TLS 1.3 |
| 모니터링 | Spring Actuator + CloudWatch Logs + CloudWatch Metrics |
| 빌드 | Gradle 9 |

---

## 아키텍처

**Clean Architecture + Hexagonal Architecture (Ports & Adapters) + DDD** 를 도메인 단위로 적용.

### 계층 구조

```
┌─────────────────────────────────────────┐
│   Presentation Layer                    │
│   (Controller, DTO, Request/Response)   │
├─────────────────────────────────────────┤
│   Application Layer                     │
│   (UseCase/Port-in, Service)            │
│   ← Domain Model (순수 비즈니스 로직)      │
├─────────────────────────────────────────┤
│   Infrastructure Layer                  │
│   (Repository Adapter, JPA Entity,      │
│    AI Client, External API)             │
└─────────────────────────────────────────┘
```

### Port-Adapter Pattern

```
Service (implements UseCase)
    ↓ depends on
Port-out Interface (RepositoryPort, AIPort)
    ↓ implemented by
Adapter (RepositoryAdapter, AIClient)
    ↓ uses
JPA Repository / External API
    ↓ queries
Database / LLM API
```

### 핵심 원칙

1. **Pure Domain** (`domain/` 패키지)
   - 외부 의존성(JPA, Spring, 프레임워크) 없는 순수 Java 객체
   - Business logic만 포함
   - 변경 영향도 최소

2. **Dependency Inversion** (DIP)
   - Service는 Port-out 인터페이스만 의존
   - JPA Entity, Repository 직접 참조 금지
   - Entity ↔ Domain 변환은 Adapter가 담당

3. **Runtime Configuration**
   - AI 클라이언트: `@ConditionalOnProperty`로 `ai.provider` 환경변수에 따라 선택
   - Bedrock (프로덕션), Claude API (개발), Stub (로컬)

4. **Transaction & Persistence**
   - Service 계층에 `@Transactional` 적용
   - Adapter가 JPA Entity ↔ Domain 변환
   - Repository는 Entity 수준에서만 동작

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
    ├── user/
    │   ├── presentation/controller/   # AuthController, UserController, OnboardingController, NicknameController
    │   ├── application/
    │   │   ├── port/in/               # AuthUseCase, OnboardingUseCase, NicknameUseCase, UserUseCase
    │   │   ├── port/out/              # UserRepositoryPort, AIGenerationPort 등
    │   │   └── service/               # AuthService, OnboardingService, NicknameService, UserService
    │   ├── domain/                    # User, UserProfile, AccuracyLog, Nickname 등
    │   └── infrastructure/
    │       ├── entity/                # UserEntity, UserProfileEntity 등
    │       ├── repository/            # JpaUserRepository 등
    │       └── ai_client/             # StubAIGenerationClient, ClaudeAIGenerationClient, OpenAIGenerationClient
    │
    └── diary/                         # 데일리 기록, 메타인지 트리거, 베팅 (구현 완료)
        ├── presentation/
        │   ├── controller/
        │   │   ├── DailyRecordController.java    # POST/GET/PATCH/DELETE /v1/daily-records
        │   │   ├── DailyQuestionController.java  # GET /v1/daily-questions/today, tail-questions
        │   │   ├── MetacogTriggerController.java # POST/PATCH/GET /v1/metacog-triggers
        │   │   └── MetacogBettingController.java # POST/PATCH /v1/metacog-bettings
        │   └── dto/
        │       ├── request/    # CreateDailyRecordRequest, CreateMetacogTriggerRequest 등
        │       ├── response/   # DailyRecordDetailResponse, MetacogTriggerDetailResponse 등
        │       └── base/       # DailyRecordDto, DailyQuestionDto, MetacogTriggerDto 등
        │
        ├── application/
        │   ├── port/
        │   │   ├── in/   # DailyRecordUseCase, DailyQuestionUseCase, MetacogTriggerUseCase, MetacogBettingUseCase
        │   │   └── out/  # DailyRecordRepositoryPort, DiaryAIPort 등
        │   └── service/
        │       ├── DailyRecordService.java    # 기록 생성/조회/수정/삭제, AI 질문 생성
        │       ├── DailyQuestionService.java  # 오늘의 질문 미리보기, 꼬리 질문 생성/답변
        │       ├── MetacogTriggerService.java # 트리거 생성/결과 입력/리포트 + AI 인사이트
        │       └── MetacogBettingService.java # 베팅 생성/결과 정산
        │
        ├── domain/
        │   ├── DailyRecord.java, DailyQuestion.java, TailQuestion.java
        │   ├── MetacogTrigger.java  # hasActualResult(), getAverageMae()
        │   ├── MetacogBetting.java  # isSuccess(), calculateRewardCoin()
        │   ├── QuestionType.java    # TIME_CONTEXT | GROWTH_CONTEXT | DISCOVERY_CONTEXT
        │   ├── MetacogDomain.java   # STUDY | WORK | HOBBY | RELATION
        │   └── AnswerType.java      # TEXT | TAG
        │
        └── infrastructure/
            ├── entity/        # DailyRecordEntity, DailyQuestionEntity, MetacogTriggerEntity 등
            ├── repository/    # JpaDailyRecordRepository 등
            └── ai_client/
                ├── StubDiaryAIClient.java   # 개발용 더미 (기본값, ai.provider=stub)
                └── ClaudeDiaryAIClient.java # Anthropic Claude API (ai.provider=claude)
```

---

## 환경 변수

`.env` 파일에 설정. `application.yml`이 `optional:file:.env[.properties]`로 자동 로드.

### Database & Cache

| 변수명 | 필수 | 설명 |
|---|---|---|
| `METAME_DB_URL` | O | PostgreSQL JDBC URL (RDS pooler) |
| `METAME_DB_USERNAME` | O | DB 유저명 |
| `METAME_DB_PASSWORD` | O | DB 비밀번호 |
| `METAME_REDIS_URL` | O | Redis URL (TLS: `rediss://`) |

### JWT & Security

| 변수명 | 필수 | 설명 |
|---|---|---|
| `JWT_SECRET` | O | JWT 서명 키 (256비트 이상) |
| `METAME_ALLOWED_ORIGIN_PATTERNS` | - | CORS 허용 오리진 (쉼표 구분, 기본: localhost:3000,5173) |

### AI Provider

| 변수명 | 필수 | 설명 |
|---|---|---|
| `AI_PROVIDER` | - | `bedrock` (프로덕션) \| `claude` (개발) \| `openai` \| `stub` (로컬) |
| `AWS_REGION` | AI_PROVIDER=bedrock | AWS 리전 (기본: ap-northeast-2) |
| `AWS_ACCESS_KEY_ID` | AI_PROVIDER=bedrock | AWS IAM 액세스 키 |
| `AWS_SECRET_ACCESS_KEY` | AI_PROVIDER=bedrock | AWS IAM 시크릿 키 |
| `BEDROCK_MODEL_ID` | - | Bedrock 모델 (기본: claude-5-sonnet) |
| `CLAUDE_API_KEY` | AI_PROVIDER=claude | Anthropic Claude API 키 |
| `CLAUDE_MODEL` | - | Claude 모델 (기본: claude-opus-5) |
| `OPENAI_API_KEY` | AI_PROVIDER=openai | OpenAI API 키 |
| `OPENAI_MODEL` | - | OpenAI 모델 (기본: gpt-4o-mini) |

### Logging & Monitoring

| 변수명 | 필수 | 설명 |
|---|---|---|
| `AWS_LOGS_GROUP` | - | CloudWatch Logs 그룹 (기본: /metame-backend/app) |
| `AWS_LOGS_STREAM` | - | CloudWatch Logs 스트림 (기본: metame-backend) |

---

## AI Integration

### 프로바이더 선택

`ai.provider` 환경변수로 런타임에 AI 클라이언트 자동 선택:

| Provider | 환경변수 | 설명 | 용도 |
|---|---|---|---|
| **Bedrock** | `bedrock` | AWS Bedrock Claude 5 (프로덕션) | 프로덕션 기본값 |
| **Claude API** | `claude` | Anthropic Claude API | 개발/테스트 |
| **OpenAI** | `openai` | OpenAI GPT API | 대안 (비활성) |
| **Stub** | `stub` | 더미 응답 (로컬용) | 로컬 개발 |

### 구현 구조

**Port 정의** (`application/port/out/`):
```java
public interface AIGenerationPort {
    String generateText(String prompt, String context) throws AIException;
    // 온보딩, 일기, 상담 등 도메인마다 별도 Port 존재
}
```

**클라이언트 구현** (`infrastructure/ai_client/`):
```java
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockAIClient implements AIGenerationPort {
    private final BedrockRuntimeClient bedrockClient;
    
    @Override
    public String generateText(String prompt, String context) {
        // AWS Bedrock Claude 5 호출
        InvokeModelRequest request = ...
        return bedrockClient.invokeModel(request).body().asUtf8String();
    }
}
```

**Service에서 사용**:
```java
@Service
@Transactional
public class OnboardingService implements OnboardingUseCase {
    private final AIGenerationPort aiClient;  // Port만 의존
    
    public UserProfile generateProfile(String selfStrength, ...) {
        String prompt = buildPrompt(selfStrength, ...);
        String aiSentence = aiClient.generateText(prompt, "onboarding");
        return UserProfile.of(selfStrength, ..., aiSentence);
    }
}
```

### Bedrock 설정 (프로덕션)

**필요한 AWS 권한:**
```json
{
    "Version": "2012-10-17",
    "Statement": [
        {
            "Effect": "Allow",
            "Action": [
                "bedrock:InvokeModel",
                "bedrock:InvokeModelWithResponseStream"
            ],
            "Resource": "arn:aws:bedrock:ap-northeast-2::foundation-model/anthropic.claude-*"
        }
    ]
}
```

**환경 변수:**
```
AI_PROVIDER=bedrock
AWS_REGION=ap-northeast-2
AWS_ACCESS_KEY_ID=...
AWS_SECRET_ACCESS_KEY=...
BEDROCK_MODEL_ID=anthropic.claude-opus-5-sonnet-20250514
```

**모델별 특성:**
- Claude Opus: 가장 강력 (느림, 비쌈)
- Claude Sonnet: 균형잡힘 (기본값)
- Claude Haiku: 빠름 (약함, 저비용)

### Claude API 설정 (개발)

**환경 변수:**
```
AI_PROVIDER=claude
CLAUDE_API_KEY=sk-...
CLAUDE_MODEL=claude-opus-5
```

**Rate Limiting:**
- 프로덕션: RPM 10,000
- 개발: RPM 50

### 에러 처리

**Fail-Closed 정책:**
```java
try {
    String response = aiClient.generateText(prompt, context);
} catch (AIException e) {
    // AI 호출 실패 → 기본 템플릿 사용 또는 작업 스킵
    log.error("AI generation failed, using fallback", e);
    return Fallback.getTemplate(context);
}
```

**PII 마스킹:**
- 정규식 + Ollama 기반 masking
- Ollama 실패 시 정규식만 사용 (fail-close)

### 도메인별 AI 사용

| 도메인 | Port | 사용처 | 모델 |
|---|---|---|---|
| **user** | `AIGenerationPort` | 온보딩 AI 문장 생성 | Sonnet |
| **diary** | `DiaryAIPort` | 일일 질문, 꼬리 질문, 인사이트 | Sonnet |
| **counseling** | `CounselingAIPort` | 상담 응답 생성 (향후) | Opus |

---

## API 개요

모든 엔드포인트는 `/v1` 프리픽스. 응답 JSON은 snake_case (`jackson.property-naming-strategy: SNAKE_CASE`).

### 공개 엔드포인트 (인증 불필요)

| Method | Path | 설명 |
|---|---|---|
| `POST` | `/v1/auth/signup` | 회원가입 → accessToken + refreshToken 반환 |
| `POST` | `/v1/auth/login` | 로그인 |
| `POST` | `/v1/auth/token/refresh` | Access Token 재발급 (`Authorization: Bearer <refresh_token>` 헤더로 전달) |
| `POST` | `/v1/auth/password-reset` | 비밀번호 재설정 요청 — 이메일로 6자리 OTP 발송 (10분 유효) |
| `POST` | `/v1/auth/password-reset/confirm` | 비밀번호 재설정 확인 — `email + code + newPassword` |

### 인증 필요 엔드포인트 (Bearer JWT)

| Method | Path | 설명 |
|---|---|---|
| `POST` | `/v1/auth/logout` | 로그아웃 (RT 삭제 + AT 블랙리스트) |
| `DELETE` | `/v1/auth/me` | 회원 탈퇴 |
| `GET` | `/v1/users/me/profile` | 내 프로필 조회 |
| `GET` | `/v1/users/me/account` | 내 계정 정보 조회 |
| `PATCH` | `/v1/users/me/account` | 계정 정보 수정 |
| `POST` | `/v1/onboarding` | 온보딩 제출 (한 번만 가능) |
| `GET` | `/v1/onboarding/result` | 온보딩 결과 조회 |
| `POST` | `/v1/users/{userId}/nicknames` | 별명 생성 (SELF 또는 OTHERS 타입만) |
| `GET` | `/v1/users/{userId}/nicknames` | 별명 목록 조회 (타입 필터 + 페이징) |
| `GET` | `/v1/daily-questions/today` | 오늘의 AI 질문 조회 |
| `POST` | `/v1/daily-questions/{questionId}/tail-questions` | 꼬리 질문 생성 |
| `PATCH` | `/v1/daily-questions/{questionId}/tail-questions/{tailId}` | 꼬리 질문 답변 제출 |
| `POST` | `/v1/daily-records` | 오늘의 데일리 기록 생성 (하루 1건) |
| `GET` | `/v1/daily-records` | 데일리 기록 목록 조회 (페이징, `start_date`/`end_date` 필터 지원) |
| `GET` | `/v1/daily-records/{recordId}` | 데일리 기록 상세 조회 |
| `PATCH` | `/v1/daily-records/{recordId}` | 데일리 기록 수정 |
| `DELETE` | `/v1/daily-records/{recordId}` | 데일리 기록 삭제 |
| `POST` | `/v1/metacog-triggers` | 메타인지 트리거 생성 (사전 예측 입력) |
| `PATCH` | `/v1/metacog-triggers/{triggerId}/result` | 메타인지 트리거 결과 입력 (MAE 산출) |
| `GET` | `/v1/metacog-triggers/{triggerId}/report` | 메타인지 트리거 리포트 + AI 인사이트 조회 |
| `POST` | `/v1/metacog-bettings` | 메타인지 베팅 생성 |
| `PATCH` | `/v1/metacog-bettings/{bettingId}/result` | 메타인지 베팅 결과 정산 |
| `POST` | `/v1/counseling-sessions` | AI 상담 세션 생성 |
| `GET` | `/v1/counseling-sessions` | 사용자 세션 목록 조회 |
| `GET` | `/v1/counseling-sessions/{sessionId}` | 세션 상세 조회 |
| `POST` | `/v1/counseling-sessions/{sessionId}/messages` | 메시지 전송 |
| `GET` | `/v1/counseling-sessions/{sessionId}/messages` | 메시지 목록 조회 |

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
| `PR:{email}` | 6자리 OTP 문자열 | 10분 |

---

## 도메인 모델

### User Domain

#### User
- `userId` (UUID PK), `email`, `passwordHash`, `role`, `birthDate`, `subscriptionTier`
- `SubscriptionTier`: `FREE` | `PREMIUM` | `SUPER`

#### UserProfile (온보딩 결과)
- `userProfileId` (UUID PK), `userId`
- `selfStrength` — 내가 생각하는 내 장점
- `othersFeedback` — 남한테 자주 듣는 말
- `favoriteThing` — 내가 좋아한다고 생각하는 것
- `userFirstSentence` — 사용자가 직접 쓴 첫 문장
- `aiFirstSentence` — AI가 위 3가지를 분석해 생성한 문장

#### AccuracyLog (정확도 시계열)
- `logId` (UUID PK), `userId`
- `accuracyPercent` — 현재 정확도 (0~100)
- `xpDelta` — 이번 기록으로 인한 XP 증감
- `maeDelta` — MAE 편차 감소량
- `scoreBasis` — 점수 산출 근거 (`RECORD_DEPTH`, `TRIGGER_MAE` 등)
- `createdAt` — 기록 시점

#### Nickname (3거울 별명)
- `nicknameId` (UUID PK), `userId`
- `nicknameType`: `SELF` | `AI` | `OTHERS`
- `nickname` — 별명 텍스트
- `reason` — 별명 이유
- `createdBy` — 작성자 UUID (AI 생성 시 null)
- `unlockedAt` — 언락 시점 (정확도 80% 달성)

### Diary Domain

#### DailyRecord (데일리 기록)
- `recordId` (UUID PK), `userId`, `recordDate`
- `content` — 기록 내용
- `depthScore` — 1~4 (XP 산출 기준)
- `isMyselfMoment` — 나다움 발견 여부
- `myselfMomentDesc` — 나다움 설명
- **제약**: 사용자당 날짜당 1건 (UNIQUE)

#### DailyQuestion (오늘의 질문)
- `questionId` (UUID PK), `userId`, `questionDate`
- `questionType`: `TIME_CONTEXT` | `GROWTH_CONTEXT` | `DISCOVERY_CONTEXT`
- `answerType`: `TEXT` | `TAG`
- `questionText` — AI가 생성한 질문
- `answerText` — 사용자 답변 (optional)

#### TailQuestion (꼬리 질문)
- `tailQuestionId` (UUID PK), `parentQuestionId`
- `tailQuestionText` — AI가 생성한 꼬리 질문
- `userAnswer` — 사용자 답변 (optional)

#### MetacogTrigger (메타인지 트리거)
- `triggerId` (UUID PK), `userId`, `domain`: `STUDY` | `WORK` | `HOBBY` | `RELATION`
- **사전 예측**: `predictedScore`, `predictedTimeMin`, `predictedSatisfaction`
- **사후 실제**: `actualScore`, `actualTimeMin`, `actualSatisfaction`
- **MAE**: `maeScore`, `maeTime`, `maeSatisfaction` (결과 입력 시 자동 계산)
- `reportText` — AI 인사이트 + 조언

#### MetacogBetting (메타인지 베팅)
- `bettingId` (UUID PK), `triggerId`, `userId`
- `bettingCoin` — 베팅 코인 (1~100,000)
- `predictedResult` — 사전 예측 (성공/실패)
- `actualResult` — 실제 결과
- `errorMargin` — 오차율 (%)
- `isBankrupt` — 오차 10% 초과 시 true
- `rewardCoin` — 정산 코인 (최대 2배)

### Objective Domain

#### ObjectiveMirror (객관화 미러)
- `mirrorId` (UUID PK), `userId`
- `description` — 거울 설명
- `mirrorType`: `SELF` | `AI` | `OTHERS`
- `createdAt`

#### MirrorMonster (거울 몬스터)
- `monsterId` (UUID PK), `mirrorId`
- `monsterName` — 몬스터 이름
- `traits` — 특성 (JSON)
- `successCount` — 성공 횟수
- `failCount` — 실패 횟수

### Dictionary Domain

#### Monster (도감 몬스터)
- `monsterDexId` (UUID PK), `monsterBaseId`
- `name`, `description`, `rarity`: `COMMON` | `RARE` | `EPIC` | `LEGENDARY`
- `baseStats` — 공/방/체 (JSON)
- `evolution` — 진화 정보 (JSON)

#### UserMonster (보유 몬스터)
- `userMonsterId` (UUID PK), `userId`, `monsterDexId`
- `level` — 1~100
- `experience` — 경험치
- `nickname` — 사용자 지정 이름 (optional)
- `isActive` — 활성 상태

### Counseling Domain

#### ChatSession (상담 세션)
- `sessionId` (UUID PK), `userId`, `title`
- `activeBranchId` — 현재 활성 분기 (메인 기본값)
- `createdAt`, `updatedAt`

#### ChatMessage (상담 메시지)
- `messageId` (UUID PK), `sessionId`, `branchId`
- `role`: `USER` | `ASSISTANT`
- `activeRevisionId` — 현재 활성 revision
- `selectedGenerationId` — 선택된 AI 응답 (optional)
- `createdAt`

#### MessageRevision (메시지 버전)
- `revisionId` (UUID PK), `messageId`, `revisionNo`
- `content` — 메시지 내용
- **UNIQUE**: (messageId, revisionNo)

#### MessageGeneration (AI 응답 변형)
- `generationId` (UUID PK), `messageId`, `generationNo`
- `content` — AI 응답 내용
- `isSelected` — 선택 여부 (최대 1개만 true)
- **UNIQUE**: (messageId, generationNo)

#### ChatBranch (상담 분기)
- `branchId` (UUID PK), `sessionId`, `parentBranchId`
- `forkMessageId` — 분기 지점 메시지 ID
- `createdAt`

---

## 배포

### 배포 아키텍처

```
GitHub Push (commit SHA)
    ↓
GitHub Actions → CodePipeline
    ↓
CodeBuild (Docker 이미지 빌드)
    ↓
ECR (Docker 이미지 저장)
    ↓
CodePipeline → EC2 배포 (deploy.sh 실행)
    ↓
ALB (로드 밸런싱)
    ↓
CloudFront (CDN + WAF)
```

### Docker & ECR

**빌드:**
```bash
# Dockerfile 기반 이미지 빌드
./gradlew build -x test
docker build -t yeoul/metame-backend:${COMMIT_SHA} .
docker push ${AWS_ACCOUNT_ID}.dkr.ecr.ap-northeast-2.amazonaws.com/yeoul/metame-backend:${COMMIT_SHA}
```

**이미지 구성:**
- Base: `eclipse-temurin:17-jdk-jammy`
- Entrypoint: `java -jar /app/metame-backend.jar`
- 로그: awslogs 드라이버 → CloudWatch Logs

### EC2 배포 (deploy.sh)

**배포 프로세스:**
1. Secrets Manager에서 환경변수 다운로드 (`yeoul/metame/backend/prod`)
2. ECR 로그인
3. 새 Docker 이미지 Pull
4. 기존 컨테이너 정지 & 백업
5. 새 컨테이너 시작 (포트 8080)
6. 헬스체크 대기 (최대 300초)
7. 실패 시 자동 롤백

**수동 배포:**
```bash
aws ssm send-command \
  --document-name "AWS-RunShellScript" \
  --parameters "commands=/opt/metame/deploy.sh ${COMMIT_SHA}" \
  --instance-ids i-xxxxxxxx
```

### 데이터베이스 마이그레이션

**Flyway 자동 마이그레이션:**
- 위치: `src/main/resources/db/migration/`
- 패턴: `V{버전}__{설명}.sql` (예: V15__create_ai_counseling_tables.sql)
- Spring Boot 시작 시 자동 실행
- `spring.flyway.enabled=true`

**마이그레이션 파일:**
```sql
-- src/main/resources/db/migration/V15__create_ai_counseling_tables.sql
CREATE TABLE ai_chat_sessions (
    session_id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    title VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- ... (19개 테이블 생성)
```

**수동 마이그레이션 (필요시):**
```bash
# RDS PostgreSQL 직접 연결
psql -h ${RDS_ENDPOINT} -U postgres -d postgres \
  -f src/main/resources/db/migration/V15__create_ai_counseling_tables.sql
```

### CloudFront + WAF

**구성:**
- CloudFront Distribution: EC2 ALB를 Origin으로 설정
- WAF Web ACL: SQL Injection, XSS, Bot 공격 차단
- TLS 1.3 지원
- Gzip 압축

**보안 헤더:**
- `X-Content-Type-Options: nosniff`
- `X-Frame-Options: DENY`
- `Strict-Transport-Security: max-age=63072000`
- `Content-Security-Policy: default-src 'self'`
- `Referrer-Policy: strict-origin-when-cross-origin`

### 모니터링 & 로깅

**CloudWatch:**
- Logs: `/metame-backend/app/metame-backend` (JSON 포맷)
- Metrics: CPU, Memory, ALB 응답 시간, WAF 차단율
- Dashboard: 주요 지표 통합 모니터링

**헬스체크:**
- Endpoint: `GET /actuator/health`
- 배포 후 5초 간격 × 60회 체크
- 상태: UP/DOWN

---

## 개발 규칙

### Git Workflow

- **브랜치 전략**: `feature/*` 또는 도메인별(`user`, `diary`, `counseling`) → `dev` (PR) → `main` (PR)
- **커밋 메시지**: `feat:` / `fix:` / `docs:` / `refactor:` / `chore:` 프리픽스 사용
- **PR 리뷰**: 최소 1명 승인 필수

### Database

- **Flyway 사용**: 모든 스키마 변경은 마이그레이션 파일로 관리
- **파일명**: `V{번호}__{설명}.sql` (예: V15__create_ai_counseling_tables.sql)
- **자동 실행**: Spring Boot 시작 시 `spring.flyway.enabled=true` → 자동 마이그레이션
- **수동 확인**: Flyway 테이블 `flyway_schema_history` 확인

### Code Style & Architecture

- **JPA DDL**: `ddl-auto: validate` (프로덕션 안전성)
- **Domain Entities**: 외부 의존성(JPA, Spring) 제거 — 순수 Java 객체만
- **JSON 응답**: snake_case, null 필드 제외 (`@JsonInclude(NON_NULL)`)
- **에러 처리**: 모든 예외는 `BusinessException(ErrorCode)` → `GlobalExceptionHandler`

### AI Integration

- **프로바이더 전환**: `ai.provider` 환경변수 변경만으로 런타임 교체 (Bedrock ↔ Claude ↔ Stub)
- **Bedrock**: 프로덕션 기본값 (Claude 5 모델)
- **로컬 개발**: `ai.provider=stub` (더미 응답, API 키 불필요)

### Monitoring & Logging

- **구조화된 로그**: JSON 포맷 (Logback + Logstash encoder) → CloudWatch Logs
- **로그 레벨**: INFO (프로덕션), DEBUG (개발)
- **민감정보**: PII masking (regex + Ollama + fail-closed)

### Security

- **JWT**: Access Token 1시간, Refresh Token 7일
- **CORS**: `METAME_ALLOWED_ORIGIN_PATTERNS`로 제어
- **HTTPS**: ALB + CloudFront TLS 1.3 필수
- **WAF**: CloudFront에 연결 (SQL Injection, XSS, DDoS 차단)
- **OWASP Headers**: CSP, X-Frame-Options, HSTS 등 설정

### Testing (TODO)

- 단위 테스트: Service, Domain 로직 테스트
- 통합 테스트: Controller → Service → Repository 엔드-투-엔드
- 테스트 DB: H2 또는 Testcontainers PostgreSQL
