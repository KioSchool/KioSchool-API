package com.kioschool.kioschoolapi.domain.festivalpass.dto

import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassStatus
import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * season, price, regularPrice, expiresOn은 지금 파는 시즌의 값이라 파는 시즌이 없으면 null이다.
 * issuedSeasons는 파는 시즌과 상관없이 취소하지 않은 패스의 시즌 전부다.
 */
data class FestivalPassDto(
    val season: String?,
    val status: FestivalPassStatus,
    val price: Int?,
    val regularPrice: Int?,
    val expiresOn: LocalDate?,
    val issuedAt: LocalDateTime?,
    val issuedSeasons: List<String>,
    val request: FestivalPassRequestDto?
)

data class FestivalPassRequestDto(
    val id: Long,
    val workspaceId: Long,
    val amount: Int,
    val depositorName: String,
    @field:LogMasked
    val reportedDepositorName: String?,
    val requestedAt: LocalDateTime,
    val lastSubmittedAt: LocalDateTime,
    val overdue: Boolean
) {
    companion object {
        fun of(request: FestivalPassRequest, overdue: Boolean) = FestivalPassRequestDto(
            id = request.id,
            workspaceId = request.workspaceId,
            amount = request.amount,
            depositorName = request.depositorName,
            reportedDepositorName = request.reportedDepositorName,
            requestedAt = request.requestedAt,
            lastSubmittedAt = request.lastSubmittedAt,
            overdue = overdue
        )
    }
}
