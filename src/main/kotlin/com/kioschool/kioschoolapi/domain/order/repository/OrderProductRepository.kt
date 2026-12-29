package com.kioschool.kioschoolapi.domain.order.repository

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMenuSale
import com.kioschool.kioschoolapi.domain.order.dto.common.WorkspaceMenuSales
import com.kioschool.kioschoolapi.domain.order.entity.OrderProduct
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

interface OrderProductRepository : JpaRepository<OrderProduct, Long> {
    @Query("""
        SELECT new com.kioschool.kioschoolapi.domain.order.dto.common.WorkspaceMenuSales(
            o.workspace.id, op.productName, SUM(op.quantity)
        )
        FROM OrderProduct op
        JOIN op.order o
        WHERE o.workspace.id IN :workspaceIds
          AND o.createdAt >= :start
          AND o.createdAt < :end
          AND o.status != com.kioschool.kioschoolapi.global.common.enums.OrderStatus.CANCELLED
          AND op.productPrice > 0
        GROUP BY o.workspace.id, op.productName
    """)
    fun findMenuSales(
        @Param("workspaceIds") workspaceIds: Collection<Long>,
        @Param("start") start: LocalDateTime,
        @Param("end") end: LocalDateTime,
    ): List<WorkspaceMenuSales>

    /** 영업일은 오전 9시에 바뀌므로 9시간을 빼고 날짜를 센다. */
    @Query(
        """
        SELECT new com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMenuSale(
            o.workspace.id, CAST(o.createdAt - 9 HOUR AS LocalDate), op.productName, op.productPrice, op.discountPrice,
            SUM(op.quantity)
        )
        FROM OrderProduct op
        JOIN op.order o
        WHERE o.createdAt >= :start
          AND o.createdAt < :end
          AND o.status != com.kioschool.kioschoolapi.global.common.enums.OrderStatus.CANCELLED
        GROUP BY o.workspace.id, CAST(o.createdAt - 9 HOUR AS LocalDate), op.productName, op.productPrice, op.discountPrice
    """
    )
    fun findBenchmarkMenuSales(
        @Param("start") start: LocalDateTime,
        @Param("end") end: LocalDateTime
    ): List<BenchmarkMenuSale>

    // 세트 서빙 수는 구성품 값으로 계산해 저장하므로, 같은 세트를 동시에 서빙하면 서로의 변경을 못 보고 어긋난다.
    // 부모 행을 잠근 뒤 구성품을 읽게 해서 순서대로 처리한다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select op from OrderProduct op where op.id = :id")
    fun findForUpdateById(@Param("id") id: Long): OrderProduct?
}
