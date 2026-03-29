package com.yh.chamota.domain

data class FuelResult(
    val success: Boolean,
    val message: String,
    val fuelLevel: Int,
    val isFullTank: Boolean = false,
    val pointsGranted: Int = 0
)
