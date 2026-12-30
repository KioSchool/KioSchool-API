package com.kioschool.kioschoolapi.domain.statistics.service

import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.statistics.dto.DailyActivity
import com.kioschool.kioschoolapi.domain.statistics.dto.OrdersByHalfHour
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import java.time.Duration
import java.time.LocalDateTime

object DailyActivityCalculator {
    private const val MIN_SOLD_QUANTITY = 3

    // orders: 하루의 취소 아닌 주문. servedAtByOrderId: 주문 id → 음식이 나간 시각
    fun calculate(orders: List<Order>, servedAtByOrderId: Map<Long, LocalDateTime>): DailyActivity {
        val orderTimes = orders.mapNotNull { it.createdAt }

        return DailyActivity(
            firstOrderAt = orderTimes.minOrNull(),
            lastOrderAt = orderTimes.maxOrNull(),
            usedTableCount = orders.map { it.tableNumber }.distinct().size,
            soldMenuCount = countSoldMenus(orders),
            stayMinutesMedian = medianMinutes(TableUse.from(orders).mapNotNull { it.stay }),
            servingMinutesMedian = medianMinutes(
                orders.mapNotNull { ServedTimeReader.servingTimeOf(it, servedAtByOrderId) }
            ),
            ordersByHalfHour = countByHalfHour(orderTimes)
        )
    }

    /** 직원 호출이나 물티슈처럼 0원인 것은 메뉴로 세지 않는다. */
    private fun countSoldMenus(orders: List<Order>): Int =
        orders.flatMap { it.orderProducts }
            .filter { it.productPrice > 0 }
            .groupBy { it.productId }
            .count { (_, items) -> items.sumOf { it.quantity } >= MIN_SOLD_QUANTITY }

    private fun medianMinutes(durations: List<Duration>): Int? =
        if (durations.size < MIN_DURATION_COUNT) null else durations.medianMinutes()

    private fun countByHalfHour(orderTimes: List<LocalDateTime>): List<OrdersByHalfHour> =
        orderTimes.groupingBy { halfHourOf(it) }
            .eachCount()
            .map { (halfHour, count) -> OrdersByHalfHour(halfHour, count) }
            .sortedBy { it.halfHour }

    private fun halfHourOf(orderedAt: LocalDateTime): Int {
        val openedAt = BusinessDay.startOf(BusinessDay.of(orderedAt))
        return (Duration.between(openedAt, orderedAt).toMinutes() / 30).toInt()
    }
}
