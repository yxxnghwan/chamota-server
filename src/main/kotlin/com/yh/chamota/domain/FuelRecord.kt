package com.yh.chamota.domain

import jakarta.persistence.*
import java.time.LocalDate
import java.time.LocalDateTime

@Entity
@Table(
    name = "fuel_records",
    uniqueConstraints = [UniqueConstraint(columnNames = ["userKey", "fuelDate"])]
)
class FuelRecord(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(nullable = false)
    val userKey: String,

    @Column(nullable = false)
    val fuelDate: LocalDate,

    @Column(nullable = false)
    var fuelLevel: Int = 0,

    @Column(nullable = false)
    var isFullTank: Boolean = false,

    @Column(nullable = false)
    var quizCompleted: Boolean = false,

    @Column(nullable = false)
    val createdAt: LocalDateTime = LocalDateTime.now()
)
