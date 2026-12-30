package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSaleDayDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSaleDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.QuantitySlotDto
import com.kioschool.kioschoolapi.factory.SampleEntity.SalesItem
import com.kioschool.kioschoolapi.factory.SampleEntity.newSalesOrder
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class MenuSalesCalculatorTest : DescribeSpec({
    val day = LocalDate.of(2027, 5, 20)

    describe("calculate") {
        it("많이 팔린 순으로 개수와 매출을 더한다") {
            val sales = MenuSalesCalculator.calculate(
                listOf(
                    newSalesOrder(1, day.atTime(19, 0), SalesItem(14, 1, 12_000, "어묵탕"), SalesItem(11, 2, 16_000, "두부김치")),
                    newSalesOrder(2, day.atTime(20, 0), SalesItem(11, 1, 16_000, "두부김치"))
                )
            )

            sales shouldBe MenuSalesDto(
                orderCount = 2,
                menus = listOf(
                    MenuSaleDto(11, "두부김치", 16_000, 16_000, 3, 48_000, listOf(MenuSaleDayDto(day, 3, 48_000))),
                    MenuSaleDto(14, "어묵탕", 12_000, 12_000, 1, 12_000, listOf(MenuSaleDayDto(day, 1, 12_000)))
                )
            )
        }

        it("이름과 가격을 바꾼 메뉴는 한 줄로 묶고 마지막 이름을 쓴다") {
            val sales = MenuSalesCalculator.calculate(
                listOf(
                    newSalesOrder(2, day.atTime(20, 0), SalesItem(11, 1, 14_000, "두부김치(할인)")),
                    newSalesOrder(1, day.atTime(19, 0), SalesItem(11, 1, 16_000, "두부김치"))
                )
            )

            sales.menus.single() shouldBe
                MenuSaleDto(11, "두부김치(할인)", 14_000, 16_000, 2, 30_000, listOf(MenuSaleDayDto(day, 2, 30_000)))
        }

        it("날마다 나누고 자정을 넘긴 주문은 전날에 넣는다") {
            val sales = MenuSalesCalculator.calculate(
                listOf(
                    newSalesOrder(1, day.atTime(23, 0), SalesItem(11, 2)),
                    newSalesOrder(2, day.plusDays(1).atTime(1, 0), SalesItem(11, 1)),
                    newSalesOrder(3, day.plusDays(1).atTime(19, 0), SalesItem(11, 4))
                )
            )

            sales.menus.single().days shouldBe
                listOf(MenuSaleDayDto(day, 3, 3000), MenuSaleDayDto(day.plusDays(1), 4, 4000))
        }

        it("주문이 없으면 비어 있다") {
            MenuSalesCalculator.calculate(emptyList()) shouldBe MenuSalesDto(0, emptyList())
        }
    }

    describe("calculateHalfHourly") {
        it("첫 주문이 든 칸부터 마지막 주문이 든 칸까지 주고 안 팔린 칸은 0이다") {
            val sales = MenuSalesCalculator.calculateHalfHourly(
                day,
                listOf(
                    newSalesOrder(1, day.atTime(18, 46), SalesItem(11, 2)),
                    newSalesOrder(2, day.atTime(20, 5), SalesItem(11, 1), SalesItem(14, 1))
                )
            )

            sales.date shouldBe day
            sales.menus.map { it.productId } shouldBe listOf(11L, 14L)
            sales.menus.first().slots shouldBe listOf(
                QuantitySlotDto(day.atTime(18, 30), 2),
                QuantitySlotDto(day.atTime(19, 0), 0),
                QuantitySlotDto(day.atTime(19, 30), 0),
                QuantitySlotDto(day.atTime(20, 0), 1)
            )
            sales.menus.last().slots.map { it.quantity } shouldBe listOf(0, 0, 0, 1)
        }

        it("자정을 넘겨도 이어진다") {
            val sales = MenuSalesCalculator.calculateHalfHourly(
                day,
                listOf(
                    newSalesOrder(1, day.atTime(23, 30), SalesItem(11)),
                    newSalesOrder(2, day.plusDays(1).atTime(0, 10), SalesItem(11))
                )
            )

            sales.menus.single().slots.map { it.startAt } shouldBe
                listOf(day.atTime(23, 30), day.plusDays(1).atTime(0, 0))
        }

        it("주문이 없으면 비어 있다") {
            MenuSalesCalculator.calculateHalfHourly(day, emptyList()).menus shouldBe emptyList()
        }
    }
})
