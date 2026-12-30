package com.kioschool.kioschoolapi.domain.festival.service

import com.kioschool.kioschoolapi.domain.benchmark.benchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkGroup
import com.kioschool.kioschoolapi.domain.festival.dto.BestHourDto
import com.kioschool.kioschoolapi.domain.festival.dto.ExtraRevenueDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalSource
import com.kioschool.kioschoolapi.domain.festival.dto.PriceIncreaseDto
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.factory.SampleEntity.SalesItem
import com.kioschool.kioschoolapi.factory.SampleEntity.newSalesOrder
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalDateTime

class FestivalResultCalculatorTest : DescribeSpec({
    val date = LocalDate.of(2027, 5, 20)
    val festival = FestivalDto(
        startDate = date,
        endDate = date.plusDays(1),
        source = FestivalSource.PLANNED,
        phase = FestivalPhase.ENDED,
        days = listOf(FestivalDayDto(date, 2, true), FestivalDayDto(date.plusDays(1), 1, true))
    )

    /** 테이블마다 하루 5만 원을 판 다른 주점들. */
    fun otherWorkspaces(count: Int, revenuePerTable: Long = 50_000): List<BenchmarkDay> =
        (1..count).map { benchmarkDay(100L + it, date.minusYears(1), usedTableCount = 10, totalRevenue = revenuePerTable * 10) }

    fun order(at: LocalDateTime, vararg items: SalesItem, tableNumber: Int = 1): Order =
        newSalesOrder(1, at, *items, tableNumber = tableNumber)

    fun calculate(orders: List<Order>, days: List<BenchmarkDay> = otherWorkspaces(10)) =
        FestivalResultCalculator.calculate(festival, orders, BenchmarkGroup(BenchmarkGroupCode.ALL_TIME, days), 1L)

    describe("매출과 주문") {
        it("기간의 주문을 모두 더한다") {
            val result = calculate(
                listOf(
                    order(date.atTime(19, 0), SalesItem(11, quantity = 2, price = 16_000)),
                    order(date.plusDays(1).atTime(20, 0), SalesItem(12, price = 5_000))
                )
            )

            result.startDate shouldBe date
            result.endDate shouldBe date.plusDays(1)
            result.revenue shouldBe 37_000
            result.orderCount shouldBe 2
        }
    }

    describe("더 판 금액") {
        // 첫날 테이블 두 개, 둘째 날 한 개를 써서 보통 주점이면 세 테이블 × 5만 원 = 15만 원
        val orders = listOf(
            order(date.atTime(19, 0), SalesItem(11, price = 100_000), tableNumber = 1),
            order(date.atTime(20, 0), SalesItem(11, price = 60_000), tableNumber = 1),
            order(date.atTime(20, 0), SalesItem(11, price = 30_000), tableNumber = 2),
            order(date.plusDays(1).atTime(20, 0), SalesItem(11, price = 10_000), tableNumber = 1)
        )

        it("우리가 쓴 테이블만큼 보통 주점이 팔았을 금액을 뺀다") {
            calculate(orders).extraRevenue shouldBe ExtraRevenueDto(50_000, 10, null)
        }

        it("보통보다 덜 팔았으면 음수 그대로 준다") {
            calculate(orders, otherWorkspaces(10, revenuePerTable = 80_000)).extraRevenue.amount shouldBe -40_000
        }

        it("우리 기록은 주점 수에만 넣고 보통 금액에는 넣지 않는다") {
            val ours = benchmarkDay(1L, date, usedTableCount = 3, totalRevenue = 9_000_000)

            calculate(orders, otherWorkspaces(9) + ours).extraRevenue shouldBe ExtraRevenueDto(50_000, 10, null)
        }

        it("비교할 주점이 10곳이 안 되면 금액을 주지 않는다") {
            calculate(orders, otherWorkspaces(9)).extraRevenue shouldBe
                ExtraRevenueDto(null, 9, UnavailableReason.NOT_ENOUGH_PEERS)
        }

        it("주문이 없으면 금액을 주지 않는다") {
            calculate(emptyList()).extraRevenue shouldBe ExtraRevenueDto(null, 10, UnavailableReason.NO_ORDERS)
        }
    }

    describe("가격을 올려 더 받은 돈") {
        it("처음 판 가격보다 오른 만큼만 더한다") {
            val result = calculate(
                listOf(
                    order(date.atTime(19, 0), SalesItem(11, price = 16_000), SalesItem(12, price = 5_000)),
                    order(date.plusDays(1).atTime(19, 0), SalesItem(11, quantity = 3, price = 18_000)),
                    order(date.plusDays(1).atTime(20, 0), SalesItem(12, quantity = 2, price = 4_000))
                )
            )

            result.priceIncrease shouldBe PriceIncreaseDto(6_000, 1, date.plusDays(1))
        }

        it("시각이 뒤섞여 있어도 먼저 판 가격과 견준다") {
            val result = calculate(
                listOf(
                    order(date.atTime(21, 0), SalesItem(11, price = 18_000)),
                    order(date.atTime(19, 0), SalesItem(11, price = 16_000))
                )
            )

            result.priceIncrease shouldBe PriceIncreaseDto(2_000, 1, date)
        }

        it("0원으로 팔던 것은 처음 가격으로 보지 않는다") {
            val result = calculate(
                listOf(
                    order(date.atTime(19, 0), SalesItem(11, price = 0)),
                    order(date.atTime(20, 0), SalesItem(11, price = 16_000))
                )
            )

            result.priceIncrease shouldBe null
        }

        it("올린 적이 없으면 null이다") {
            calculate(listOf(order(date.atTime(19, 0), SalesItem(11)))).priceIncrease shouldBe null
        }
    }

    describe("가장 많이 판 한 시간") {
        it("정각부터 다음 정각까지 매출이 가장 큰 시간을 준다") {
            val result = calculate(
                listOf(
                    order(date.atTime(19, 59), SalesItem(11, price = 30_000)),
                    order(date.plusDays(1).atTime(20, 0), SalesItem(11, price = 20_000)),
                    order(date.plusDays(1).atTime(20, 59), SalesItem(11, price = 15_000))
                )
            )

            result.bestHour shouldBe BestHourDto(date.plusDays(1).atTime(20, 0), 35_000, 2)
        }

        it("매출이 같으면 먼저인 시간을 준다") {
            val result = calculate(
                listOf(order(date.atTime(21, 0), SalesItem(11)), order(date.atTime(19, 0), SalesItem(11)))
            )

            result.bestHour?.startAt shouldBe date.atTime(19, 0)
        }

        it("주문이 없으면 null이다") {
            calculate(emptyList()).bestHour shouldBe null
        }
    }
})
