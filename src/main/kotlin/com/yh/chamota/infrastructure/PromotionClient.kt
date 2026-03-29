package com.yh.chamota.infrastructure

interface PromotionClient {
    fun grantPoints(userKey: String, amount: Int): Boolean
}
