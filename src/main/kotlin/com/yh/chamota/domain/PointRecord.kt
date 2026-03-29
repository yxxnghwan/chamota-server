package com.yh.chamota.domain

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "point_records")
class PointRecord(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
    val userKey: String,
    val points: Int,
    val reason: String,
    val success: Boolean,
    val grantedAt: LocalDateTime = LocalDateTime.now()
)
