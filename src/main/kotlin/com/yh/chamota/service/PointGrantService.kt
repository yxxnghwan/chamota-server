package com.yh.chamota.service

import com.yh.chamota.domain.PointRecord
import com.yh.chamota.infrastructure.PointRecordRepository
import com.yh.chamota.infrastructure.PromotionClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PointGrantService(
    private val promotionClient: PromotionClient,
    private val pointRecordRepository: PointRecordRepository
) {
    @Transactional
    fun grantPoints(userKey: String, points: Int, reason: String): Boolean {
        val success = promotionClient.grantPoints(userKey, points)
        pointRecordRepository.save(
            PointRecord(userKey = userKey, points = points, reason = reason, success = success)
        )
        return success
    }
}
