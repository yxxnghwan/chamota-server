package com.yh.chamota.e2e

import com.yh.chamota.controller.QuizController.QuizRequest
import com.yh.chamota.common.ApiResponse
import com.yh.chamota.domain.FuelRecord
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
import java.time.LocalDate
import java.time.ZoneId

/**
 * ========================================
 *  퀴즈(Quiz) API 정책 E2E 테스트
 * ========================================
 *
 *  응답 규격: ApiResponse<T>
 *  - 성공: { resultType: "SUCCESS", success: { pointsGranted, message } }
 *  - 실패: { resultType: "FAIL", error: { errorCode: "QUIZ_NOT_AVAILABLE", reason } }
 *
 *  정책 요약:
 *  - 퀴즈는 오늘 주유를 완료한 사용자만 참여 가능
 *  - 하루 1회만 퀴즈 완료 가능
 *  - 정답 시 3포인트, 오답(참여) 시 1포인트 지급
 *  - 포인트 지급 내역은 point_records에 기록
 *  - 주유 기록의 quizCompleted 플래그로 중복 방지
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class QuizApiTest {

    @Autowired lateinit var restTemplate: TestRestTemplate
    @Autowired lateinit var fuelRecordRepository: FuelRecordRepository
    @Autowired lateinit var pointRecordRepository: PointRecordRepository

    private val userKey = "test-user-quiz"
    private val today = LocalDate.now(ZoneId.of("Asia/Seoul"))

    private val quizResultType = object : ParameterizedTypeReference<ApiResponse<QuizResult>>() {}
    private val fuelStatusType = object : ParameterizedTypeReference<ApiResponse<FuelStatus>>() {}

    @BeforeEach
    fun cleanup() {
        pointRecordRepository.deleteAll()
        fuelRecordRepository.deleteAll()
    }

    private fun headers(): HttpHeaders {
        return HttpHeaders().apply {
            set("X-Toss-User-Key", userKey)
            set("Content-Type", "application/json")
        }
    }

    private fun seedTodayFuel() {
        fuelRecordRepository.save(
            FuelRecord(userKey = userKey, fuelDate = today, fuelLevel = 1)
        )
    }

    // ─────────────────────────────────────────────
    //  정책 1: 퀴즈 참여 전제조건 — 오늘 주유 필수
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("정책: 오늘 주유하지 않은 사용자 → FAIL (400, QUIZ_NOT_AVAILABLE)")
    fun `주유하지 않은 사용자는 퀴즈에 참여할 수 없다`() {
        val response = restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = true), headers()), quizResultType
        )

        assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        assertThat(response.body!!.resultType).isEqualTo("FAIL")
        assertThat(response.body!!.error!!.errorCode).isEqualTo("QUIZ_NOT_AVAILABLE")
    }

    // ─────────────────────────────────────────────
    //  정책 2: 정답/오답별 차등 포인트
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("정책: 퀴즈 정답 → SUCCESS, 3포인트 지급")
    fun `퀴즈 정답 시 3포인트가 지급된다`() {
        seedTodayFuel()

        val response = restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = true), headers()), quizResultType
        )

        assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(response.body!!.resultType).isEqualTo("SUCCESS")

        val data = response.body!!.success!!
        assertThat(data.pointsGranted).isEqualTo(3)
        assertThat(data.message).contains("정답")

        // DB 검증
        val records = pointRecordRepository.findAll()
        assertThat(records).hasSize(1)
        assertThat(records[0].points).isEqualTo(3)
        assertThat(records[0].reason).isEqualTo("퀴즈 정답")
    }

    @Test
    @DisplayName("정책: 퀴즈 오답(참여) → SUCCESS, 1포인트 지급")
    fun `퀴즈 오답이어도 참여 포인트 1점이 지급된다`() {
        seedTodayFuel()

        val response = restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = false), headers()), quizResultType
        )

        assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(response.body!!.resultType).isEqualTo("SUCCESS")

        val data = response.body!!.success!!
        assertThat(data.pointsGranted).isEqualTo(1)
        assertThat(data.message).contains("참여")

        val records = pointRecordRepository.findAll()
        assertThat(records).hasSize(1)
        assertThat(records[0].points).isEqualTo(1)
        assertThat(records[0].reason).isEqualTo("퀴즈 참여")
    }

    // ─────────────────────────────────────────────
    //  정책 3: 하루 1회 퀴즈 제한
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("정책: 같은 날 두 번째 퀴즈 시도 → FAIL (400)")
    fun `같은 날 퀴즈를 두 번 완료할 수 없다`() {
        seedTodayFuel()

        // 첫 번째 퀴즈 (성공)
        restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = true), headers()), quizResultType
        )

        // 두 번째 퀴즈 시도 (거부)
        val response = restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = true), headers()), quizResultType
        )

        assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        assertThat(response.body!!.resultType).isEqualTo("FAIL")

        // 포인트 기록은 1건만 존재
        assertThat(pointRecordRepository.findAll()).hasSize(1)
    }

    // ─────────────────────────────────────────────
    //  정책 4: 퀴즈 완료 후 상태 반영
    // ─────────────────────────────────────────────

    @Test
    @DisplayName("정책: 퀴즈 완료 후 상태 조회 → todayQuizDone=true")
    fun `퀴즈 완료 후 상태에 반영된다`() {
        seedTodayFuel()

        restTemplate.exchange(
            "/api/quiz/complete", HttpMethod.POST,
            HttpEntity(QuizRequest(correct = true), headers()), quizResultType
        )

        val statusHeaders = HttpHeaders().apply { set("X-Toss-User-Key", userKey) }
        val status = restTemplate.exchange(
            "/api/fuel/status", HttpMethod.GET,
            HttpEntity<Any>(statusHeaders), fuelStatusType
        )

        assertThat(status.body!!.success!!.todayQuizDone).isTrue()
    }
}
