package com.yh.chamota.service

import com.yh.chamota.infrastructure.LoginClient
import org.springframework.stereotype.Service

@Service
class AuthService(private val loginClient: LoginClient) {
    fun login(authorizationCode: String, referrer: String): Long? {
        return loginClient.exchangeCodeForUserKey(authorizationCode, referrer)
    }
}
