package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkGroup
import com.kioschool.kioschoolapi.domain.festival.dto.BestHourDto
import com.kioschool.kioschoolapi.domain.festival.dto.ExtraRevenueDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalResultDto
import com.kioschool.kioschoolapi.domain.festival.dto.PriceIncreaseDto
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.common.util.median
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

object FestivalResultCalculator {
    /**
     * @param orders 축제 기간의 취소 아닌 주문
     * @param allTime 지금까지 모든 주점. 우리가 들어 있어도 된다
     */
    fun calculate(
        festival: FestivalDto,
        orders: List<Order>,
        allTime: BenchmarkGroup,
        workspaceId: Long
    ): FestivalResultDto {
        val sortedOrders = orders.sortedBy { it.createdAt }
        return FestivalResultDto(
            startDate = festival.startDate,
            endDate = festival.endDate,
            revenue = revenueOf(orders),
            orderCount = orders.size,
            extraRevenue = extraRevenueOf(orders, allTime, workspaceId),
            priceIncrease = priceIncreaseOf(sortedOrders),
            bestHour = bestHourOf(sortedOrders)
        )
    }

    /** 우리 매출 − 다른 주점이 테이블 하나로 하루에 판 금액의 가운데 값 × 우리가 쓴 테이블 합계 */
    private fun extraRevenueOf(orders: List<Order>, allTime: BenchmarkGroup, workspaceId: Long): ExtraRevenueDto {
        val unavailableReason = when {
            orders.isEmpty() -> UnavailableReason.NO_ORDERS
            !allTime.hasEnoughWorkspaces -> UnavailableReason.NOT_ENOUGH_PEERS
            else -> null
        }
        if (unavailableReason != null) return ExtraRevenueDto(null, allTime.workspaceCount, unavailableReason)

        val usualRevenuePerTable = allTime.daysByOtherWorkspace(workspaceId)
            .map { days -> days.sumOf { it.totalRevenue }.toDouble() / days.sumOf { it.usedTableCount } }
            .median()
        val usedTables = orders.distinctBy { BusinessDay.of(it.createdAt!!) to it.tableNumber }.size
        val amount = revenueOf(orders) - (usualRevenuePerTable * usedTables).roundToLong()
        return ExtraRevenueDto(amount, allTime.workspaceCount, null)
    }

    private fun priceIncreaseOf(sortedOrders: List<Order>): PriceIncreaseDto? {
        // 메뉴마다 (처음 판 가격보다 더 받은 금액, 올려 받은 날)
        val increases = sortedOrders.flatMap { it.orderProducts }
            .filter { it.productPrice > 0 }
            .groupBy { it.productId }
            .mapNotNull { (_, items) ->
                val firstPrice = items.first().productPrice
                val raised = items.filter { it.productPrice > firstPrice }
                if (raised.isEmpty()) null
                else raised.sumOf { (it.productPrice - firstPrice).toLong() * it.quantity } to
                    BusinessDay.of(raised.first().order.createdAt!!)
            }
        if (increases.isEmpty()) return null

        return PriceIncreaseDto(
            revenue = increases.sumOf { it.first },
            menuCount = increases.size,
            firstRaisedOn = increases.minOf { it.second }
        )
    }

    private fun bestHourOf(sortedOrders: List<Order>): BestHourDto? =
        sortedOrders.groupBy { it.createdAt!!.truncatedTo(ChronoUnit.HOURS) }
            .map { (startAt, orders) -> BestHourDto(startAt, revenueOf(orders), orders.size) }
            .maxByOrNull { it.revenue }

    private fun revenueOf(orders: List<Order>): Long = orders.sumOf { it.totalPrice.toLong() }
}
