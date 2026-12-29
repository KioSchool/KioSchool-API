package com.kioschool.kioschoolapi.domain.festival.dto

import java.time.LocalDate

data class OperatingDaysDto(val days: List<OperatingDayDto>)

/** planned는 운영자가 적은 날. 주문이 없던 날은 totalOrders와 totalRevenue가 null이다. */
data class OperatingDayDto(
    val date: LocalDate,
    val planned: Boolean,
    val totalOrders: Int?,
    val totalRevenue: Long?
)
