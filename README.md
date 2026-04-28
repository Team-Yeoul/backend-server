# 폴더 구조 초안

```markdown
src/
└── main/
    └── java/com/metame/
        ├── global/                 # (1) 프로젝트 전역 공통 요소
        │   ├── config/             # Security, Swagger, JPA Config 등
        │   ├── exception/          # 글로벌 에러 핸들링 및 커스텀 예외
        │   └── common/             # 공통 유틸리티, BaseEntity 등
        │
        └── domain/                 # (2) 핵심 도메인 (애그리거트 단위로 분리)
            ├── user/               # 🧑‍💻 User Aggregate (USERS, USER_PROFILES, NICKNAMES)
            ├── diary/              # 📓 Diary Aggregate (DAILY_RECORDS, DAILY_QUESTIONS)
            ├── objective/          # 🪞 Objective Mirror Aggregate (OBJECTIVE_MIRRORS, USER_MIRROR_MONSTERS)
            ├── dictionary/         # 📖 Monster Dictionary Aggregate (MIRROR_MONSTERS)
            ├── report/             # 📊 Report Aggregate (REPORTS)
            └── crisis/             # ⚠️ System Aggregate (CRISIS_LOGS)
```

### 도메인 내부 구조

```markdown
├── diary/
            │   ├── presentation/       # [1] 표현 계층 (Web)
            │   │   ├── dto/            # 클라이언트 Request/Response DTO
            │   │   └── DiaryController # REST API 엔드포인트
            │   │
            │   ├── application/        # [2] 응용 계층 (Use Cases)
            │   │   ├── port/           # 내부(in) / 외부(out) 인터페이스 정의
            │   │   │   ├── in/         # UseCase 인터페이스 (Controller가 호출)
            │   │   │   └── out/        # Repository 등 외부 의존성 인터페이스
            │   │   └── service/        # UseCase 구현체 (트랜잭션 관리, 도메인 호출)
            │   │
            │   ├── domain/             # [3] 도메인 계층 (Core Business Logic) - 외부 의존성 0%
            │   │   ├── DailyRecord     # Root Entity
            │   │   ├── DailyQuestion   # Child Entity
            │   │   └── DiaryPolicy     # 핵심 비즈니스 규칙/로직
            │   │
            │   └── infrastructure/     # [4] 인프라 계층 (DB, 외부 API 등)
            │       ├── entity/         # DB 테이블과 매핑되는 JPA Entity (ex. JpaDailyRecordEntity)
            │       ├── repository/     # application/port/out 에 정의된 인터페이스의 실제 구현체
            │       └── ai_client/      # FastAPI AI 서버와 통신하는 WebClient/FeignClient 구현체
```
# RULE
dev branch로 먼저 pr