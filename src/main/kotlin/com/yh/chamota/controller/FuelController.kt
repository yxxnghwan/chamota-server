package com.yh.chamota.controller

import com.yh.chamota.common.ApiResponse
import com.yh.chamota.domain.FuelResult
import com.yh.chamota.domain.FuelStatus
import com.yh.chamota.service.FuelService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
class FuelController(private val fuelService: FuelService) {

    @PostMapping("/api/fuel/fill")
    fun fill(@RequestHeader("X-Toss-User-Key") userKey: String): ResponseEntity<ApiResponse<FuelResult>> {
        val result = fuelService.fill(userKey)
        return if (result.success) {
            ResponseEntity.ok(ApiResponse.success(result))
        } else {
            ResponseEntity.badRequest().body(
                ApiResponse.fail(errorCode = "FUEL_ALREADY_FILLED", reason = result.message)
            )
        }
    }

    @GetMapping("/api/fuel/status")
    fun status(@RequestHeader("X-Toss-User-Key") userKey: String): ResponseEntity<ApiResponse<FuelStatus>> {
        return ResponseEntity.ok(ApiResponse.success(fuelService.getStatus(userKey)))
    }
}
