package com.kioschool.kioschoolapi.domain.festival.dto

import java.time.LocalDate

data class OperatingDaysDto(val days: List<OperatingDayDto>)

/** planned는 운영자가 적은 날. totalOrders와 totalRevenue는 주문이 없던 날과 통계 줄이 아직 없는 날(앞으로 올 날, 오늘, 09:05 전의 어제)에 null이다. */
data class OperatingDayDto(
    val date: LocalDate,
    val planned: Boolean,
    val totalOrders: Int?,
    val totalRevenue: Long?
)
