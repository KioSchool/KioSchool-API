package com.kioschool.kioschoolapi.domain.salesrecord.dto

import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import java.time.LocalDate
import java.time.LocalDateTime

data class ServingTimesDto(
    val date: LocalDate,
    val medianMinutes: Int?,
    val orderCount: Int,
    val hours: List<HourlyServingTimeDto>,
    val unavailableReason: UnavailableReason?
)

data class HourlyServingTimeDto(
    val startAt: LocalDateTime,
    val medianMinutes: Int,
    val orderCount: Int
)
