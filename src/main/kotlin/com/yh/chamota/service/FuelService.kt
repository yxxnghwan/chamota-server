package com.yh.chamota.service

import com.yh.chamota.domain.FuelRecord
import com.yh.chamota.domain.FuelResult
import com.yh.chamota.domain.FuelStatus
import com.yh.chamota.infrastructure.FuelRecordRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.ZoneId

@Service
class FuelService(
    private val fuelRecordRepository: FuelRecordRepository,
    private val pointGrantService: PointGrantService
) {
    companion object {
        private const val MAX_FUEL = 7
        private val KST = ZoneId.of("Asia/Seoul")
    }

    @Transactional
    fun fill(userKey: String): FuelResult {
        val today = LocalDate.now(KST)
        val existing = fuelRecordRepository.findByUserKeyAndFuelDate(userKey, today)

        if (existing != null) {
            return FuelResult(success = false, message = "오늘 이미 주유했습니다.", fuelLevel = existing.fuelLevel)
        }

        // 어제 기록에서 현재 레벨 가져오기
        val yesterday = today.minusDays(1)
        val prevRecord = fuelRecordRepository.findByUserKeyAndFuelDate(userKey, yesterday)
        val prevLevel = if (prevRecord?.isFullTank == true) 0 else (prevRecord?.fuelLevel ?: 0)

        val newLevel = prevLevel + 1
        val isFullTank = newLevel >= MAX_FUEL

        val record = FuelRecord(
            userKey = userKey,
            fuelDate = today,
            fuelLevel = if (isFullTank) 0 else newLevel,
            isFullTank = isFullTank
        )
        fuelRecordRepository.save(record)

        // 포인트 지급
        val points = if (isFullTank) 10 else 1
        pointGrantService.grantPoints(userKey, points, if (isFullTank) "만탱 보너스" else "일일 주유")

        return FuelResult(
            success = true,
            message = if (isFullTank) "만탱 달성! 보너스 포인트 지급!" else "주유 완료!",
            fuelLevel = record.fuelLevel,
            isFullTank = isFullTank,
            pointsGranted = points
        )
    }

    fun getStatus(userKey: String): FuelStatus {
        val today = LocalDate.now(KST)
        val todayRecord = fuelRecordRepository.findByUserKeyAndFuelDate(userKey, today)
        val totalFullTanks = fuelRecordRepository.countByUserKeyAndIsFullTankTrue(userKey)

        return FuelStatus(
            fuelLevel = todayRecord?.fuelLevel ?: run {
                val yesterday = today.minusDays(1)
                val prev = fuelRecordRepository.findByUserKeyAndFuelDate(userKey, yesterday)
                if (prev?.isFullTank == true) 0 else (prev?.fuelLevel ?: 0)
            },
            todayFueled = todayRecord != null,
            todayQuizDone = todayRecord?.quizCompleted ?: false,
            totalFullTanks = totalFullTanks
        )
    }

    @Transactional
    fun completeQuiz(userKey: String): Boolean {
        val today = LocalDate.now(KST)
        val record = fuelRecordRepository.findByUserKeyAndFuelDate(userKey, today) ?: return false
        if (record.quizCompleted) return false
        record.quizCompleted = true
        fuelRecordRepository.save(record)
        return true
    }
}
