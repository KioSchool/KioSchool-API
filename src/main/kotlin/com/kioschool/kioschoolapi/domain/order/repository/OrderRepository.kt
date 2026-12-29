package com.kioschool.kioschoolapi.domain.order.repository

import com.kioschool.kioschoolapi.domain.order.dto.common.WorkspaceOrderStats
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.entity.OrderSession
import com.kioschool.kioschoolapi.global.common.enums.OrderStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDateTime

@Repository
interface OrderRepository : JpaRepository<Order, Long> {
    @EntityGraph(attributePaths = ["orderProducts", "orderSession"])
    fun findWithDetailsById(id: Long): Order?

    fun findAllByWorkspaceIdAndTableNumber(
        workspaceId: Long,
        tableNumber: Int,
        pageable: Pageable
    ): Page<Order>

    fun findAllByOrderSession(orderSession: OrderSession): List<Order>

    @Query("SELECT o FROM Order o WHERE o.workspace.id = :workspaceId AND o.createdAt >= :start AND o.createdAt < :end AND o.status != com.kioschool.kioschoolapi.global.common.enums.OrderStatus.CANCELLED")
    fun findValidOrders(
        @Param("workspaceId") workspaceId: Long,
        @Param("start") start: LocalDateTime,
        @Param("end") end: LocalDateTime
    ): List<Order>

    @Query("SELECT o.workspace.id, o.createdAt FROM Order o WHERE o.status != com.kioschool.kioschoolapi.global.common.enums.OrderStatus.CANCELLED")
    fun findAllValidOrderWorkspaceIdAndCreatedAt(): List<Array<Any>>

    @Query("SELECT o.createdAt FROM Order o WHERE o.workspace.id = :workspaceId AND o.status != com.kioschool.kioschoolapi.global.common.enums.OrderStatus.CANCELLED")
    fun findValidOrderTimes(@Param("workspaceId") workspaceId: Long): List<LocalDateTime>

    // 행: [orderSessionId, 유효 주문 수, 유효 주문 합계]. 유효 주문이 없는 세션은 행이 없다.
    @Query("""
        SELECT o.orderSession.id, COUNT(o), COALESCE(SUM(o.totalPrice), 0)
        FROM Order o
        WHERE o.orderSession.id IN :orderSessionIds
          AND o.status != com.kioschool.kioschoolapi.global.common.enums.OrderStatus.CANCELLED
        GROUP BY o.orderSession.id
    """)
    fun sumValidOrdersByOrderSessionIds(@Param("orderSessionIds") orderSessionIds: Collection<Long>): List<Array<Any>>

    // 기간 안에 취소 아닌 주문이 있는 주점. daily_order_statistic은 0건 생략과 집계 시점 차이가 있어 쓰지 않는다.
    @Query("""
        SELECT new com.kioschool.kioschoolapi.domain.order.dto.common.WorkspaceOrderStats(
            o.workspace.id, COUNT(o), SUM(o.totalPrice), COUNT(DISTINCT FUNCTION('date', o.createdAt)), MIN(o.createdAt), MAX(o.createdAt)
        )
        FROM Order o
        WHERE o.createdAt >= :start
          AND o.createdAt < :end
          AND o.status != com.kioschool.kioschoolapi.global.common.enums.OrderStatus.CANCELLED
        GROUP BY o.workspace.id
    """)
    fun findWorkspaceOrderStats(
        @Param("start") start: LocalDateTime,
        @Param("end") end: LocalDateTime,
    ): List<WorkspaceOrderStats>

    fun findAllByWorkspaceId(workspaceId: Long): List<Order>

    fun countByStatusAndCreatedAtAfter(status: OrderStatus, createdAt: LocalDateTime): Long

    fun countByCreatedAtAfter(createdAt: LocalDateTime): Long

    fun countByStatusNotAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
        status: OrderStatus,
        start: LocalDateTime,
        end: LocalDateTime
    ): Long
}