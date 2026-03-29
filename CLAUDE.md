# 차모타 백엔드 (chamota-server)

## 기술 스택
- Spring Boot 3.5, Kotlin 1.9, Java 21
- Spring Data JPA + H2 (local) / MySQL (prod)
- Spring WebFlux (WebClient, 외부 API 호출용)
- JUnit 5 + AssertJ + @SpringBootTest E2E

## 패키지 구조
```
com.yh.chamota/
├── config/          ← Spring 설정 (CORS, WebClient 등)
├── controller/      ← REST API 엔드포인트
├── service/         ← 비즈니스 로직 (AuthService, FuelService, PointGrantService)
├── infrastructure/  ← JPA 리포지토리 + 외부 API 클라이언트 (인터페이스 + 구현체)
├── domain/          ← JPA 엔티티
└── common/          ← 공통 응답 등
```

## 프로필 전략
- `local` (기본): H2 인메모리 DB, MockPromotionClient, MockLoginClient (로그만)
- `prod`: MySQL, TossPromotionClient, TossLoginClient (실제 API 호출)

## 레이어 구조 & 의존 방향
```
controller/  →  service/  →  infrastructure/
                               ├── XxxClient (interface) ← 외부 API 경계
                               │     ├── MockXxxClient   @Profile("local")
                               │     └── TossXxxClient   @Profile("prod")
                               └── XxxRepository         ← JPA
```
- **service/**: 비즈니스 로직만 담당, infrastructure 인터페이스에 의존
- **infrastructure/**: JPA 리포지토리 + 외부 API 클라이언트 (인터페이스 + 구현체) 모두 위치
- controller가 infrastructure를 직접 참조하지 않는다 (반드시 service 경유)
- 외부 호출 성공/실패 모두 DB에 기록
- prod 구현체는 try-catch로 감싸서 예외 전파 안 함

### 현재 구현된 Client/Repository
| 종류 | 인터페이스 | prod 구현체 | local 구현체 |
|------|-----------|------------|-------------|
| 로그인 | `LoginClient` | `TossLoginClient` | `MockLoginClient` |
| 프로모션 | `PromotionClient` | `TossPromotionClient` | `MockPromotionClient` |
| 주유 기록 | `FuelRecordRepository` (JPA) | - | - |
| 포인트 기록 | `PointRecordRepository` (JPA) | - | - |

### 호출 흐름
```
AuthController  → AuthService        → LoginClient
FuelController  → FuelService        → FuelRecordRepository, PointGrantService
QuizController  → FuelService        → FuelRecordRepository
                  PointGrantService   → PromotionClient, PointRecordRepository
```

## 테스트 규칙

### 구조
```
src/test/kotlin/com/yh/chamota/
├── ChamotaApplicationTests.kt   ← 컨텍스트 로드 확인
└── e2e/                          ← E2E 정책 테스트
    ├── FuelApiTest.kt            ← 주유 정책
    ├── QuizApiTest.kt            ← 퀴즈 정책
    └── FullScenarioTest.kt       ← 통합 시나리오
```

### E2E 테스트 작성 규칙
- `@SpringBootTest(webEnvironment = RANDOM_PORT)` + `TestRestTemplate` 사용
- 실제 HTTP 요청 → Controller → Service → Repository → H2 DB 전체 흐름 검증
- `@BeforeEach`에서 DB 초기화 (`deleteAll`)
- 응답 상태코드 + 바디 검증 + DB 상태 검증을 함께 수행

### 테스트 이름 컨벤션
```kotlin
@DisplayName("정책: 같은 날 두 번째 주유 → 실패 (400)")
fun `같은 날 두 번 주유하면 두 번째는 거부된다`() { ... }
```
- `@DisplayName`: `"정책: ..."` 또는 `"시나리오: ..."` prefix
- 함수명: 백틱(`) 한국어로 행위+결과 서술

### 테스트 파일 구성
- 클래스 상단 KDoc에 해당 도메인의 **정책 요약** 기술
- 섹션 구분 주석으로 정책별 그룹핑:
```kotlin
// ─────────────────────────────────────────────
//  정책 1: 하루 1회 주유 가능
// ─────────────────────────────────────────────
```

### 코드 변경 시 테스트 동기화 체크리스트
1. **새 API 엔드포인트 추가** → `e2e/` 아래에 `XxxApiTest.kt` 작성
2. **기존 정책 변경** (예: 포인트 3→5) → 해당 테스트의 assertion 값 수정 + `@DisplayName` 업데이트
3. **새 정책 추가** (예: 일일 제한 횟수) → 해당 테스트 파일에 새 섹션(`정책 N`) 추가
4. **도메인 엔티티 변경** → DB 검증 assertion 동기화
5. **API 응답 구조 변경** → 응답 바디 assertion 동기화
6. **기능 삭제** → 관련 테스트 섹션/파일 삭제
7. **통합 시나리오에 영향** → `FullScenarioTest.kt` 시나리오 업데이트
8. 모든 작업 완료 후 `./gradlew build` 실행하여 전체 테스트 통과 확인

## 코딩 컨벤션
- 변수명/클래스명: 영어
- 주석/로그 메시지: 한국어 허용
- 커밋 prefix: `[server]`
