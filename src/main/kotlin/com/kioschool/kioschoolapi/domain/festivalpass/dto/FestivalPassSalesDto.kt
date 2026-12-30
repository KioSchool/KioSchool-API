package com.kioschool.kioschoolapi.domain.festivalpass.dto

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase

data class FestivalPassSalesDto(
    val issuedCount: Int,
    val freeIssuedCount: Int,
    val revenue: Long,
    val refundedCount: Int,
    val medianHandlingMinutes: Int?,
    val handledWithinHourCount: Int,
    val openedWorkspaceCount: Int,
    val requestedCount: Int,
    val byPhase: Map<FestivalPhase, Int>,
    val bySource: Map<String, Int>
)
