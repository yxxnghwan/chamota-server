package com.yh.chamota.infrastructure

import com.yh.chamota.domain.PointRecord
import org.springframework.data.jpa.repository.JpaRepository

interface PointRecordRepository : JpaRepository<PointRecord, Long>
