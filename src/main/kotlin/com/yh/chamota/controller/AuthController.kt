package com.yh.chamota.controller

import com.yh.chamota.common.ApiResponse
import com.yh.chamota.service.AuthService
import org.springframework.web.bind.annotation.*

@RestController
class AuthController(private val authService: AuthService) {

    data class LoginRequest(val authorizationCode: String, val referrer: String = "DEFAULT")
    data class LoginResponse(val userKey: Long)

    @PostMapping("/api/auth/login")
    fun login(@RequestBody request: LoginRequest): ApiResponse<LoginResponse> {
        val userKey = authService.login(request.authorizationCode, request.referrer)
            ?: return ApiResponse.fail(errorCode = "LOGIN_FAILED", reason = "로그인에 실패했습니다.")

        return ApiResponse.success(LoginResponse(userKey = userKey))
    }
}
