package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuPairDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PairedMenuDto
import com.kioschool.kioschoolapi.factory.SampleEntity.SalesItem
import com.kioschool.kioschoolapi.factory.SampleEntity.newSalesOrder
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class MenuPairsCalculatorTest : DescribeSpec({
    val day = LocalDate.of(2027, 5, 20)
    val tofu = SalesItem(11, price = 16_000, name = "두부김치")
    val soup = SalesItem(14, price = 12_000, name = "어묵탕")
    val peach = SalesItem(17, price = 5_000, name = "황도")

    fun orders(vararg items: List<SalesItem>) =
        items.mapIndexed { index, it -> newSalesOrder(index + 1L, day.atTime(19, index), *it.toTypedArray()) }

    it("한 주문에 둘 다 든 건수를 많은 순으로 준다") {
        val pairs = MenuPairsCalculator.calculate(
            orders(
                listOf(soup, tofu, peach), listOf(tofu, soup, peach), listOf(tofu, soup, peach), listOf(tofu, soup), listOf(tofu)
            )
        )

        pairs.orderCount shouldBe 5
        pairs.pairs.map { pair -> pair.orderCount to pair.products.map { it.name } } shouldBe listOf(
            4 to listOf("두부김치", "어묵탕"), 3 to listOf("두부김치", "황도"), 3 to listOf("어묵탕", "황도")
        )
    }

    it("3건이 안 되는 쌍은 뺀다. 한 주문에 같은 메뉴를 두 번 담았어도 한 건이다") {
        MenuPairsCalculator.calculate(orders(listOf(tofu, soup, soup), listOf(tofu, soup))).pairs shouldBe emptyList()
    }

    it("이름과 가격은 마지막으로 팔린 것을 쓴다") {
        val renamed = tofu.copy(price = 14_000, name = "두부김치(할인)")

        MenuPairsCalculator.calculate(orders(listOf(tofu, soup), listOf(tofu, soup), listOf(renamed, soup))).pairs shouldBe
            listOf(
                MenuPairDto(3, listOf(PairedMenuDto(11, "두부김치(할인)", 14_000), PairedMenuDto(14, "어묵탕", 12_000)))
            )
    }
})
