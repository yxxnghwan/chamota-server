package com.yh.chamota.e2e

import com.yh.chamota.controller.QuizController.QuizRequest
import com.yh.chamota.common.ApiResponse
import com.yh.chamota.domain.FuelResult
import com.yh.chamota.domain.FuelStatus
import com.yh.chamota.domain.QuizResult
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

/**
 * ========================================
 *  전체 시나리오 E2E 테스트
 * ========================================
 *
 *  응답 규격: ApiResponse<T>
 *  - 성공: { resultType: "SUCCESS", success: { ...data } }
 *  - 실패: { resultType: "FAIL", error: { errorCode, reason } }
 *
 *  시나리오: "사용자가 앱에 접속하여 주유 → 퀴즈 → 상태 확인"
 *  1. 상태 조회 (신규 사용자)
 *  2. 주유 실행
 *  3. 퀴즈 정답 제출
 *  4. 최종 상태 확인
 *  5. 포인트 기록 전체 검증
 *
 *  시나리오: "주유 없이 퀴즈만 시도하는 사용자"
 *  1. 퀴즈 시도 → FAIL
 *  2. 포인트 기록 없음
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class FullScenarioTest {

    @Autowired lateinit var restTemplate: TestRestTemplate
    @Autowired lateinit var fuelRecordRepository: FuelRecordRepository
    @Autowired lateinit var pointRecordRepository: PointRecordRepository

    private val fuelResultType = object : ParameterizedTypeReference<ApiResponse<FuelResult>>() {}
    private val fuelStatusType = object : ParameterizedTypeReference<ApiResponse<FuelStatus>>() {}
    private val quizResultType = object : ParameterizedTypeReference<ApiResponse<QuizResult>>() {}

    @BeforeEach
    fun cleanup() {
        pointRecordRepository.deleteAll()
        fuelRecordRepository.deleteAll()
    }

    private fun headers(userKey: String): HttpHeaders {
        return HttpHeaders().apply {
            set("X-Toss-User-Key", userKey)
            set("Content-Type", "application/json")
        }
    }

    // ─────────────────────────────────────────────
    //  시나리오 1: 정상 하루 이용 흐름
    //  주유(1P) → 퀴즈 정답(3P) → 상태 확인
    // ─────────────────────────────────────────────

    @Test
    @Order(1)
    @DisplayName("시나리오: 주유 → 퀴즈 정답 → 상태 확인 (총 4P)")
    fun `정상적인 하루 이용 흐름`() {
        val userKey = "scenario-daily"
        val h = headers(userKey)

        // Step 1: 초기 상태 확인
        val initialStatus = restTemplate.exchange(
            "/api/fuel/status", HttpMethod.GET,
            HttpEntity<Any>(h), fuelStatusType
        )
        assertThat(initialStatus.body!!.resultType).isEqualTo("SUCCESS")
        val initial = initialStatus.body!!.success!!
        assertThat(initial.fuelLevel).isEqualTo(0)
        assertThat(initial.todayFueled).isFalse()
        assertThat(initial.todayQuizDone).isFalse()

        // Step 2: 주유
        val fuelResponse = restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(h), fuelResultType
        )
        assertThat(fuelResponse.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(fuelResponse.body!!.success!!.pointsGranted).isEqualTo(1)

        // Step 3: 퀴즈 정답
        val quizResponse = restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = true), h), quizResultType
        )
        assertThat(quizResponse.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(quizResponse.body!!.success!!.pointsGranted).isEqualTo(3)

        // Step 4: 최종 상태 확인
        val finalStatus = restTemplate.exchange(
            "/api/fuel/status", HttpMethod.GET,
            HttpEntity<Any>(h), fuelStatusType
        )
        val final_ = finalStatus.body!!.success!!
        assertThat(final_.fuelLevel).isEqualTo(1)
        assertThat(final_.todayFueled).isTrue()
        assertThat(final_.todayQuizDone).isTrue()

        // Step 5: 포인트 기록 검증 — 2건 (주유 1P + 퀴즈 3P)
        val pointRecords = pointRecordRepository.findAll()
            .filter { it.userKey == userKey }
            .sortedBy { it.grantedAt }

        assertThat(pointRecords).hasSize(2)

        assertThat(pointRecords[0].points).isEqualTo(1)
        assertThat(pointRecords[0].reason).isEqualTo("일일 주유")
        assertThat(pointRecords[0].success).isTrue()

        assertThat(pointRecords[1].points).isEqualTo(3)
        assertThat(pointRecords[1].reason).isEqualTo("퀴즈 정답")
        assertThat(pointRecords[1].success).isTrue()
    }

    // ─────────────────────────────────────────────
    //  시나리오 2: 주유 없이 퀴즈만 시도
    // ─────────────────────────────────────────────

    @Test
    @Order(2)
    @DisplayName("시나리오: 주유 없이 퀴즈 시도 → FAIL, 포인트 기록 0건")
    fun `주유 없이 퀴즈만 시도하면 포인트가 지급되지 않는다`() {
        val userKey = "scenario-no-fuel"
        val h = headers(userKey)

        val quizResponse = restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = true), h), quizResultType
        )

        assertThat(quizResponse.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        assertThat(quizResponse.body!!.resultType).isEqualTo("FAIL")

        val pointRecords = pointRecordRepository.findAll()
            .filter { it.userKey == userKey }
        assertThat(pointRecords).isEmpty()
    }

    // ─────────────────────────────────────────────
    //  시나리오 3: 모든 일일 행동 중복 시도
    //  주유 2회 시도 + 퀴즈 2회 시도
    // ─────────────────────────────────────────────

    @Test
    @Order(3)
    @DisplayName("시나리오: 주유·퀴즈 중복 시도 → 각각 1회만 SUCCESS, 포인트 2건만 기록")
    fun `일일 행동을 중복 시도해도 각 1회만 성공한다`() {
        val userKey = "scenario-duplicate"
        val h = headers(userKey)

        // 주유 1차 (성공)
        val fuel1 = restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(h), fuelResultType
        )
        assertThat(fuel1.body!!.resultType).isEqualTo("SUCCESS")

        // 주유 2차 (실패)
        val fuel2 = restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(h), fuelResultType
        )
        assertThat(fuel2.body!!.resultType).isEqualTo("FAIL")

        // 퀴즈 1차 (성공)
        val quiz1 = restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = false), h), quizResultType
        )
        assertThat(quiz1.body!!.resultType).isEqualTo("SUCCESS")
        assertThat(quiz1.body!!.success!!.pointsGranted).isEqualTo(1)

        // 퀴즈 2차 (실패)
        val quiz2 = restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = true), h), quizResultType
        )
        assertThat(quiz2.body!!.resultType).isEqualTo("FAIL")

        // 포인트 기록은 정확히 2건
        val pointRecords = pointRecordRepository.findAll()
            .filter { it.userKey == userKey }
        assertThat(pointRecords).hasSize(2)

        val totalPoints = pointRecords.sumOf { it.points }
        assertThat(totalPoints).isEqualTo(2) // 주유 1P + 퀴즈 참여 1P
    }

    // ─────────────────────────────────────────────
    //  시나리오 4: 여러 사용자 동시 이용
    // ─────────────────────────────────────────────

    @Test
    @Order(4)
    @DisplayName("시나리오: 2명의 사용자가 각각 독립적으로 주유+퀴즈 수행")
    fun `여러 사용자가 동시에 서비스를 이용해도 데이터가 격리된다`() {
        val userA = "scenario-user-A"
        val userB = "scenario-user-B"

        // User A: 주유 + 퀴즈 정답
        restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers(userA)), fuelResultType
        )
        restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = true), headers(userA)), quizResultType
        )

        // User B: 주유 + 퀴즈 오답
        restTemplate.exchange(
            "/api/fuel/fill", HttpMethod.POST,
            HttpEntity<Any>(headers(userB)), fuelResultType
        )
        restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = false), headers(userB)), quizResultType
        )

        // User A: 주유 1P + 퀴즈 정답 3P = 4P
        val userARecords = pointRecordRepository.findAll().filter { it.userKey == userA }
        assertThat(userARecords).hasSize(2)
        assertThat(userARecords.sumOf { it.points }).isEqualTo(4)

        // User B: 주유 1P + 퀴즈 참여 1P = 2P
        val userBRecords = pointRecordRepository.findAll().filter { it.userKey == userB }
        assertThat(userBRecords).hasSize(2)
        assertThat(userBRecords.sumOf { it.points }).isEqualTo(2)
    }
}
