package com.kioschool.kioschoolapi.domain.festivalpass.event

import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import java.time.LocalDate

enum class FestivalPassMailType { ISSUED, ISSUED_FREE, DEPOSIT_NOT_FOUND, REFUNDED, PASS_REFUNDED, REVOKED }

data class FestivalPassMailEvent(
    val type: FestivalPassMailType,
    val userId: Long,
    val workspaceId: Long,
    val amount: Int,
    val depositorName: String?,
    val expiresOn: LocalDate,
    // 입금 없음 메일에만 싣는다
    @field:LogMasked
    val reportedDepositorName: String? = null
)
