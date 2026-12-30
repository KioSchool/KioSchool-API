package com.kioschool.kioschoolapi.domain.festivalpass.dto

import com.kioschool.kioschoolapi.domain.festival.service.FestivalPosition
import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import java.time.LocalDateTime

/** name은 요청하거나 발급할 때 적어 둔 주점 이름이다. */
data class FestivalPassWorkspaceDto(val id: Long, val name: String)

data class PendingDepositDto(
    val id: Long,
    val season: String,
    val workspace: FestivalPassWorkspaceDto,
    @field:LogMasked
    val ownerName: String,
    val amount: Int,
    val depositorName: String,
    @field:LogMasked
    val reportedDepositorName: String?,
    val requestedAt: LocalDateTime,
    val festival: FestivalPosition?
)
