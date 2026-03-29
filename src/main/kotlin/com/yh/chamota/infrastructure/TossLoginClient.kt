package com.yh.chamota.infrastructure

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClient

/**
 * 토스 로그인 OAuth2 클라이언트
 *
 * 1. authorizationCode로 AccessToken 발급
 *    POST /api-partner/v1/apps-in-toss/user/oauth2/generate-token
 *
 * 2. AccessToken으로 사용자 정보 조회
 *    GET /api-partner/v1/apps-in-toss/user/oauth2/login-me
 *    → userKey 반환
 */
@Component
@Profile("prod")
class TossLoginClient(
    private val tossApiClient: WebClient,
    @Value("\${toss.app.client-id:}") private val clientId: String
) : LoginClient {
    private val log = LoggerFactory.getLogger(TossLoginClient::class.java)

    override fun exchangeCodeForUserKey(authorizationCode: String, referrer: String): Long? {
        return try {
            // 1단계: AccessToken 발급
            val tokenResponse = tossApiClient.post()
                .uri("/api-partner/v1/apps-in-toss/user/oauth2/generate-token")
                .bodyValue(mapOf(
                    "authorizationCode" to authorizationCode,
                    "referrer" to referrer
                ))
                .retrieve()
                .bodyToMono(Map::class.java)
                .block() ?: throw RuntimeException("토큰 발급 응답 없음")

            val accessToken = tokenResponse["accessToken"] as? String
                ?: throw RuntimeException("accessToken 없음")

            // 2단계: 사용자 정보 조회
            val userResponse = tossApiClient.get()
                .uri("/api-partner/v1/apps-in-toss/user/oauth2/login-me")
                .header("Authorization", "Bearer $accessToken")
                .retrieve()
                .bodyToMono(Map::class.java)
                .block() ?: throw RuntimeException("사용자 조회 응답 없음")

            val userKey = (userResponse["userKey"] as? Number)?.toLong()
                ?: throw RuntimeException("userKey 없음")

            log.info("[TossLogin] 로그인 성공: userKey={}", userKey)
            userKey
        } catch (e: Exception) {
            log.error("[TossLogin] 로그인 실패: code={}", authorizationCode, e)
            null
        }
    }
}
