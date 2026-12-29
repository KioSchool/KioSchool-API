package com.kioschool.kioschoolapi.domain.salesrecord.dto

import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import java.time.LocalDate
import java.time.LocalDateTime

data class SoldOutsDto(val days: List<SoldOutDayDto>)

/** missedRevenue는 계산한 메뉴만 더한 값이다. 하나도 계산하지 못했거나 품절 기록을 남기기 전의 날이면 null이다. */
data class SoldOutDayDto(
    val date: LocalDate,
    val missedRevenue: Long?,
    val items: List<SoldOutItemDto>
)

/**
 * 품절이 여러 번이면 soldOutAt과 resumedAt은 첫 번째 것이고, ordersAfter부터는 모두 더한 값이다.
 * ordersBefore는 마지막 품절 전까지 이 메뉴를 팔고 있던 동안의 주문 수다.
 */
data class SoldOutItemDto(
    val productId: Long,
    val name: String,
    val price: Int,
    val soldOutAt: LocalDateTime,
    val resumedAt: LocalDateTime?,
    val soldQuantity: Int,
    val ordersBefore: Int,
    val ordersBeforeWithMenu: Int,
    val ordersAfter: Int,
    val shortageQuantity: Int?,
    val missedRevenue: Long?,
    val missedSlots: List<MissedSlotDto>,
    val unavailableReason: UnavailableReason?
)

/** 30분 칸에 못 판 개수. 소수 첫째 자리까지다. */
data class MissedSlotDto(
    val startAt: LocalDateTime,
    val quantity: Double
)
