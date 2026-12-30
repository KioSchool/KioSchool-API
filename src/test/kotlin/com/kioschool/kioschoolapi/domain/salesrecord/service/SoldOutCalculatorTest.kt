package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeLog
import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeTargetType
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MissedSlotDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutDayDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutItemDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutSummaryDto
import com.kioschool.kioschoolapi.factory.SampleEntity.SalesItem
import com.kioschool.kioschoolapi.factory.SampleEntity.newSalesOrder
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalDateTime

class SoldOutCalculatorTest : DescribeSpec({
    val day = LocalDate.of(2027, 5, 20)
    val soldOutAt = day.atTime(21, 45)
    val tofu = 11L
    val tea = 14L

    fun log(productId: Long, at: LocalDateTime, before: String, after: String) =
        ChangeLog(1, ChangeTargetType.PRODUCT, productId, "status", before, after).apply { createdAt = at }

    fun soldOut(at: LocalDateTime = soldOutAt, productId: Long = tofu) = log(productId, at, "SELLING", "SOLD_OUT")
    fun resumed(at: LocalDateTime, productId: Long = tofu) = log(productId, at, "SOLD_OUT", "SELLING")

    // 19:00부터 2분마다 50건. 그중 23건에 두부김치가 있고 두 건은 2개씩이라 모두 25개다
    val ordersBefore = (0 until 50).map { index ->
        val items = listOfNotNull(
            SalesItem(tea, 1, 3_000, "보리차"),
            if (index < 23) SalesItem(tofu, if (index < 2) 2 else 1, 16_000, "두부김치") else null
        )
        newSalesOrder(index + 1L, day.atTime(19, 0).plusMinutes(index * 2L), *items.toTypedArray())
    }

    // 품절 뒤 22건. 21시 30분 칸에 4건, 22시 칸에 18건
    val ordersAfter = (0 until 22).map { index ->
        val at = if (index < 4) soldOutAt.plusMinutes(index + 1L) else day.atTime(22, 0).plusMinutes(index - 4L)
        newSalesOrder(100L + index, at, SalesItem(tea, 1, 3_000, "보리차"))
    }
    val orders = ordersBefore + ordersAfter

    fun items(orders: List<Order>, vararg logs: ChangeLog): List<SoldOutItemDto> =
        SoldOutCalculator.calculate(day, orders, logs.toList()).items

    describe("calculate") {
        it("품절 뒤 들어온 주문으로 못 판 개수와 금액을 계산한다") {
            SoldOutCalculator.calculate(day, orders, listOf(soldOut())) shouldBe SoldOutDayDto(
                date = day,
                missedRevenue = 129_536,
                items = listOf(
                    SoldOutItemDto(
                        productId = tofu,
                        name = "두부김치",
                        price = 16_000,
                        soldOutAt = soldOutAt,
                        resumedAt = null,
                        soldQuantity = 25,
                        ordersBefore = 50,
                        ordersBeforeWithMenu = 23,
                        ordersAfter = 22,
                        shortageQuantity = 8,
                        missedRevenue = 129_536,
                        missedSlots = listOf(
                            MissedSlotDto(day.atTime(21, 30), 1.5),
                            MissedSlotDto(day.atTime(22, 0), 6.6)
                        ),
                        unavailableReason = null
                    )
                )
            )
        }

        it("다시 팔기 시작하면 그 사이 주문만 센다") {
            val item = items(orders, soldOut(), resumed(day.atTime(22, 2))).single()

            item.ordersAfter shouldBe 6
            item.resumedAt shouldBe day.atTime(22, 2)
        }

        it("두 번 품절이면 두 구간을 더하고 시각은 첫 구간을 쓴다") {
            val item = items(
                orders,
                soldOut(), resumed(day.atTime(21, 48)),
                soldOut(day.atTime(22, 10)), resumed(day.atTime(22, 15))
            ).single()

            // 21:46, 21:47과 22:10~22:14
            item.ordersAfter shouldBe 7
            // 21:45 전 50건과, 다시 판 동안의 21:48, 21:49, 22:00~22:09
            item.ordersBefore shouldBe 62
            item.soldOutAt shouldBe soldOutAt
            item.resumedAt shouldBe day.atTime(21, 48)
        }

        it("품절인 동안 주문이 없으면 세지 않는다") {
            val afterLastOrder = day.atTime(23, 30)

            items(orders, soldOut(afterLastOrder), soldOut(afterLastOrder, tea)).shouldBeEmpty()
        }

        it("잘못 눌렀다 바로 되돌린 것은 건너뛴다") {
            val mistake = day.atTime(19, 1)

            val item = items(
                orders,
                soldOut(mistake), resumed(mistake.plusSeconds(2)),
                soldOut(mistake.plusSeconds(3)), resumed(mistake.plusSeconds(4)),
                soldOut()
            ).single()

            item.soldOutAt shouldBe soldOutAt
            item.ordersBefore shouldBe 50
        }

        it("품절을 누르고 숨겨도 다시 팔 때까지 품절이다") {
            val item = items(
                orders,
                soldOut(), log(tofu, soldOutAt.plusMinutes(1), "SOLD_OUT", "HIDDEN")
            ).single()

            item.ordersAfter shouldBe 22
            item.resumedAt shouldBe null
        }

        it("숨기기만 한 메뉴는 품절이 아니다") {
            items(orders, log(tofu, soldOutAt, "SELLING", "HIDDEN")).shouldBeEmpty()
        }

        it("숨겨 둔 동안 들어온 주문은 품절 전 주문에서 뺀다") {
            // 19:00~19:18의 10건
            val item = items(
                orders,
                log(tofu, day.atTime(18, 0), "SELLING", "HIDDEN"),
                log(tofu, day.atTime(19, 19), "HIDDEN", "SELLING"),
                soldOut()
            ).single()

            item.ordersBefore shouldBe 40
            item.ordersBeforeWithMenu shouldBe 13
        }

        it("어제부터 품절이면 다시 팔기 시작한 때부터 센다") {
            val item = items(orders, resumed(day.atTime(19, 19)), soldOut()).single()

            item.soldOutAt shouldBe soldOutAt
            item.ordersBefore shouldBe 40
            item.ordersAfter shouldBe 22
        }

        it("어제부터 품절이던 메뉴를 다시 팔기만 했으면 오늘 품절이 아니다") {
            items(orders, resumed(day.atTime(19, 19))).shouldBeEmpty()
        }

        it("그날 팔린 적 없는 메뉴는 뺀다") {
            items(orders, soldOut(productId = 99)).shouldBeEmpty()
        }

        it("품절 전 주문이 10건이 안 되면 개수와 금액을 계산하지 않는다") {
            val day9 = SoldOutCalculator.calculate(day, ordersBefore.take(9) + ordersAfter, listOf(soldOut()))
            val item = day9.items.single()

            item.ordersBefore shouldBe 9
            item.ordersAfter shouldBe 22
            item.shortageQuantity shouldBe null
            item.missedRevenue shouldBe null
            item.missedSlots.shouldBeEmpty()
            item.unavailableReason shouldBe UnavailableReason.NOT_ENOUGH_RECORDS
            day9.missedRevenue shouldBe null
        }

        it("품절 전 주문이 10건이면 계산한다") {
            items(ordersBefore.take(10) + ordersAfter, soldOut()).single().shortageQuantity shouldBe 18
        }

        it("이름과 가격은 그날 마지막으로 팔린 값이다") {
            val renamed = newSalesOrder(60, day.atTime(21, 40), SalesItem(tofu, 1, 14_000, "두부김치(할인)"))

            val item = items(orders + renamed, soldOut()).single()

            item.name shouldBe "두부김치(할인)"
            item.price shouldBe 14_000
        }

        it("못 판 금액이 큰 순으로 준다") {
            val items = items(orders, soldOut(productId = tea), soldOut())

            items.map { it.productId } shouldBe listOf(tofu, tea)
        }

        it("계산하지 못한 메뉴는 뒤에 두고 아는 금액만 더한다") {
            // 어묵탕은 6건 뒤에 품절되어 기록이 모자란다
            val teaOut = soldOut(day.atTime(19, 11), tea)

            val soldOutDay = SoldOutCalculator.calculate(day, orders, listOf(teaOut, soldOut()))

            soldOutDay.items.map { it.productId } shouldBe listOf(tofu, tea)
            soldOutDay.items.map { it.missedRevenue } shouldBe listOf(129_536L, null)
            soldOutDay.missedRevenue shouldBe 129_536
        }

        it("일찍 잠깐 품절됐어도 마지막 품절 전까지 판 기록으로 계산한다") {
            // 19:09~19:11 사이 19:10 주문 하나만 뺀다
            val item = items(orders, soldOut(day.atTime(19, 9)), resumed(day.atTime(19, 11)), soldOut()).single()

            item.soldOutAt shouldBe day.atTime(19, 9)
            item.ordersBefore shouldBe 49
            item.ordersBeforeWithMenu shouldBe 22
            item.ordersAfter shouldBe 23
            item.shortageQuantity shouldBe 8
        }

        it("품절 기록을 남기기 전의 날은 금액을 모른다") {
            val firstRecorded = LocalDate.of(2026, 10, 10)

            SoldOutCalculator.calculate(firstRecorded, orders, emptyList()).missedRevenue shouldBe 0
            SoldOutCalculator.calculate(firstRecorded.minusDays(1), orders, emptyList()).missedRevenue shouldBe null
        }

        it("품절이 없으면 0원이다") {
            SoldOutCalculator.calculate(day, orders, emptyList()) shouldBe SoldOutDayDto(day, 0, emptyList())
        }
    }

    describe("summarize") {
        val item = items(orders, soldOut()).single()

        fun summary(missedRevenue: Long?, menuCount: Int = 1): SoldOutSummaryDto =
            SoldOutCalculator.summarize(SoldOutDayDto(day, missedRevenue, List(menuCount) { item }), orderCount = 72)

        it("정확한 금액 대신 넘은 단계만 준다") {
            summary(129_536) shouldBe SoldOutSummaryDto(day, 1, 100_000, null)
        }

        it("단계를 딱 채우면 넘은 것으로 본다") {
            summary(30_000, menuCount = 2) shouldBe SoldOutSummaryDto(day, 2, 30_000, null)
        }

        it("1만 원이 안 되면 금액이 없다") {
            summary(9_999) shouldBe SoldOutSummaryDto(day, 1, null, null)
        }

        it("가장 높은 단계는 50만 원이다") {
            summary(1_200_000).missedRevenueAtLeast shouldBe 500_000
        }

        it("모든 메뉴를 계산할 수 없으면 까닭을 준다") {
            summary(null, menuCount = 2) shouldBe
                SoldOutSummaryDto(day, 2, null, UnavailableReason.NOT_ENOUGH_RECORDS)
        }

        it("품절이 없으면 0개다") {
            summary(0, menuCount = 0) shouldBe SoldOutSummaryDto(day, 0, null, null)
        }

        it("주문이 없던 날이면 까닭을 준다") {
            SoldOutCalculator.summarize(SoldOutDayDto(day, 0, emptyList()), orderCount = 0) shouldBe
                SoldOutSummaryDto(day, 0, null, UnavailableReason.NO_ORDERS)
        }
    }
})
