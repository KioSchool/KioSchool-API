package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuPairDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuPairsDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PairedMenuDto

/** 한 주문에 함께 담긴 메뉴를 둘씩 센다. */
object MenuPairsCalculator {
    private const val MIN_ORDER_COUNT = 3

    /** orders는 취소 아닌 주문. */
    fun calculate(orders: List<Order>): MenuPairsDto {
        // 이름과 가격은 마지막으로 팔린 것을 쓴다
        val menus = orders.sortedBy { it.createdAt }
            .flatMap { it.orderProducts }
            .associate { it.productId to PairedMenuDto(it.productId, it.productName, it.productPrice) }

        val pairs = orders.flatMap { order -> pairsOf(order.orderProducts.map { it.productId }.distinct().sorted()) }
            .groupingBy { it }
            .eachCount()
            .filterValues { it >= MIN_ORDER_COUNT }
            .toList()
            .sortedWith(compareByDescending<Pair<Pair<Long, Long>, Int>> { it.second }.thenBy { it.first.first }.thenBy { it.first.second })
            .map { (pair, orderCount) -> MenuPairDto(orderCount, pair.toList().map(menus::getValue)) }

        return MenuPairsDto(orders.size, pairs)
    }

    private fun pairsOf(productIds: List<Long>): List<Pair<Long, Long>> =
        productIds.flatMapIndexed { index, first -> productIds.drop(index + 1).map { first to it } }
}
