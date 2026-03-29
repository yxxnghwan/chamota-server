package com.yh.chamota.e2e

import com.yh.chamota.common.ApiResponse
import com.yh.chamota.domain.FuelRecord
import com.yh.chamota.domain.FuelResult
import com.yh.chamota.domain.FuelStatus
import com.yh.chamota.infrastructure.FuelRecordRepository
import com.yh.chamota.infrastructure.PointRecordRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import java.time.LocalDate
import java.time.ZoneId

/**
 * ========================================
 *  주유(Fuel) API 정책 E2E 테스트
 * ========================================
 *
 *  응답 규격: ApiResponse<T>
 *  - 성공: { resultType: "SUCCESS", success: { ...data } }
 *  - 실패: { resultType: "FAIL", error: { errorCode, reason, ... } }
 *
 *  정책 요약:
 *  - 하루 1회 주유 가능
 *  - 주유 시 연료 레벨 +1 (최대 7)
 *  - 일반 주유: 1 포인트 지급
 *  - 만탱(7회 연속 주유) 달성: 10 포인트 보너스 지급
 *  - 만탱 후 연료 레벨 0으로 리셋
 *  - 모든 포인트 지급은 point_records 테이블에 기록
 *  - X-Toss-User-Key 헤더로 사용자 식별
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class FuelApiTest {

    @Autowired lateinit var restTemplate: TestRestTemplate
    @Autowired lateinit var fuelRecordRepository: FuelRecordRepository
    @Autowired lateinit var pointRecordRepository: PointRecordRepository

    private val userKey = "test-user-fuel"
    private val today = LocalDate.now(ZoneId.of("Asia/Seoul"))

    private val fuelResultType = object : ParameterizedTypeReference<ApiResponse<FuelResult>>() {}
    private val fuelStatusType = object : ParameterizedTypeReference<ApiResponse<FuelStatus>>() {}

    @BeforeEach
    fun cleanup() {
        pointRecordRepository.deleteAll()
        fuelRecordRepository.deleteAll()
    }

    private fun headers(user: String = userKey): HttpHeaders {
        return HttpHeaders().apply { set("X-Toss-User-Key", user) }
    }

    // ─────────────────────────────────────────────
    //  정책 1: 하루 1회 주유 가능
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("정책: 첫 주유 → SUCCESS, fuelLevel=1, 포인트 1P 지급")
    fun `첫 주유는 성공하고 1포인트가 지급된다`() {
        val response = restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers()), fuelResultType
        )

        assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(response.body!!.resultType).isEqualTo("SUCCESS")

        val data = response.body!!.success!!
        assertThat(data.success).isTrue()
        assertThat(data.fuelLevel).isEqualTo(1)
        assertThat(data.pointsGranted).isEqualTo(1)
        assertThat(data.message).isEqualTo("주유 완료!")
    }

    @Test
    @DisplayName("정책: 같은 날 두 번째 주유 → FAIL (400, FUEL_ALREADY_FILLED)")
    fun `같은 날 두 번 주유하면 두 번째는 거부된다`() {
        // 첫 번째 주유
        restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers()), fuelResultType
        )

        // 두 번째 주유 시도
        val response = restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers()), fuelResultType
        )

        assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        assertThat(response.body!!.resultType).isEqualTo("FAIL")
        assertThat(response.body!!.error!!.errorCode).isEqualTo("FUEL_ALREADY_FILLED")
        assertThat(response.body!!.error!!.reason).isEqualTo("오늘 이미 주유했습니다.")
    }

    // ─────────────────────────────────────────────
    //  정책 2: 주유 시 포인트 기록이 DB에 저장된다
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("정책: 주유 포인트 지급 시 point_records에 히스토리 저장")
    fun `주유하면 포인트 기록이 DB에 저장된다`() {
        restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers()), fuelResultType
        )

        val records = pointRecordRepository.findAll()
        assertThat(records).hasSize(1)

        val record = records[0]
        assertThat(record.userKey).isEqualTo(userKey)
        assertThat(record.points).isEqualTo(1)
        assertThat(record.reason).isEqualTo("일일 주유")
        assertThat(record.success).isTrue()
        assertThat(record.grantedAt).isNotNull()
    }

    @Test
    @DisplayName("정책: 중복 주유 실패 시 포인트 기록이 추가되지 않는다")
    fun `중복 주유 실패 시에는 포인트 기록이 생기지 않는다`() {
        // 첫 주유 (성공)
        restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers()), fuelResultType
        )

        // 중복 주유 (실패)
        restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers()), fuelResultType
        )

        val records = pointRecordRepository.findAll()
        assertThat(records).hasSize(1) // 성공한 1건만 존재
    }

    // ─────────────────────────────────────────────
    //  정책 3: 만탱(7회 연속) 달성 시 보너스
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("정책: 7회 연속 주유 → 만탱 달성, 10P 보너스, 레벨 리셋")
    fun `7회 연속 주유하면 만탱이 되고 10포인트 보너스가 지급된다`() {
        val yesterday = today.minusDays(1)
        fuelRecordRepository.save(
            FuelRecord(userKey = userKey, fuelDate = yesterday, fuelLevel = 6, isFullTank = false)
        )

        val response = restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers()), fuelResultType
        )

        assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(response.body!!.resultType).isEqualTo("SUCCESS")

        val data = response.body!!.success!!
        assertThat(data.isFullTank).isTrue()
        assertThat(data.fuelLevel).isEqualTo(0)
        assertThat(data.pointsGranted).isEqualTo(10)
        assertThat(data.message).isEqualTo("만탱 달성! 보너스 포인트 지급!")

        val pointRecords = pointRecordRepository.findAll()
        assertThat(pointRecords).hasSize(1)
        assertThat(pointRecords[0].points).isEqualTo(10)
        assertThat(pointRecords[0].reason).isEqualTo("만탱 보너스")
    }

    // ─────────────────────────────────────────────
    //  정책 4: 사용자 간 데이터 격리
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("정책: 사용자별 독립적인 주유 기록 관리")
    fun `서로 다른 사용자는 독립적으로 주유할 수 있다`() {
        val userA = "user-A"
        val userB = "user-B"

        val responseA = restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers(userA)), fuelResultType
        )
        val responseB = restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers(userB)), fuelResultType
        )

        assertThat(responseA.body!!.resultType).isEqualTo("SUCCESS")
        assertThat(responseB.body!!.resultType).isEqualTo("SUCCESS")

        val pointRecords = pointRecordRepository.findAll()
        assertThat(pointRecords).hasSize(2)
        assertThat(pointRecords.map { it.userKey }).containsExactlyInAnyOrder(userA, userB)
    }

    // ─────────────────────────────────────────────
    //  정책 5: 상태 조회 API
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("정책: 신규 사용자 상태 → SUCCESS, fuelLevel=0, 주유/퀴즈 미완료")
    fun `신규 사용자의 초기 상태는 모두 비어있다`() {
        val response = restTemplate.exchange(
            "/api/fuel/status", HttpMethod.GET,
            HttpEntity<Any>(headers("new-user")), fuelStatusType
        )

        assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(response.body!!.resultType).isEqualTo("SUCCESS")

        val data = response.body!!.success!!
        assertThat(data.fuelLevel).isEqualTo(0)
        assertThat(data.todayFueled).isFalse()
        assertThat(data.todayQuizDone).isFalse()
        assertThat(data.totalFullTanks).isEqualTo(0)
    }

    @Test
    @DisplayName("정책: 주유 후 상태 조회 → todayFueled=true 반영")
    fun `주유 후 상태를 조회하면 오늘 주유 완료가 반영된다`() {
        restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers()), fuelResultType
        )

        val response = restTemplate.exchange(
            "/api/fuel/status", HttpMethod.GET,
            HttpEntity<Any>(headers()), fuelStatusType
        )

        val data = response.body!!.success!!
        assertThat(data.todayFueled).isTrue()
        assertThat(data.fuelLevel).isEqualTo(1)
    }

    @Test
    @DisplayName("정책: 만탱 달성 후 totalFullTanks 카운트 증가")
    fun `만탱 달성하면 누적 만탱 횟수가 증가한다`() {
        fuelRecordRepository.save(
            FuelRecord(userKey = userKey, fuelDate = today.minusDays(1), fuelLevel = 6)
        )

        restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers()), fuelResultType
        )

        val status = restTemplate.exchange(
            "/api/fuel/status", HttpMethod.GET,
            HttpEntity<Any>(headers()), fuelStatusType
        )

        assertThat(status.body!!.success!!.totalFullTanks).isEqualTo(1)
    }
}
