package com.kioschool.kioschoolapi.domain.festival.dto

import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import java.time.LocalDate
import java.time.LocalDateTime

data class FestivalResultDto(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val revenue: Long,
    val orderCount: Int,
    val extraRevenue: ExtraRevenueDto,
    val priceIncrease: PriceIncreaseDto?,
    val bestHour: BestHourDto?
)

/** amount는 같은 수의 테이블을 쓴 보통 주점보다 더 판 금액. 덜 팔았으면 음수다. */
data class ExtraRevenueDto(
    val amount: Long?,
    val workspaceCount: Int,
    val unavailableReason: UnavailableReason?
)

/** revenue는 처음 판 가격보다 올려서 더 받은 돈. */
data class PriceIncreaseDto(val revenue: Long, val menuCount: Int, val firstRaisedOn: LocalDate)

/** 정각부터 다음 정각까지. */
data class BestHourDto(val startAt: LocalDateTime, val revenue: Long, val orderCount: Int)
