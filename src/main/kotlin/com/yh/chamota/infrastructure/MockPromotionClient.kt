package com.yh.chamota.infrastructure

import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

@Component
@Profile("local", "dev")
class MockPromotionClient : PromotionClient {
    private val log = LoggerFactory.getLogger(MockPromotionClient::class.java)

    override fun grantPoints(userKey: String, amount: Int): Boolean {
        log.info("[MockPromotion] userKey={}, amount={}", userKey, amount)
        return true
    }
}
