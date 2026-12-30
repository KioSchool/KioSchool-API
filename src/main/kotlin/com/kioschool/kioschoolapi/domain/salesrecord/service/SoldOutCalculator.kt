package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeLog
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MissedSlotDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutDayDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutItemDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutSummaryDto
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import com.kioschool.kioschoolapi.global.common.util.HalfHour
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * 품절로 못 판 개수와 금액.
 * 못 판 개수 = 품절 뒤 주문 수 × 품절 전 그 메뉴가 든 주문의 비율 × 0.8
 */
object SoldOutCalculator {
    private const val MIN_ORDERS_BEFORE = 10

    // 비율을 그대로 쓰면 많이 팔리는 메뉴를 20%쯤 많게 잡는다
    private const val CORRECTION = 0.8

    // 상품 상태를 바꾼 기록은 이 영업일부터 온전히 남아 있다. 그 전 날은 품절이 없었는지 알 수 없다
    private val FIRST_RECORDED_DATE = LocalDate.of(2026, 10, 10)

    private val MISSED_REVENUE_STEPS =
        listOf(10_000, 30_000, 50_000, 100_000, 200_000, 300_000, 500_000)

    /**
     * @param orders 그날의 취소 아닌 주문
     * @param statusLogs 그날 상품 상태가 바뀐 기록. 시각 순
     */
    fun calculate(date: LocalDate, orders: List<Order>, statusLogs: List<ChangeLog>): SoldOutDayDto {
        val sortedOrders = orders.sortedBy { it.createdAt }
        val items = statusLogs.groupBy { it.targetId }
            .mapNotNull { (productId, logs) -> itemOf(productId, sortedOrders, ProductStatusTimeline(logs)) }
            .sortedWith(compareByDescending<SoldOutItemDto> { it.missedRevenue ?: -1L }.thenBy { it.soldOutAt })

        return SoldOutDayDto(date = date, missedRevenue = missedRevenueOf(date, items), items = items)
    }

    /** 정확한 금액을 보내면 못 판 개수를 거꾸로 계산할 수 있어 넘은 단계만 준다. */
    fun summarize(day: SoldOutDayDto, orderCount: Int) = SoldOutSummaryDto(
        date = day.date,
        soldOutMenuCount = day.items.size,
        missedRevenueAtLeast = MISSED_REVENUE_STEPS.lastOrNull { it <= (day.missedRevenue ?: 0) },
        unavailableReason = when {
            orderCount == 0 -> UnavailableReason.NO_ORDERS
            day.missedRevenue == null -> UnavailableReason.NOT_ENOUGH_RECORDS
            else -> null
        }
    )

    private fun missedRevenueOf(date: LocalDate, items: List<SoldOutItemDto>): Long? {
        val missedRevenues = items.mapNotNull { it.missedRevenue }
        val unknown = date < FIRST_RECORDED_DATE || (items.isNotEmpty() && missedRevenues.isEmpty())
        return if (unknown) null else missedRevenues.sum()
    }

    private fun itemOf(productId: Long, orders: List<Order>, timeline: ProductStatusTimeline): SoldOutItemDto? {
        val soldItems = orders.flatMap { it.orderProducts }.filter { it.productId == productId }
        val lastSold = soldItems.lastOrNull() ?: return null

        // 마감하면서 모두 품절로 돌렸거나 잘못 눌렀다 되돌린 것처럼, 그 사이 주문이 없으면 못 판 것도 없다
        val periods = timeline.soldOutPeriods().filter { period -> orders.any { it.createdAt!! in period } }
        val first = periods.firstOrNull() ?: return null

        // 일찍 잠깐 품절됐던 메뉴도 비율을 알 수 있게, 마지막 품절 전까지 팔고 있던 동안의 주문을 모두 본다
        val lastSoldOutAt = periods.last().soldOutAt
        val before = orders.filter { it.createdAt!! < lastSoldOutAt && timeline.isSellingAt(it.createdAt!!) }
        val beforeWithMenu = before.count { order -> order.orderProducts.any { it.productId == productId } }
        val after = orders.filter { order -> periods.any { order.createdAt!! in it } }

        val enoughRecords = before.size >= MIN_ORDERS_BEFORE
        val missedPerOrder = if (enoughRecords) CORRECTION * beforeWithMenu / before.size else 0.0
        val missedQuantity = after.size * missedPerOrder

        return SoldOutItemDto(
            productId = productId,
            name = lastSold.productName,
            price = lastSold.productPrice,
            soldOutAt = first.soldOutAt,
            resumedAt = first.resumedAt,
            soldQuantity = soldItems.sumOf { it.quantity },
            ordersBefore = before.size,
            ordersBeforeWithMenu = beforeWithMenu,
            ordersAfter = after.size,
            shortageQuantity = if (enoughRecords) missedQuantity.roundToInt() else null,
            missedRevenue = if (enoughRecords) (missedQuantity * lastSold.productPrice).roundToLong() else null,
            missedSlots = if (enoughRecords) missedSlots(after, missedPerOrder) else emptyList(),
            unavailableReason = if (enoughRecords) null else UnavailableReason.NOT_ENOUGH_RECORDS
        )
    }

    private fun missedSlots(ordersAfter: List<Order>, missedPerOrder: Double): List<MissedSlotDto> =
        ordersAfter.groupBy { HalfHour.startOf(it.createdAt!!) }
            .map { (slot, orders) -> MissedSlotDto(slot, (orders.size * missedPerOrder * 10).roundToInt() / 10.0) }
}
