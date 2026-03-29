package com.yh.chamota.controller

import com.yh.chamota.common.ApiResponse
import com.yh.chamota.domain.QuizResult
import com.yh.chamota.service.FuelService
import com.yh.chamota.service.PointGrantService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
class QuizController(
    private val fuelService: FuelService,
    private val pointGrantService: PointGrantService
) {

    data class QuizRequest(val correct: Boolean)

    @PostMapping("/api/quiz/complete")
    fun complete(
        @RequestHeader("X-Toss-User-Key") userKey: String,
        @RequestBody request: QuizRequest
    ): ResponseEntity<ApiResponse<QuizResult>> {
        val completed = fuelService.completeQuiz(userKey)
        if (!completed) {
            return ResponseEntity.badRequest().body(
                ApiResponse.fail(errorCode = "QUIZ_NOT_AVAILABLE", reason = "퀴즈를 완료할 수 없습니다.")
            )
        }

        val points = if (request.correct) 3 else 1
        val reason = if (request.correct) "퀴즈 정답" else "퀴즈 참여"
        pointGrantService.grantPoints(userKey, points, reason)

        return ResponseEntity.ok(
            ApiResponse.success(
                QuizResult(
                    pointsGranted = points,
                    message = if (request.correct) "정답! 토스 포인트 +${points}" else "토스 포인트 +${points} 참여 포인트"
                )
            )
        )
    }
}
