package com.kioschool.kioschoolapi.domain.benchmark.service

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMenuSale
import com.kioschool.kioschoolapi.domain.benchmark.entity.MenuPriceBenchmark
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind
import com.kioschool.kioschoolapi.domain.menuname.service.MenuNameDictionary
import com.kioschool.kioschoolapi.global.common.util.median
import com.kioschool.kioschoolapi.global.common.util.quantile
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** 팔린 메뉴를 같은 메뉴끼리 묶어 가격 범위와 팔린 비율을 구한다. */
object MenuPriceCalculator {
    private const val MIN_QUANTITY = 3
    private const val PRICE_RANGE_UNIT = 500
    private const val PRICE_UNIT = 100

    fun calculate(sales: List<BenchmarkMenuSale>, dictionary: MenuNameDictionary): List<MenuPriceBenchmark> {
        val menus = sales.groupBy { listOf(it.workspaceId, it.name, it.price, it.isSet) }.values.map { sameMenu ->
            val sale = sameMenu.first()
            SoldMenu(
                sale.workspaceId, sale.price, sameMenu.sumOf { it.quantity },
                if (sale.isSet) dictionary.setMenu else dictionary.find(sale.name)
            )
        }
        val foodQuantities = menus.filter { it.isFood }
            .groupingBy { it.workspaceId }
            .fold(0L) { sum, menu -> sum + menu.quantity }
        val workspaceCount = menus.distinctBy { it.workspaceId }.size

        return menus.filter { it.group?.comparable == true && it.price > 0 && it.quantity >= MIN_QUANTITY }
            .groupBy { it.group!! }
            .map { (group, groupMenus) -> toBenchmark(group, groupMenus, foodQuantities, workspaceCount) }
    }

    private fun toBenchmark(
        group: MenuGroup,
        menus: List<SoldMenu>,
        foodQuantities: Map<Long, Long>,
        workspaceCount: Int
    ): MenuPriceBenchmark {
        val byWorkspace = menus.groupBy { it.workspaceId }
        val prices = byWorkspace.values.map { ours -> ours.map { it.price.toDouble() }.median() }
        val shares = byWorkspace.map { (workspaceId, ours) ->
            ours.sumOf { it.quantity }.toDouble() / foodQuantities.getValue(workspaceId)
        }

        return MenuPriceBenchmark(
            menuGroupCode = group.code,
            workspaceCount = byWorkspace.size,
            priceP25 = floor(prices.quantile(0.25) / PRICE_RANGE_UNIT).toInt() * PRICE_RANGE_UNIT,
            priceMedian = (prices.median() / PRICE_UNIT).roundToInt() * PRICE_UNIT,
            priceP75 = ceil(prices.quantile(0.75) / PRICE_RANGE_UNIT).toInt() * PRICE_RANGE_UNIT,
            quantityShare = roundToPercent(shares.median()),
            workspaceShare = roundToPercent(byWorkspace.size.toDouble() / workspaceCount)
        )
    }

    private fun roundToPercent(ratio: Double): Double = (ratio * 100).roundToInt() / 100.0

    private class SoldMenu(val workspaceId: Long, val price: Int, val quantity: Long, val group: MenuGroup?) {
        // 규칙으로 모르는 이름은 거의 다 꾸민 음식 이름이다
        val isFood: Boolean = group == null || group.kind == MenuKind.FOOD
    }
}
