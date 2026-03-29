package com.yh.chamota.infrastructure

import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

/**
 * 로컬 개발용 Mock 로그인 클라이언트
 * 인가 코드를 해시하여 테스트용 userKey 생성
 */
@Component
@Profile("local", "dev")
class MockLoginClient : LoginClient {
    private val log = LoggerFactory.getLogger(MockLoginClient::class.java)

    override fun exchangeCodeForUserKey(authorizationCode: String, referrer: String): Long {
        val mockUserKey = authorizationCode.hashCode().toLong().let { if (it < 0) -it else it }
        log.info("[MockLogin] userKey={} (code={})", mockUserKey, authorizationCode)
        return mockUserKey
    }
}
