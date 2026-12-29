package com.kioschool.kioschoolapi.domain.statistics.service

import com.kioschool.kioschoolapi.domain.order.entity.GhostType
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.statistics.dto.DailyActivity
import com.kioschool.kioschoolapi.domain.statistics.dto.OrdersByHalfHour
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.roundToInt

object DailyActivityCalculator {
    private const val MIN_SOLD_QUANTITY = 3
    private const val MIN_SAMPLE_SIZE = 10

    // 마지막 주문에서 이보다 늦게 끝낸 이용은 종료를 잊었다가 누른 것으로 본다
    private val MAX_END_DELAY = Duration.ofMinutes(120)

    // 누르자마자 나간 것으로 찍었거나 한참 뒤에 몰아서 찍은 값을 뺀다
    private val SERVING_TIME_RANGE = Duration.ofMinutes(1)..Duration.ofMinutes(90)

    // orders: 하루의 취소 아닌 주문. servedAtByOrderId: 주문 id → 음식이 나간 시각
    fun calculate(orders: List<Order>, servedAtByOrderId: Map<Long, LocalDateTime>): DailyActivity {
        val orderTimes = orders.mapNotNull { it.createdAt }

        return DailyActivity(
            firstOrderAt = orderTimes.minOrNull(),
            lastOrderAt = orderTimes.maxOrNull(),
            usedTableCount = orders.map { it.tableNumber }.distinct().size,
            soldMenuCount = countSoldMenus(orders),
            stayMinutesMedian = medianMinutes(stayTimes(orders)),
            servingMinutesMedian = medianMinutes(servingTimes(orders, servedAtByOrderId)),
            ordersByHalfHour = countByHalfHour(orderTimes)
        )
    }

    /** 직원 호출이나 물티슈처럼 0원인 것은 메뉴로 세지 않는다. */
    private fun countSoldMenus(orders: List<Order>): Int =
        orders.flatMap { it.orderProducts }
            .filter { it.productPrice > 0 }
            .groupBy { it.productId }
            .count { (_, items) -> items.sumOf { it.quantity } >= MIN_SOLD_QUANTITY }

    // 직접 끝낸 이용의 머문 시간. 배치는 마지막 주문 시각으로 닫으므로 endAt이 마지막 주문보다 늦어야 한다
    private fun stayTimes(orders: List<Order>): List<Duration> =
        orders.filter { it.orderSession != null }
            .groupBy { it.orderSession!!.id }
            .values
            .mapNotNull { sessionOrders ->
                val session = sessionOrders.first().orderSession!!
                val lastOrderAt = sessionOrders.mapNotNull { it.createdAt }.maxOrNull() ?: return@mapNotNull null
                val startAt = session.createdAt ?: return@mapNotNull null
                val endAt = session.endAt ?: return@mapNotNull null

                val endedByHand = session.ghostType == GhostType.NONE &&
                    endAt > lastOrderAt && endAt <= lastOrderAt.plus(MAX_END_DELAY)
                if (endedByHand) Duration.between(startAt, endAt) else null
            }

    private fun servingTimes(orders: List<Order>, servedAtByOrderId: Map<Long, LocalDateTime>): List<Duration> =
        orders.mapNotNull { order ->
            val orderedAt = order.createdAt ?: return@mapNotNull null
            val servedAt = servedAtByOrderId[order.id] ?: return@mapNotNull null
            Duration.between(orderedAt, servedAt).takeIf { it in SERVING_TIME_RANGE }
        }

    // 초 단위로 중앙값을 구한 뒤 마지막에 분으로 반올림한다
    private fun medianMinutes(durations: List<Duration>): Int? {
        if (durations.size < MIN_SAMPLE_SIZE) return null

        val seconds = durations.map { it.seconds }.sorted()
        // 홀수 개면 두 위치가 같은 값을 가리킨다
        val median = (seconds[(seconds.size - 1) / 2] + seconds[seconds.size / 2]) / 2.0
        return (median / 60).roundToInt()
    }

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
