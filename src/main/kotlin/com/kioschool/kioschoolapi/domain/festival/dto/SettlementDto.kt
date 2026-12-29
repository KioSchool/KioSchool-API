package com.kioschool.kioschoolapi.domain.festival.dto

import com.kioschool.kioschoolapi.domain.festival.entity.FestivalSettlementItem
import com.kioschool.kioschoolapi.domain.festival.enums.SettlementItemKind
import com.kioschool.kioschoolapi.global.logging.annotation.LogMasked
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.PositiveOrZero
import jakarta.validation.constraints.Size
import java.time.LocalDate

/** version은 저장한 적이 없으면 0. */
data class SettlementDto(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val version: Int,
    val orderRevenue: Long,
    val items: List<SettlementItemDto>,
    val reserveAmount: Int,
    val memberCount: Int,
    @LogMasked
    val memo: String,
    val totals: SettlementTotalsDto
)

data class SettlementItemDto(
    val kind: SettlementItemKind,
    // 정산할 사람 이름을 적는 주점이 있을 수 있다
    @LogMasked
    @field:Size(max = 50)
    val name: String,
    @field:PositiveOrZero
    @field:Max(100_000_000)
    val unitPrice: Int,
    @field:PositiveOrZero
    @field:Max(100_000)
    val quantity: Int
) {
    companion object {
        fun of(item: FestivalSettlementItem) = SettlementItemDto(item.kind, item.name, item.unitPrice, item.quantity)
    }
}

/** 나눌 돈이나 사람이 없으면 perMember와 leftover가 null. */
data class SettlementTotalsDto(
    val income: Long,
    val expense: Long,
    val remaining: Long,
    val perMember: Long?,
    val leftover: Long?
)
