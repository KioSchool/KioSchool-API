package com.kioschool.kioschoolapi.domain.festivalpass.dto

import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassHistoryStatus
import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import org.springframework.data.domain.Page
import java.time.LocalDateTime

data class FestivalPassHistoryRowDto(
    val requestId: Long?,
    val passId: Long?,
    val season: String,
    val workspace: FestivalPassWorkspaceDto,
    @field:LogMasked
    val ownerName: String,
    val amount: Int,
    val depositorName: String?,
    @field:LogMasked
    val reportedDepositorName: String?,
    @field:LogMasked
    val bankDepositorName: String?,
    val requestedAt: LocalDateTime?,
    val status: FestivalPassHistoryStatus,
    val handledAt: LocalDateTime,
    @field:LogMasked
    val handledBy: String,
    val reason: String?
)

data class FestivalPassHistoryDto(
    val counts: Map<FestivalPassHistoryStatus, Int>,
    val rows: Page<FestivalPassHistoryRowDto>
)
