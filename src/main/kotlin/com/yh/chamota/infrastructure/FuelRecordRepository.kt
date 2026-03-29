package com.yh.chamota.infrastructure

import com.yh.chamota.domain.FuelRecord
import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDate

interface FuelRecordRepository : JpaRepository<FuelRecord, Long> {
    fun findByUserKeyAndFuelDate(userKey: String, fuelDate: LocalDate): FuelRecord?
    fun countByUserKeyAndIsFullTankTrue(userKey: String): Long
}
