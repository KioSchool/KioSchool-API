package com.kioschool.kioschoolapi.domain.statistics.service

import com.kioschool.kioschoolapi.domain.changelog.repository.ChangeLogRepository
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.order.repository.OrderSessionRepository
import com.kioschool.kioschoolapi.domain.statistics.dto.*
import com.kioschool.kioschoolapi.domain.statistics.entity.DailyOrderStatistic
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceRepository
import com.kioschool.kioschoolapi.global.common.enums.OrderStatus
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

@Component
class StatisticsCalculator(
    private val orderRepository: OrderRepository,
    private val orderSessionRepository: OrderSessionRepository,
    private val dailyOrderStatisticRepository: DailyOrderStatisticRepository,
    private val workspaceRepository: WorkspaceRepository,
    private val changeLogRepository: ChangeLogRepository
) {
    companion object {
        // change_log는 2026-10-09 밤부터 쌓였다. 그 전 영업일은 updatedAt으로 대신한다
        private val CHANGE_LOG_FIRST_FULL_DAY = LocalDate.of(2026, 10, 10)
    }

    fun calculate(workspaceId: Long, referenceDate: LocalDate): DailyOrderStatistic {
        val workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow { IllegalArgumentException("Workspace not found") }
        
        val start = referenceDate.atTime(9, 0)
        val end = referenceDate.plusDays(1).atTime(9, 0)
        
        val orders = orderRepository.findValidOrders(workspaceId, start, end)
        val sessions = orderSessionRepository.findAllByWorkspaceIdAndCreatedAtBetween(workspaceId, start, end)
        
        val totalRevenue = orders.sumOf { it.totalPrice.toLong() }
        val totalSalesVolume = orders.flatMap { it.orderProducts }.sumOf { it.quantity }
        val totalOrders = orders.size
        
        val averageOrderAmount = if (totalOrders > 0) (totalRevenue / totalOrders).toInt() else 0
        
        val totalSessions = sessions.size
        val averageOrdersPerTable = if (totalSessions > 0) totalOrders.toDouble() / totalSessions else 0.0
        
        val endedSessions = sessions.filter { it.endAt != null }
        val averageStayTimeMinutes = if (endedSessions.isNotEmpty()) {
            endedSessions.map { Duration.between(it.createdAt, it.endAt).toMinutes() }.average()
        } else {
            0.0
        }
        
        val distinctTables = sessions.map { it.tableNumber }.distinct().size
        val tableTurnoverRate = if (distinctTables > 0) totalSessions.toDouble() / distinctTables else 0.0

        val salesByHour = orders.groupBy { it.createdAt!!.hour }
            .map { (hour, hourOrders) ->
                SalesByHour(
                    hour = hour,
                    orderCount = hourOrders.size,
                    revenue = hourOrders.sumOf { o -> o.totalPrice.toLong() }
                )
            }.sortedBy { if (it.hour >= 9) it.hour else it.hour + 24 }

        val allProducts = orders.flatMap { it.orderProducts }
        val byQuantity = allProducts.groupBy { it.productId }
            .map { (id, items) -> PopularProductItem(id, items.first().productName, items.sumOf { it.quantity }.toDouble()) }
            .sortedByDescending { it.value }
            
        val byRevenue = allProducts.groupBy { it.productId }
            .map { (id, items) -> PopularProductItem(id, items.first().productName, items.sumOf { it.totalPrice }.toDouble()) }
            .sortedByDescending { it.value }

        val productSessions = mutableMapOf<Long, MutableSet<Long>>()
        val productReorders = mutableMapOf<Long, MutableSet<Long>>()
        
        orders.filter { it.orderSession != null }.forEach { order ->
            val sessionId = order.orderSession!!.id
            order.orderProducts.forEach { op ->
                productSessions.getOrPut(op.productId) { mutableSetOf() }.add(sessionId)
            }
        }
        
        val sessionOrderProducts = orders.filter { it.orderSession != null }
            .groupBy { it.orderSession!!.id }

        sessionOrderProducts.forEach { (sessionId, sOrders) ->
            val productQtys = sOrders.flatMap { it.orderProducts }.groupBy { it.productId }.mapValues { it.value.sumOf { op -> op.quantity } }
            productQtys.forEach { (productId, qty) ->
                if (qty > 1) { // Same product ordered multiple times in the same session
                    productReorders.getOrPut(productId) { mutableSetOf() }.add(sessionId)
                }
            }
        }

        val byReorderRate = productSessions.keys.map { productId ->
            val total = productSessions[productId]?.size ?: 0
            val reorders = productReorders[productId]?.size ?: 0
            val rate = if (total > 0) (reorders.toDouble() / total) * 100 else 0.0
            val name = allProducts.firstOrNull { it.productId == productId }?.productName ?: "Unknown"
            PopularProductItem(productId, name, rate)
        }.sortedByDescending { it.value }

        val previousDayStats = dailyOrderStatisticRepository.findByWorkspaceIdAndReferenceDate(workspaceId, referenceDate.minusDays(1))
        
        val previousDayComparison = if (previousDayStats.isPresent) {
            val it = previousDayStats.get()
            val growthRate = if (it.totalRevenue > 0) {
                ((totalRevenue - it.totalRevenue).toDouble() / it.totalRevenue) * 100
            } else 0.0
            PreviousDayComparison(growthRate, totalOrders - it.totalOrders)
        } else {
            val prevStart = referenceDate.minusDays(1).atTime(9, 0)
            val prevEnd = referenceDate.atTime(9, 0)
            val prevOrders = orderRepository.findValidOrders(workspaceId, prevStart, prevEnd)
            
            if (prevOrders.isEmpty()) {
                null
            } else {
                val prevTotalRevenue = prevOrders.sumOf { it.totalPrice.toLong() }
                val prevTotalOrders = prevOrders.size
                
                val growthRate = if (prevTotalRevenue > 0) {
                    ((totalRevenue - prevTotalRevenue).toDouble() / prevTotalRevenue) * 100
                } else 0.0
                PreviousDayComparison(growthRate, totalOrders - prevTotalOrders)
            }
        }

        val result = DailyOrderStatistic(
            workspace = workspace,
            referenceDate = referenceDate,
            totalSalesVolume = totalSalesVolume,
            totalRevenue = totalRevenue,
            averageOrderAmount = averageOrderAmount,
            totalOrders = totalOrders,
            averageOrdersPerTable = averageOrdersPerTable,
            tableTurnoverRate = tableTurnoverRate,
            averageStayTimeMinutes = averageStayTimeMinutes,
            previousDayComparison = previousDayComparison,
            salesByHour = salesByHour,
            popularProducts = PopularProducts(byQuantity, byReorderRate, byRevenue)
        )
        result.applyActivity(activityOf(workspaceId, referenceDate, orders))
        
        return result
    }

    fun calculateActivity(workspaceId: Long, referenceDate: LocalDate): DailyActivity {
        val orders = orderRepository.findValidOrders(
            workspaceId,
            BusinessDay.startOf(referenceDate),
            BusinessDay.endOf(referenceDate)
        )
        return activityOf(workspaceId, referenceDate, orders)
    }

    private fun activityOf(workspaceId: Long, referenceDate: LocalDate, orders: List<Order>): DailyActivity =
        DailyActivityCalculator.calculate(orders, findServedTimes(workspaceId, referenceDate, orders))

    // 주문 id → 음식이 나간 시각. 지금 SERVED인 주문만 센다
    private fun findServedTimes(
        workspaceId: Long,
        referenceDate: LocalDate,
        orders: List<Order>
    ): Map<Long, LocalDateTime> {
        val servedOrders = orders.filter { it.status == OrderStatus.SERVED }
        if (servedOrders.isEmpty()) return emptyMap()

        // 마감 직전 주문은 영업일이 끝난 뒤에 나갈 수 있다. 기록이 오름차순이라 마지막 값이 남는다
        val loggedAt = changeLogRepository.findOrderServedLogs(
            workspaceId,
            BusinessDay.startOf(referenceDate),
            BusinessDay.endOf(referenceDate).plusMinutes(90)
        ).associate { it.targetId to it.createdAt!! }

        return servedOrders
            .mapNotNull { order ->
                val servedAt = loggedAt[order.id]
                    ?: order.updatedAt.takeIf { referenceDate < CHANGE_LOG_FIRST_FULL_DAY }
                servedAt?.let { order.id to it }
            }
            .toMap()
    }
}
