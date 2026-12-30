package com.kioschool.kioschoolapi.domain.salesrecord.dto

import java.time.LocalDate
import java.time.LocalDateTime

data class HalfHourlyMenuSalesDto(
    val date: LocalDate,
    val menus: List<HalfHourlyMenuSaleDto>
)

/** slots는 그날 첫 주문이 든 칸부터 마지막 주문이 든 칸까지다. */
data class HalfHourlyMenuSaleDto(
    val productId: Long,
    val name: String,
    val slots: List<QuantitySlotDto>
)

data class QuantitySlotDto(
    val startAt: LocalDateTime,
    val quantity: Int
)
