package com.yh.chamota.infrastructure

interface LoginClient {
    fun exchangeCodeForUserKey(authorizationCode: String, referrer: String): Long?
}
