package com.kioschool.kioschoolapi.domain.statistics.dto

import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "30분 단위 주문 건수")
data class OrdersByHalfHour(
    @Schema(description = "영업일 안의 30분 칸 (0 = 09:00~09:30, 47 = 다음 날 08:30~09:00)")
    val halfHour: Int,
    @Schema(description = "해당 칸의 주문 건수")
    val orderCount: Int
)
