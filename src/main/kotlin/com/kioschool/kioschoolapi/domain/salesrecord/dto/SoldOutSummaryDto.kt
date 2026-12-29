package com.kioschool.kioschoolapi.domain.salesrecord.dto

import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import java.time.LocalDate

/** 패스 없이 보는 품절 요약. missedRevenueAtLeast는 정확한 금액이 아니라 넘은 단계다. */
data class SoldOutSummaryDto(
    val date: LocalDate,
    val soldOutMenuCount: Int,
    val missedRevenueAtLeast: Int?,
    val unavailableReason: UnavailableReason?
)
