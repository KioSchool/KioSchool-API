package com.kioschool.kioschoolapi.domain.festivalpass.event

import java.time.LocalDate

enum class FestivalPassMailType { ISSUED, ISSUED_FREE, DEPOSIT_NOT_FOUND, REFUNDED, REVOKED }

data class FestivalPassMailEvent(
    val type: FestivalPassMailType,
    val userId: Long,
    val workspaceId: Long,
    val amount: Int,
    val depositorName: String?,
    val expiresOn: LocalDate
)
