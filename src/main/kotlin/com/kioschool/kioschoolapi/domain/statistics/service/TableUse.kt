package com.kioschool.kioschoolapi.domain.statistics.service

import com.kioschool.kioschoolapi.domain.order.entity.GhostType
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.entity.OrderSession
import java.time.Duration
import java.time.LocalDateTime

/** 주문을 받은 테이블 이용 하나. */
class TableUse(private val session: OrderSession, orders: List<Order>) {
    val tableNumber: Int get() = session.tableNumber
    val startAt: LocalDateTime = session.createdAt!!
    private val lastOrderAt: LocalDateTime = orders.maxOf { it.createdAt!! }

    val isGhost: Boolean get() = session.ghostType != GhostType.NONE

    /** 운영진이 사용 종료를 누른 시각. 배치는 마지막 주문 시각으로 닫으므로 그보다 늦어야 직접 누른 것이다. */
    val endedByHandAt: LocalDateTime? =
        session.endAt?.takeIf { !isGhost && it > lastOrderAt && it <= lastOrderAt.plus(MAX_END_DELAY) }

    /** 직접 끝낸 이용의 머문 시간. */
    val stay: Duration? = endedByHandAt?.let { Duration.between(startAt, it) }

    /** 아직 자리에 앉아 있다. 마지막 주문이 오래됐으면 종료를 잊은 것으로 본다. */
    fun isOngoing(now: LocalDateTime): Boolean =
        session.endAt == null && now <= lastOrderAt.plus(MAX_END_DELAY)

    /** 자리를 쓴 마지막 시각. 종료를 잊었거나 배치가 닫았으면 마지막 주문까지만 안다. */
    fun usedUntil(now: LocalDateTime): LocalDateTime =
        endedByHandAt ?: if (isOngoing(now)) now else maxOf(startAt, lastOrderAt)

    companion object {
        // 마지막 주문에서 이보다 늦게 끝낸 이용은 종료를 잊었다가 누른 것으로 본다
        private val MAX_END_DELAY = Duration.ofMinutes(120)

        /** orders는 취소 아닌 주문. */
        fun from(orders: List<Order>): List<TableUse> =
            orders.filter { it.orderSession?.createdAt != null }
                .groupBy { it.orderSession!!.id }
                .values
                .map { TableUse(it.first().orderSession!!, it) }
    }
}
