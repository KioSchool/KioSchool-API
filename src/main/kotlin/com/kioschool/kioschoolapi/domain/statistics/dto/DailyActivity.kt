package com.kioschool.kioschoolapi.domain.statistics.dto

import java.time.LocalDateTime

/** 하루치 주문에서 뽑은 영업 기록. 표본이 모자란 중앙값은 null이다. */
data class DailyActivity(
    val firstOrderAt: LocalDateTime?,
    val lastOrderAt: LocalDateTime?,
    val usedTableCount: Int,
    val soldMenuCount: Int,
    val stayMinutesMedian: Int?,
    val servingMinutesMedian: Int?,
    val ordersByHalfHour: List<OrdersByHalfHour>
)
