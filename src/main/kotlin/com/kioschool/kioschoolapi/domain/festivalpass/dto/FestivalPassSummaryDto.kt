package com.kioschool.kioschoolapi.domain.festivalpass.dto

import java.time.LocalDateTime

/** 오늘 발급 수는 취소한 것을 빼고 센다. freeIssuedTodayCount는 issuedTodayCount에 들어 있다. */
data class FestivalPassSummaryDto(
    val pendingCount: Int,
    val oldestRequestedAt: LocalDateTime?,
    val issuedTodayCount: Int,
    val freeIssuedTodayCount: Int,
    val season: String?,
    val soldCount: Int,
    val revenue: Long
)
