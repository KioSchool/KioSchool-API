package com.kioschool.kioschoolapi.domain.statistics

import com.kioschool.kioschoolapi.domain.order.entity.GhostType
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.entity.OrderProduct
import com.kioschool.kioschoolapi.domain.order.entity.OrderSession
import com.kioschool.kioschoolapi.domain.statistics.dto.DailyActivity
import com.kioschool.kioschoolapi.domain.statistics.dto.OrdersByHalfHour
import com.kioschool.kioschoolapi.domain.statistics.service.DailyActivityCalculator
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import java.time.LocalDateTime

private const val FREE_PRODUCT_ID = 900L

class DailyActivityCalculatorTest : DescribeSpec({
    val day = LocalDate.of(2027, 5, 20)

    fun session(id: Long, start: LocalDateTime, end: LocalDateTime?, ghostType: GhostType = GhostType.NONE): OrderSession {
        val session = mockk<OrderSession>()
        every { session.id } returns id
        every { session.createdAt } returns start
        every { session.endAt } returns end
        every { session.ghostType } returns ghostType
        return session
    }

    fun order(
        id: Long,
        at: LocalDateTime,
        table: Int = 1,
        session: OrderSession? = null,
        products: List<Pair<Long, Int>> = emptyList()
    ): Order {
        val orderProducts = products.map { (productId, quantity) ->
            val orderProduct = mockk<OrderProduct>()
            every { orderProduct.productId } returns productId
            every { orderProduct.quantity } returns quantity
            every { orderProduct.productPrice } returns if (productId == FREE_PRODUCT_ID) 0 else 5_000
            orderProduct
        }
        val order = mockk<Order>()
        every { order.id } returns id
        every { order.createdAt } returns at
        every { order.tableNumber } returns table
        every { order.orderSession } returns session
        every { order.orderProducts } returns orderProducts.toMutableList()
        return order
    }

    it("주문이 없으면 비어 있다") {
        DailyActivityCalculator.calculate(emptyList(), emptyMap()) shouldBe
            DailyActivity(null, null, 0, 0, null, null, emptyList())
    }

    it("처음과 마지막 주문, 쓴 테이블, 30분 칸을 센다. 자정을 넘긴 주문은 뒤쪽 칸이다") {
        val result = DailyActivityCalculator.calculate(
            listOf(
                order(3, day.plusDays(1).atTime(1, 19), table = 2),
                order(1, day.atTime(18, 46), table = 1),
                order(2, day.atTime(18, 59), table = 1)
            ),
            emptyMap()
        )
        result.firstOrderAt shouldBe day.atTime(18, 46)
        result.lastOrderAt shouldBe day.plusDays(1).atTime(1, 19)
        result.usedTableCount shouldBe 2
        result.ordersByHalfHour shouldBe listOf(OrdersByHalfHour(19, 2), OrdersByHalfHour(32, 1))
    }

    it("메뉴는 하루 합계가 3개 이상일 때만 센다") {
        // 상품 101: 2 + 1개, 상품 102: 2개
        val orders = listOf(
            order(1, day.atTime(19, 0), products = listOf(101L to 2, 102L to 2)),
            order(2, day.atTime(20, 0), products = listOf(101L to 1))
        )
        DailyActivityCalculator.calculate(orders, emptyMap()).soldMenuCount shouldBe 1
    }

    it("직원 호출처럼 0원인 것은 메뉴로 세지 않는다") {
        val orders = listOf(order(1, day.atTime(19, 0), products = listOf(101L to 3, FREE_PRODUCT_ID to 9)))

        DailyActivityCalculator.calculate(orders, emptyMap()).soldMenuCount shouldBe 1
    }

    describe("stayMinutesMedian") {
        // i번째 팀: 18:00 시작, 18:30 마지막 주문, 끝난 시각은 end
        fun orders(count: Int, end: LocalDateTime, ghostType: GhostType = GhostType.NONE) =
            (1L..count).map { order(it, day.atTime(18, 30), session = session(it, day.atTime(18, 0), end, ghostType)) }

        it("직접 끝낸 이용이 10팀이면 중앙값을 낸다") {
            DailyActivityCalculator.calculate(orders(10, day.atTime(19, 3, 30)), emptyMap()).stayMinutesMedian shouldBe 64
        }
        it("9팀이면 null이다") {
            DailyActivityCalculator.calculate(orders(9, day.atTime(19, 3)), emptyMap()).stayMinutesMedian shouldBe null
        }
        it("배치가 마지막 주문 시각으로 닫은 이용은 세지 않는다") {
            DailyActivityCalculator.calculate(orders(10, day.atTime(18, 30)), emptyMap()).stayMinutesMedian shouldBe null
        }
        it("마지막 주문 뒤 120분까지만 센다") {
            DailyActivityCalculator.calculate(orders(10, day.atTime(20, 30)), emptyMap()).stayMinutesMedian shouldBe 150
            DailyActivityCalculator.calculate(orders(10, day.atTime(20, 31)), emptyMap()).stayMinutesMedian shouldBe null
        }
        it("ghostType이 NONE이 아니면 세지 않는다") {
            DailyActivityCalculator.calculate(orders(10, day.atTime(19, 0), GhostType.USER), emptyMap())
                .stayMinutesMedian shouldBe null
        }
        it("한 이용에 주문이 여러 건이면 마지막 주문으로 본다") {
            // 18:30과 20:00에 주문하고 21:00에 끝냄. 첫 주문으로 보면 150분 뒤라 빠지고, 마지막 주문으로 보면 들어감
            val orders = (1L..10L).flatMap {
                val s = session(it, day.atTime(18, 0), day.atTime(21, 0))
                listOf(order(it, day.atTime(18, 30), session = s), order(100 + it, day.atTime(20, 0), session = s))
            }
            DailyActivityCalculator.calculate(orders, emptyMap()).stayMinutesMedian shouldBe 180
        }
    }

    describe("servingMinutesMedian") {
        val orders = (1L..12L).map { order(it, day.atTime(19, 0)) }

        it("1분 이상 90분 이하만 세고 짝수 개면 가운데 둘의 평균이다") {
            // 30초, 91분은 빠지고 6분 5건과 9분 5건이 남음 → 7.5분 → 8
            val served = orders.associate { o ->
                o.id to when (o.id) {
                    1L -> day.atTime(19, 0, 30)
                    2L -> day.atTime(20, 31)
                    in 3L..7L -> day.atTime(19, 6)
                    else -> day.atTime(19, 9)
                }
            }
            DailyActivityCalculator.calculate(orders, served).servingMinutesMedian shouldBe 8
        }
        it("10건 미만이면 null이다") {
            val served = orders.take(9).associate { it.id to day.atTime(19, 6) }
            DailyActivityCalculator.calculate(orders, served).servingMinutesMedian shouldBe null
        }
    }
})
