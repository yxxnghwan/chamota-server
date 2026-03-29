package com.yh.chamota.common

import com.fasterxml.jackson.annotation.JsonInclude

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ApiResponse<T>(
    val resultType: String,
    val success: T? = null,
    val error: ApiError? = null
) {
    companion object {
        fun <T> success(data: T): ApiResponse<T> {
            return ApiResponse(resultType = "SUCCESS", success = data)
        }

        fun <T> fail(
            errorCode: String,
            reason: String,
            errorType: Int = 0,
            title: String? = null,
            data: Map<String, Any>? = null
        ): ApiResponse<T> {
            return ApiResponse(
                resultType = "FAIL",
                error = ApiError(
                    errorType = errorType,
                    errorCode = errorCode,
                    reason = reason,
                    title = title,
                    data = data
                )
            )
        }
    }
}

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ApiError(
    val errorType: Int = 0,
    val errorCode: String,
    val reason: String,
    val title: String? = null,
    val data: Map<String, Any>? = null
)
