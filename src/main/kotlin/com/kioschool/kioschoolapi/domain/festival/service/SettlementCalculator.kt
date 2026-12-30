package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.festival.dto.SettlementItemDto
import com.kioschool.kioschoolapi.domain.festival.dto.SettlementTotalsDto
import com.kioschool.kioschoolapi.domain.festival.enums.SettlementItemKind

object SettlementCalculator {
    fun calculate(
        orderRevenue: Long,
        items: List<SettlementItemDto>,
        reserveAmount: Int,
        memberCount: Int
    ): SettlementTotalsDto {
        val income = orderRevenue + sumOf(items, SettlementItemKind.INCOME)
        val expense = sumOf(items, SettlementItemKind.EXPENSE)
        val remaining = income - expense
        val shared = remaining - reserveAmount
        val canShare = memberCount > 0 && shared > 0

        return SettlementTotalsDto(
            income = income,
            expense = expense,
            remaining = remaining,
            perMember = if (canShare) shared / memberCount else null,
            leftover = if (canShare) shared % memberCount else null
        )
    }

    private fun sumOf(items: List<SettlementItemDto>, kind: SettlementItemKind): Long =
        items.filter { it.kind == kind }.sumOf { it.unitPrice.toLong() * it.quantity }
}
