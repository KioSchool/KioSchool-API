package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.entity.OrderProduct
import com.kioschool.kioschoolapi.domain.salesrecord.dto.HalfHourlyMenuSaleDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.HalfHourlyMenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSaleDayDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSaleDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.QuantitySlotDto
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.common.util.HalfHour
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 메뉴마다 몇 개 팔렸는지 센다. orders는 취소 아닌 주문.
 * 메뉴는 상품 id로 묶고, 이름은 마지막으로 팔린 이름을 쓴다. 세트는 구성품으로 나누지 않고 메뉴 하나로 센다.
 */
object MenuSalesCalculator {
    fun calculate(orders: List<Order>): MenuSalesDto {
        val menus = soldMenus(orders).map { menu ->
            MenuSaleDto(
                productId = menu.productId,
                name = menu.name,
                minPrice = menu.items.minOf { it.productPrice },
                maxPrice = menu.items.maxOf { it.productPrice },
                quantity = menu.quantity,
                revenue = revenueOf(menu.items),
                days = menu.items.groupBy { BusinessDay.of(it.orderedAt) }
                    .map { (date, items) -> MenuSaleDayDto(date, items.sumOf { it.quantity }, revenueOf(items)) }
            )
        }
        return MenuSalesDto(orders.size, menus)
    }

    fun calculateHalfHourly(date: LocalDate, orders: List<Order>): HalfHourlyMenuSalesDto {
        if (orders.isEmpty()) return HalfHourlyMenuSalesDto(date, emptyList())

        val slots = slotsBetween(orders.minOf { it.createdAt!! }, orders.maxOf { it.createdAt!! })
        val menus = soldMenus(orders).map { menu ->
            val itemsBySlot = menu.items.groupBy { HalfHour.startOf(it.orderedAt) }
            HalfHourlyMenuSaleDto(
                productId = menu.productId,
                name = menu.name,
                slots = slots.map { slot -> QuantitySlotDto(slot, itemsBySlot[slot].orEmpty().sumOf { it.quantity }) }
            )
        }
        return HalfHourlyMenuSalesDto(date, menus)
    }

    private fun slotsBetween(first: LocalDateTime, last: LocalDateTime): List<LocalDateTime> =
        generateSequence(HalfHour.startOf(first)) { it.plusMinutes(HalfHour.MINUTES) }
            .takeWhile { it <= last }
            .toList()

    private fun soldMenus(orders: List<Order>): List<SoldMenu> =
        orders.sortedBy { it.createdAt }
            .flatMap { it.orderProducts }
            .groupBy { it.productId }
            .map { (productId, items) -> SoldMenu(productId, items) }
            .sortedWith(compareByDescending<SoldMenu> { it.quantity }.thenBy { it.productId })

    private fun revenueOf(items: List<OrderProduct>): Long = items.sumOf { it.totalPrice.toLong() }

    private val OrderProduct.orderedAt: LocalDateTime get() = order.createdAt!!

    /** items는 팔린 순서. */
    private class SoldMenu(val productId: Long, val items: List<OrderProduct>) {
        val name: String = items.last().productName
        val quantity: Int = items.sumOf { it.quantity }
    }
}
