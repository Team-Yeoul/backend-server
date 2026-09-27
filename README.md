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
| AI | AWS Bedrock (Claude Sonnet 5) / Anthropic API / OpenAI / Stub |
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

2. **Dependency Inversion** (DIP)
   - Service는 Port-out 인터페이스만 의존
   - Entity ↔ Domain 변환은 Adapter가 담당

3. **Runtime Configuration**
   - AI 클라이언트: `@ConditionalOnProperty`로 선택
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
│   │   ├── ErrorCode.java           # 모든 에러 코드 열거
│   │   ├── BusinessException.java   # 도메인 예외
│   │   └── GlobalExceptionHandler.java
│   └── dto/
│       ├── ErrorResponse.java
│       ├── MessageResponse.java
│       └── PageInfo.java
│
└── domain/
    ├── user/, diary/, objective/, dictionary/, counseling/
    │   ├── presentation/controller/   # Controllers
    │   ├── application/
    │   │   ├── port/in/               # UseCase interfaces
    │   │   ├── port/out/              # Port interfaces
    │   │   └── service/               # Service implementations
    │   ├── domain/                    # Pure domain entities
    │   └── infrastructure/
    │       ├── entity/                # JPA entities
    │       ├── repository/            # JPA repositories & adapters
    │       └── ai_client/             # AI clients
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
| `METAME_ALLOWED_ORIGIN_PATTERNS` | - | CORS 허용 오리진 |

### AI Provider (Bedrock - 프로덕션)

| 변수명 | 필수 | 설명 |
|---|---|---|
| `AI_PROVIDER` | - | `bedrock` (프로덕션) \| `claude` (개발) \| `stub` (로컬) |
| `AWS_REGION` | bedrock 시 | AWS 리전 (기본: ap-northeast-2) |
| `AWS_ACCESS_KEY_ID` | bedrock 시 | AWS IAM 액세스 키 |
| `AWS_SECRET_ACCESS_KEY` | bedrock 시 | AWS IAM 시크릿 키 |
| `BEDROCK_MODEL_ID` | - | Bedrock 모델 (기본: `anthropic.claude-3-5-sonnet-20241022`) |

### AI Provider (Claude API - 개발)

| 변수명 | 필수 | 설명 |
|---|---|---|
| `CLAUDE_API_KEY` | claude 시 | Anthropic Claude API 키 |
| `CLAUDE_MODEL` | - | Claude 모델 (기본: `claude-opus-5`) |

### Logging

| 변수명 | 필수 | 설명 |
|---|---|---|
| `AWS_LOGS_GROUP` | - | CloudWatch Logs 그룹 (기본: /metame-backend/app) |

---

## AI Integration

### Bedrock (프로덕션)

```java
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockAIGenerationClient implements AIGenerationPort {
    private final BedrockRuntimeClient bedrockClient;
    
    @Override
    public String generateText(String prompt, String context) throws AIException {
        try {
            InvokeModelRequest request = InvokeModelRequest.builder()
                .modelId("anthropic.claude-3-5-sonnet-20241022")
                .contentType("application/json")
                .accept("application/json")
                .body(buildRequestBody(prompt))
                .build();
            
            InvokeModelResponse response = bedrockClient.invokeModel(request);
            return parseResponse(response);
        } catch (Exception e) {
            throw new AIException("Bedrock 호출 실패", e);
        }
    }
}
```

### Claude API (개발)

```java
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "claude")
public class ClaudeAIGenerationClient implements AIGenerationPort {
    @Override
    public String generateText(String prompt, String context) throws AIException {
        HttpHeaders headers = new HttpHeaders();
        headers.set("x-api-key", apiKey);
        
        Map<String, Object> body = Map.of(
            "model", "claude-opus-5",
            "max_tokens", 1024,
            "messages", List.of(Map.of("role", "user", "content", prompt))
        );
        
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
        ResponseEntity<Map> response = restTemplate.postForEntity(
            "https://api.anthropic.com/v1/messages", 
            request, 
            Map.class
        );
        
        return extractContent(response.getBody());
    }
}
```

### Stub (로컬)

```java
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "stub", matchIfMissing = true)
public class StubAIGenerationClient implements AIGenerationPort {
    @Override
    public String generateText(String prompt, String context) {
        return "[Stub] " + context + ": " + prompt;
    }
}
```

### Service 사용 예시

```java
@Service
@Transactional
public class OnboardingService implements OnboardingUseCase {
    private final AIGenerationPort aiClient;
    
    @Override
    public UserProfile generateProfile(UUID userId, String strength, String feedback, String favorite) {
        String prompt = buildPrompt(strength, feedback, favorite);
        String aiSentence = aiClient.generateText(prompt, "onboarding");
        
        return UserProfile.builder()
            .userId(userId)
            .aiFirstSentence(aiSentence)
            .build();
    }
}
```

### PII Masking (Fail-Closed)

```java
public String maskPII(String text) {
    try {
        return ollamaClient.maskPII(text);  // Ollama 사용
    } catch (Exception e) {
        log.warn("Ollama 실패, 정규식 폴백", e);
        return applyRegexMasking(text);     // 정규식 폴백
    }
}
```

---

## API 개요

모든 엔드포인트는 `/v1` 프리픽스. 응답 JSON은 snake_case.

### 공개 엔드포인트

| Method | Path | 설명 |
|---|---|---|
| `POST` | `/v1/auth/signup` | 회원가입 |
| `POST` | `/v1/auth/login` | 로그인 |
| `POST` | `/v1/auth/token/refresh` | Access Token 재발급 |
| `POST` | `/v1/auth/password-reset` | 비밀번호 재설정 요청 |
| `POST` | `/v1/auth/password-reset/confirm` | 비밀번호 재설정 확인 |

### 인증 필요 엔드포인트

| Method | Path | 설명 |
|---|---|---|
| `POST` | `/v1/auth/logout` | 로그아웃 |
| `DELETE` | `/v1/auth/me` | 회원 탈퇴 |
| `GET` | `/v1/users/me/profile` | 내 프로필 |
| `POST` | `/v1/onboarding` | 온보딩 제출 |
| `GET` | `/v1/daily-records` | 일기 조회 |
| `POST` | `/v1/counseling-sessions` | 상담 세션 생성 |
| `POST` | `/v1/counseling-sessions/{id}/messages` | 메시지 전송 |

---

## 보안 & 인증

- **JWT**: Access Token 1시간, Refresh Token 7일
- **로그아웃**: RT 삭제 + AT 블랙리스트
- **CORS**: `METAME_ALLOWED_ORIGIN_PATTERNS` 제어
- **HTTPS**: ALB + CloudFront TLS 1.3
- **WAF**: CloudFront 연결 (SQL Injection, XSS, DDoS 차단)
- **Headers**: X-Content-Type-Options, X-Frame-Options, HSTS, CSP

---

## Redis 키 패턴

| 키 | TTL |
|---|---|
| `RT:{userId}` | 7일 |
| `BL:{accessToken}` | AT 만료 시간 |
| `PR:{email}` | 10분 |

---

## 배포

### 구성

GitHub Push → CodePipeline → CodeBuild (Docker) → ECR → EC2 배포 → ALB → CloudFront + WAF

### Docker 빌드

```bash
./gradlew build -x test
docker build -t yeoul/metame-backend:${COMMIT_SHA} .
docker push ${AWS_ACCOUNT_ID}.dkr.ecr.ap-northeast-2.amazonaws.com/yeoul/metame-backend:${COMMIT_SHA}
```

### Flyway 마이그레이션

- 위치: `src/main/resources/db/migration/`
- 자동 실행: Spring Boot 시작 시
- 수동: `psql -h ${RDS_HOST} -f V15__create_ai_counseling_tables.sql`

---

## 개발 규칙

- **브랜치**: `feature/*` → `dev` (PR) → `main` (PR)
- **커밋**: `feat:` / `fix:` / `docs:` / `refactor:` 프리픽스
- **AI 프로바이더**: `ai.provider` 환경변수로 선택 (Bedrock/Claude/Stub)
- **JPA DDL**: `validate` (프로덕션 안전성)
- **Domain**: 외부 의존성 제거 (순수 Java 객체)
- **에러**: `BusinessException(ErrorCode)` → `GlobalExceptionHandler`
