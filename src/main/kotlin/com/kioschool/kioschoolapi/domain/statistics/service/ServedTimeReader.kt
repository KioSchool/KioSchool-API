package com.kioschool.kioschoolapi.domain.statistics.service

import com.kioschool.kioschoolapi.domain.changelog.repository.ChangeLogRepository
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.global.common.enums.OrderStatus
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

@Component
class ServedTimeReader(
    private val changeLogRepository: ChangeLogRepository
) {
    /** 주문 id → 음식이 나간 시각. 지금 SERVED인 주문만 센다. orders는 date 하루의 주문. */
    fun findServedTimes(workspaceId: Long, date: LocalDate, orders: List<Order>): Map<Long, LocalDateTime> {
        val servedOrders = orders.filter { it.status == OrderStatus.SERVED }
        if (servedOrders.isEmpty()) return emptyMap()

        // 마감 직전 주문은 영업일이 끝난 뒤에 나갈 수 있다. 기록이 오름차순이라 마지막 값이 남는다
        val loggedAt = changeLogRepository.findOrderServedLogs(
            workspaceId,
            BusinessDay.startOf(date),
            BusinessDay.endOf(date).plus(SERVING_TIME_RANGE.endInclusive)
        ).associate { it.targetId to it.createdAt!! }

        return servedOrders
            .mapNotNull { order ->
                val servedAt = loggedAt[order.id] ?: order.updatedAt.takeIf { date < CHANGE_LOG_FIRST_FULL_DAY }
                servedAt?.let { order.id to it }
            }
            .toMap()
    }

    companion object {
        // change_log는 2026-10-09 밤부터 쌓였다. 그 전 영업일은 updatedAt으로 대신한다
        private val CHANGE_LOG_FIRST_FULL_DAY = LocalDate.of(2026, 10, 10)

        // 누르자마자 나간 것으로 찍었거나 한참 뒤에 몰아서 찍은 값을 뺀다
        private val SERVING_TIME_RANGE = Duration.ofMinutes(1)..Duration.ofMinutes(90)

        /** 주문하고 음식이 나갈 때까지 걸린 시간. 믿을 수 없는 값이면 null. */
        fun servingTimeOf(order: Order, servedAtByOrderId: Map<Long, LocalDateTime>): Duration? {
            val orderedAt = order.createdAt ?: return null
            val servedAt = servedAtByOrderId[order.id] ?: return null
            return Duration.between(orderedAt, servedAt).takeIf { it in SERVING_TIME_RANGE }
        }
    }
}
