package com.yh.chamota.infrastructure

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClient

/**
 * 앱인토스 프로모션 API 실 연동 클라이언트
 *
 * 2단계 API:
 * 1. POST /api-partner/v1/apps-in-toss/promotion/execute-promotion/get-key → { key }
 * 2. POST /api-partner/v1/apps-in-toss/promotion/execute-promotion → { promotionCode, key, amount }
 *
 * 인증: x-toss-user-key 헤더
 */
@Component
@Profile("prod")
class TossPromotionClient(
    private val tossApiClient: WebClient,
    @Value("\${toss.promotion.code}") private val promotionCode: String
) : PromotionClient {
    private val log = LoggerFactory.getLogger(TossPromotionClient::class.java)

    override fun grantPoints(userKey: String, amount: Int): Boolean {
        return try {
            // 1단계: key 발급
            val keyResponse = tossApiClient.post()
                .uri("/api-partner/v1/apps-in-toss/promotion/execute-promotion/get-key")
                .header("x-toss-user-key", userKey)
                .retrieve()
                .bodyToMono(Map::class.java)
                .block() ?: throw RuntimeException("get-key 응답 없음")

            val key = keyResponse["key"] as? String
                ?: throw RuntimeException("get-key 응답에 key 없음")

            // 2단계: 프로모션 실행
            tossApiClient.post()
                .uri("/api-partner/v1/apps-in-toss/promotion/execute-promotion")
                .header("x-toss-user-key", userKey)
                .bodyValue(mapOf(
                    "promotionCode" to promotionCode,
                    "key" to key,
                    "amount" to amount
                ))
                .retrieve()
                .bodyToMono(Map::class.java)
                .block()

            log.info("[TossPromotion] 포인트 지급 성공: userKey={}, amount={}", userKey, amount)
            true
        } catch (e: Exception) {
            log.error("[TossPromotion] 포인트 지급 실패: userKey={}, amount={}", userKey, amount, e)
            false
        }
    }
}
