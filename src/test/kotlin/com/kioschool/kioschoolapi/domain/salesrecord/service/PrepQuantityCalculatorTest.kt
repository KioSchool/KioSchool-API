package com.kioschool.kioschoolapi.domain.salesrecord.service

import com.kioschool.kioschoolapi.domain.benchmark.benchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkGroup
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.salesrecord.dto.LastBusinessDayEstimateDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepBaseDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepMenuDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepQuantitiesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepQuantityRequest
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SimilarTablesEstimateDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutItemDto
import com.kioschool.kioschoolapi.domain.salesrecord.enums.ExpectedOrdersBasis
import com.kioschool.kioschoolapi.factory.SampleEntity.SalesItem
import com.kioschool.kioschoolapi.factory.SampleEntity.newSalesOrder
import com.kioschool.kioschoolapi.global.common.enums.UnavailableReason
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalDateTime

class PrepQuantityCalculatorTest : DescribeSpec({
    val yesterday = LocalDate.of(2027, 5, 20)
    val today = yesterday.plusDays(1)
    val workspaceId = 1L
    val tofu = 11L
    val tea = 14L

    fun salesItem(productId: Long, quantity: Int = 1) =
        if (productId == tofu) SalesItem(tofu, quantity, 16_000, "두부김치") else SalesItem(tea, quantity, 3_000, "보리차")

    // 18:46부터 밤 10시 전까지 52건, 그 뒤 23:35까지 20건. 두부김치는 25건에 하나씩
    val orderTimes = (0 until 52).map { yesterday.atTime(18, 46).plusSeconds(it * 222L) } +
        (0 until 19).map { yesterday.atTime(22, 5).plusMinutes(it * 4L) } +
        yesterday.atTime(23, 35)
    val orders = orderTimes.mapIndexed { index, at ->
        newSalesOrder(index + 1L, at, if (index < 25) salesItem(tofu) else salesItem(tea))
    }

    fun soldOut(shortageQuantity: Int?) = SoldOutItemDto(
        productId = tofu,
        name = "두부김치",
        price = 16_000,
        soldOutAt = yesterday.atTime(21, 45),
        resumedAt = null,
        soldQuantity = 25,
        ordersBefore = 50,
        ordersBeforeWithMenu = 23,
        ordersAfter = 22,
        shortageQuantity = shortageQuantity,
        missedRevenue = null,
        missedSlots = emptyList(),
        unavailableReason = null
    )

    fun base(orders: List<Order>, shortageQuantity: Int? = 8, closed: Boolean = true) =
        PrepBase(yesterday, closed, orders, listOf(soldOut(shortageQuantity)))

    // 하루 80건, 18:30~24:00
    val peerDays = (101L..112L).map { benchmarkDay(it, LocalDate.of(2026, 10, 1)) }

    fun groupOf(days: List<BenchmarkDay>) = BenchmarkGroup(BenchmarkGroupCode.SIMILAR_TABLES, days)

    fun calculate(
        openAt: LocalDateTime? = null,
        closeAt: LocalDateTime? = null,
        expectedOrders: Int? = null,
        base: PrepBase? = base(orders),
        similarTables: BenchmarkGroup = groupOf(peerDays),
        isLastDay: Boolean = false
    ): PrepQuantitiesDto = PrepQuantityCalculator.calculate(
        PrepQuantityRequest(today, openAt, closeAt, expectedOrders), base, similarTables, workspaceId, isLastDay
    )

    fun PrepQuantitiesDto.recommended(productId: Long) =
        menus.single { it.productId == productId }.recommendedQuantity

    describe("예상 주문 수") {
        it("어제와 같은 시간이면 어제 주문 수로 계산한다") {
            calculate() shouldBe PrepQuantitiesDto(
                date = today,
                openAt = today.atTime(18, 30),
                closeAt = today.plusDays(1).atTime(0, 0),
                expectedOrders = 72,
                expectedOrdersBasis = ExpectedOrdersBasis.LAST_BUSINESS_DAY,
                estimates = PrepQuantitiesDto.Estimates(
                    LastBusinessDayEstimateDto(72, null),
                    SimilarTablesEstimateDto(BenchmarkGroupCode.SIMILAR_TABLES, 80, 12, null)
                ),
                lastDayIncreaseShare = null,
                base = PrepBaseDto(
                    date = yesterday,
                    closed = true,
                    orderCount = 72,
                    firstOrderAt = yesterday.atTime(18, 46),
                    lastOrderAt = yesterday.atTime(23, 35),
                    openAt = yesterday.atTime(18, 30),
                    closeAt = today.atTime(0, 0)
                ),
                menus = listOf(
                    PrepMenuDto(tea, "보리차", 47, 0, 47),
                    PrepMenuDto(tofu, "두부김치", 25, 8, 33)
                ),
                unavailableReason = null
            )
        }

        it("일찍 닫으면 어제 그때까지 들어온 주문으로 줄인다") {
            val quantities = calculate(closeAt = today.atTime(22, 0))

            quantities.openAt shouldBe today.atTime(18, 30)
            quantities.expectedOrders shouldBe 52
            quantities.estimates.similarTables.orders shouldBe 60
            quantities.recommended(tofu) shouldBe 24
        }

        it("일찍 열면 늘린 시간의 몫만큼 늘린다") {
            val quantities = calculate(openAt = today.atTime(18, 0))

            // 72 + 72 × 8 ÷ 88
            quantities.expectedOrders shouldBe 79
            quantities.estimates.similarTables.orders shouldBe 87
        }

        it("어제의 3배가 넘게 나오면 어제 기록으로 어림하지 않는다") {
            // 어제 낮에만 열어 40건, 오늘은 저녁에 엶. 저녁에 주문이 몰리는 비율을 곱하면 640건이 된다
            val lunchOrders = (0 until 40).map {
                newSalesOrder(it + 1L, yesterday.atTime(12, 0).plusMinutes(it * 4L), salesItem(tofu))
            }
            val quantities = calculate(
                openAt = today.atTime(18, 0),
                closeAt = today.plusDays(1).atTime(0, 0),
                base = base(lunchOrders, shortageQuantity = 0)
            )

            quantities.estimates.lastBusinessDay shouldBe
                LastBusinessDayEstimateDto(null, UnavailableReason.NOT_ENOUGH_RECORDS)
            quantities.expectedOrders shouldBe 87
            quantities.expectedOrdersBasis shouldBe ExpectedOrdersBasis.SIMILAR_TABLES
            quantities.recommended(tofu) shouldBe 87
            quantities.unavailableReason shouldBe null
        }

        it("어제 기록과 비슷한 주점 모두 쓸 수 없으면 까닭을 준다") {
            val quantities = calculate(
                openAt = today.atTime(18, 0),
                closeAt = today.plusDays(1).atTime(0, 0),
                base = base(listOf(newSalesOrder(1, yesterday.atTime(12, 0), salesItem(tofu)))),
                similarTables = groupOf(emptyList())
            )

            quantities.expectedOrders shouldBe null
            quantities.menus.shouldBeEmpty()
            quantities.unavailableReason shouldBe UnavailableReason.NOT_ENOUGH_RECORDS
        }

        it("어제와 겹치지 않는 시간이면 몫으로만 계산한다") {
            // 72 × 6 ÷ 88
            calculate(openAt = today.atTime(12, 0), closeAt = today.atTime(15, 0)).expectedOrders shouldBe 5
        }

        it("마지막 날은 둘 중 큰 쪽으로 시작한다") {
            val quantities = calculate(isLastDay = true)

            quantities.expectedOrders shouldBe 80
            quantities.expectedOrdersBasis shouldBe ExpectedOrdersBasis.SIMILAR_TABLES
            quantities.lastDayIncreaseShare shouldBe 0.8
            quantities.recommended(tofu) shouldBe 37
        }

        it("마지막 날에 어제 기록이 더 크면 어제 기록으로 시작한다") {
            val quantities = calculate(
                isLastDay = true,
                similarTables = groupOf(peerDays.map { it.copy(totalOrders = 60) })
            )

            quantities.expectedOrders shouldBe 72
            quantities.expectedOrdersBasis shouldBe ExpectedOrdersBasis.LAST_BUSINESS_DAY
        }

        it("마지막 날이어도 테이블 수가 비슷하지 않은 주점의 값으로는 시작하지 않는다") {
            val quantities = calculate(
                isLastDay = true,
                similarTables = BenchmarkGroup(BenchmarkGroupCode.RECENT_SEASONS, peerDays)
            )

            quantities.estimates.similarTables shouldBe
                SimilarTablesEstimateDto(BenchmarkGroupCode.RECENT_SEASONS, 80, 12, null)
            quantities.expectedOrders shouldBe 72
            quantities.expectedOrdersBasis shouldBe ExpectedOrdersBasis.LAST_BUSINESS_DAY
        }

        it("주문 수를 보내면 그 값으로 계산하고 두 어림값은 그대로 준다") {
            val quantities = calculate(expectedOrders = 90, isLastDay = true)

            quantities.expectedOrders shouldBe 90
            quantities.expectedOrdersBasis shouldBe ExpectedOrdersBasis.REQUESTED
            quantities.estimates.lastBusinessDay.orders shouldBe 72
            quantities.estimates.similarTables.orders shouldBe 80
            quantities.recommended(tofu) shouldBe 42
        }

        it("0건을 보내면 0개다") {
            calculate(expectedOrders = 0).menus.map { it.recommendedQuantity } shouldBe listOf(0, 0)
        }

        it("멀리 떨어진 주문은 영업시간에서만 빼고 주문 수에는 넣는다") {
            val early = newSalesOrder(100, yesterday.atTime(14, 0), salesItem(tea))
            val quantities = calculate(base = base(orders + early))

            quantities.openAt shouldBe today.atTime(18, 30)
            quantities.expectedOrders shouldBe 73
            quantities.base?.orderCount shouldBe 73
            quantities.base?.firstOrderAt shouldBe yesterday.atTime(14, 0)
        }
    }

    describe("비슷한 주점") {
        it("주점마다 하루 평균을 내고 그 가운데 값을 쓴다") {
            val twoDays = listOf(60, 100).mapIndexed { index, orderCount ->
                benchmarkDay(200, LocalDate.of(2026, 10, 1).plusDays(index.toLong()), totalOrders = orderCount)
            }
            val others = (1..10).map { benchmarkDay(100L + it, today, totalOrders = if (it <= 5) 20 else 300) }

            calculate(similarTables = groupOf(others + twoDays)).estimates.similarTables.orders shouldBe 80
        }

        it("우리는 빼고 가운데 값을 구한다") {
            val others = (0 until 10).map { benchmarkDay(101L + it, today, totalOrders = 60 + it * 2) }
            val ours = benchmarkDay(workspaceId, today, totalOrders = 1000)

            val estimate = calculate(similarTables = groupOf(others + ours)).estimates.similarTables

            estimate.orders shouldBe 69
            estimate.workspaceCount shouldBe 11
        }

        it("10곳이 안 되면 어림값만 비우고 마지막 날에도 어제 기록으로 시작한다") {
            val quantities = calculate(similarTables = groupOf(peerDays.take(9)), isLastDay = true)

            quantities.estimates.similarTables shouldBe
                SimilarTablesEstimateDto(BenchmarkGroupCode.SIMILAR_TABLES, null, 9, UnavailableReason.NOT_ENOUGH_PEERS)
            quantities.expectedOrders shouldBe 72
            quantities.expectedOrdersBasis shouldBe ExpectedOrdersBasis.LAST_BUSINESS_DAY
        }
    }

    describe("메뉴") {
        it("품절됐지만 못 판 개수를 모르면 판 개수로 추천한다") {
            calculate(base = base(orders, shortageQuantity = null)).menus.last() shouldBe
                PrepMenuDto(tofu, "두부김치", 25, null, 25)
        }

        it("아직 안 끝난 날이면 알린다") {
            calculate(base = base(orders, closed = false)).base?.closed shouldBe false
        }
    }

    describe("어제 기록이 없는 첫날") {
        it("비슷한 주점의 주문 수만 준다") {
            val quantities = calculate(base = null, isLastDay = true)

            quantities.base shouldBe null
            quantities.menus.shouldBeEmpty()
            quantities.unavailableReason shouldBe UnavailableReason.NO_ORDERS
            quantities.openAt shouldBe null
            quantities.closeAt shouldBe null
            quantities.expectedOrders shouldBe 80
            quantities.expectedOrdersBasis shouldBe ExpectedOrdersBasis.SIMILAR_TABLES
            quantities.estimates.lastBusinessDay shouldBe LastBusinessDayEstimateDto(null, UnavailableReason.NO_ORDERS)
            quantities.lastDayIncreaseShare shouldBe null
        }

        it("여는 시각과 닫는 시각을 모두 보내면 그 시간으로 계산한다") {
            val quantities = calculate(base = null, openAt = today.atTime(18, 30), closeAt = today.atTime(22, 0))

            quantities.openAt shouldBe today.atTime(18, 30)
            quantities.closeAt shouldBe today.atTime(22, 0)
            quantities.expectedOrders shouldBe 60
        }

        it("하나만 보내면 그 시각은 돌려주지만 주문 수는 시간에 맞추지 않는다") {
            val quantities = calculate(base = null, closeAt = today.atTime(22, 0))

            quantities.openAt shouldBe null
            quantities.closeAt shouldBe today.atTime(22, 0)
            quantities.expectedOrders shouldBe 80
        }

        it("비슷한 주점도 모자라면 예상 주문 수가 없다") {
            val quantities = calculate(base = null, similarTables = groupOf(emptyList()))

            quantities.expectedOrders shouldBe null
            quantities.expectedOrdersBasis shouldBe null
        }
    }

    describe("잘못된 입력") {
        fun shouldBeInvalid(block: () -> Any) =
            shouldThrow<CustomException> { block() }.errorCode shouldBe ErrorCode.INVALID_INPUT

        it("닫는 시각은 여는 시각보다 늦어야 한다") {
            shouldBeInvalid { calculate(openAt = today.atTime(20, 0), closeAt = today.atTime(20, 0)) }
            shouldBeInvalid { calculate(openAt = today.atTime(20, 0), closeAt = today.atTime(19, 0)) }
            // 여는 시각은 어제처럼 18시 30분이 된다
            shouldBeInvalid { calculate(closeAt = today.atTime(18, 0)) }
        }

        it("그 영업일 안이어야 한다") {
            shouldBeInvalid { calculate(openAt = today.atTime(8, 59)) }
            shouldBeInvalid { calculate(closeAt = today.plusDays(1).atTime(9, 1)) }
            calculate(openAt = today.atTime(9, 0), closeAt = today.plusDays(1).atTime(9, 0)).expectedOrders shouldBe 109
        }

        it("주문 수는 0건부터 10,000건까지다") {
            shouldBeInvalid { calculate(expectedOrders = -1) }
            shouldBeInvalid { calculate(expectedOrders = 10_001) }
            calculate(expectedOrders = 10_000).expectedOrders shouldBe 10_000
        }
    }
})
