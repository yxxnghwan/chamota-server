package com.yh.chamota.domain

data class FuelStatus(
    val fuelLevel: Int,
    val todayFueled: Boolean,
    val todayQuizDone: Boolean,
    val totalFullTanks: Long
)
