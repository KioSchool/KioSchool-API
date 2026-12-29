package com.kioschool.kioschoolapi.domain.statistics

import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeLog
import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeTargetType
import com.kioschool.kioschoolapi.domain.changelog.repository.ChangeLogRepository
import com.kioschool.kioschoolapi.domain.order.entity.GhostType
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.entity.OrderProduct
import com.kioschool.kioschoolapi.domain.order.entity.OrderSession
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.order.repository.OrderSessionRepository
import com.kioschool.kioschoolapi.domain.statistics.dto.OrdersByHalfHour
import com.kioschool.kioschoolapi.domain.statistics.dto.PreviousDayComparison
import com.kioschool.kioschoolapi.domain.statistics.entity.DailyOrderStatistic
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.statistics.service.ServedTimeReader
import com.kioschool.kioschoolapi.domain.statistics.service.StatisticsCalculator
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceRepository
import com.kioschool.kioschoolapi.global.common.enums.OrderStatus
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Optional

class StatisticsCalculatorTest : BehaviorSpec({
    val orderRepository = mockk<OrderRepository>()
    val orderSessionRepository = mockk<OrderSessionRepository>()
    val dailyOrderStatisticRepository = mockk<DailyOrderStatisticRepository>()
    val workspaceRepository = mockk<WorkspaceRepository>()
    val changeLogRepository = mockk<ChangeLogRepository>()

    val calculator = StatisticsCalculator(
        orderRepository,
        orderSessionRepository,
        dailyOrderStatisticRepository,
        workspaceRepository,
        ServedTimeReader(changeLogRepository)
    )

    every { changeLogRepository.findOrderServedLogs(any(), any(), any()) } returns emptyList()

    Given("A workspace with orders and sessions") {
        val workspaceId = 1L
        val referenceDate = LocalDate.of(2026, 2, 24)

        val workspace = mockk<Workspace>()
        every { workspace.id } returns workspaceId

        val session1 = mockk<OrderSession>()
        every { session1.id } returns 1L
        every { session1.tableNumber } returns 1
        every { session1.ghostType } returns GhostType.NONE
        every { session1.createdAt } returns referenceDate.atTime(10, 0)
        every { session1.endAt } returns referenceDate.atTime(10, 30) // 30 mins stay

        val session2 = mockk<OrderSession>()
        every { session2.id } returns 2L
        every { session2.tableNumber } returns 2
        every { session2.ghostType } returns GhostType.NONE
        every { session2.createdAt } returns referenceDate.atTime(12, 0)
        every { session2.endAt } returns referenceDate.atTime(14, 0) // 120 mins stay

        val sessions = listOf(session1, session2)

        val op1 = mockk<OrderProduct>()
        every { op1.productId } returns 101L
        every { op1.productName } returns "Beer"
        every { op1.quantity } returns 2
        every { op1.productPrice } returns 5_000
        every { op1.totalPrice } returns 10000

        val order1 = mockk<Order>()
        every { order1.id } returns 1L
        every { order1.createdAt } returns referenceDate.atTime(10, 5)
        every { order1.totalPrice } returns 10000
        every { order1.status } returns OrderStatus.SERVED
        every { order1.orderSession } returns session1
        every { order1.tableNumber } returns 1
        every { order1.updatedAt } returns referenceDate.atTime(10, 20)
        every { order1.orderProducts } returns mutableListOf(op1)

        val op2 = mockk<OrderProduct>()
        every { op2.productId } returns 102L
        every { op2.productName } returns "Chicken"
        every { op2.quantity } returns 1
        every { op2.productPrice } returns 5_000
        every { op2.totalPrice } returns 20000
        
        val order2 = mockk<Order>()
        every { order2.id } returns 2L
        every { order2.createdAt } returns referenceDate.atTime(12, 30)
        every { order2.totalPrice } returns 20000
        every { order2.status } returns OrderStatus.SERVED
        every { order2.orderSession } returns session2
        every { order2.tableNumber } returns 2
        every { order2.updatedAt } returns referenceDate.atTime(12, 45)
        every { order2.orderProducts } returns mutableListOf(op2)
        
        val orders = listOf(order1, order2)

        every { workspaceRepository.findById(workspaceId) } returns Optional.of(workspace)
        every { 
            orderRepository.findValidOrders(
                workspaceId, 
                referenceDate.atTime(9, 0), 
                referenceDate.plusDays(1).atTime(9, 0)
            )
        } returns orders
        
        every {
            orderSessionRepository.findAllByWorkspaceIdAndCreatedAtBetween(workspaceId, referenceDate.atTime(9, 0), referenceDate.plusDays(1).atTime(9, 0))
        } returns sessions
        
        every {
            dailyOrderStatisticRepository.findByWorkspaceIdAndReferenceDate(workspaceId, referenceDate.minusDays(1))
        } returns Optional.empty()

        every {
            orderRepository.findValidOrders(workspaceId, referenceDate.minusDays(1).atTime(9, 0), referenceDate.atTime(9, 0))
        } returns emptyList()

        When("Calculating statistics") {
            val result = calculator.calculate(workspaceId, referenceDate)

            Then("It calculates basic metrics correctly") {
                result.totalOrders shouldBe 2
                result.totalRevenue shouldBe 30000L
                result.totalSalesVolume shouldBe 3
                result.averageOrderAmount shouldBe 15000
                result.averageOrdersPerTable shouldBe 1.0
                result.averageStayTimeMinutes shouldBe 75.0
                result.tableTurnoverRate shouldBe 1.0
                result.salesByHour.size shouldBe 2
                result.popularProducts.byQuantity[0].name shouldBe "Beer"
                result.popularProducts.byRevenue[0].name shouldBe "Chicken"
            }

            Then("새 칸을 채운다") {
                result.firstOrderAt shouldBe referenceDate.atTime(10, 5)
                result.lastOrderAt shouldBe referenceDate.atTime(12, 30)
                result.usedTableCount shouldBe 2
                result.ordersByHalfHour shouldBe listOf(OrdersByHalfHour(2, 1), OrdersByHalfHour(7, 1))
            }
        }
    }

    Given("A workspace that sold more than 5 distinct products") {
        val workspaceId = 2L
        val referenceDate = LocalDate.of(2026, 9, 16)
        val start = referenceDate.atTime(9, 0)
        val end = referenceDate.plusDays(1).atTime(9, 0)

        val workspace = mockk<Workspace>()
        every { workspace.id } returns workspaceId

        val session = mockk<OrderSession>()
        every { session.id } returns 1L
        every { session.tableNumber } returns 1
        every { session.ghostType } returns GhostType.NONE
        every { session.createdAt } returns referenceDate.atTime(18, 0)
        every { session.endAt } returns referenceDate.atTime(20, 0)

        val orders = (1L..7L).map { productId ->
            val op = mockk<OrderProduct>()
            every { op.productId } returns productId
            every { op.productName } returns "Product$productId"
            every { op.quantity } returns productId.toInt()
            every { op.productPrice } returns 5_000
            every { op.totalPrice } returns productId.toInt() * 1000

            val order = mockk<Order>()
            every { order.id } returns productId
            every { order.createdAt } returns referenceDate.atTime(18, 30)
            every { order.totalPrice } returns productId.toInt() * 1000
            every { order.status } returns OrderStatus.SERVED
            every { order.orderSession } returns session
            every { order.tableNumber } returns 1
            every { order.updatedAt } returns referenceDate.atTime(18, 40)
            every { order.orderProducts } returns mutableListOf(op)
            order
        }

        every { workspaceRepository.findById(workspaceId) } returns Optional.of(workspace)
        every { orderRepository.findValidOrders(workspaceId, start, end) } returns orders
        every { orderSessionRepository.findAllByWorkspaceIdAndCreatedAtBetween(workspaceId, start, end) } returns listOf(session)
        every {
            dailyOrderStatisticRepository.findByWorkspaceIdAndReferenceDate(workspaceId, referenceDate.minusDays(1))
        } returns Optional.empty()
        every { orderRepository.findValidOrders(workspaceId, referenceDate.minusDays(1).atTime(9, 0), start) } returns emptyList()

        When("Calculating statistics") {
            val result = calculator.calculate(workspaceId, referenceDate)

            Then("It keeps every product in each ranking") {
                result.popularProducts.byQuantity.map { it.productId } shouldBe (7L downTo 1L).toList()
                result.popularProducts.byRevenue.map { it.productId } shouldBe (7L downTo 1L).toList()
                result.popularProducts.byReorderRate.size shouldBe 7
            }
        }
    }

    Given("A workspace with late-night orders, a reorder and a previous day") {
        val workspaceId = 3L
        val referenceDate = LocalDate.of(2026, 5, 20)
        val previousDate = referenceDate.minusDays(1)
        val start = referenceDate.atTime(9, 0)
        val end = referenceDate.plusDays(1).atTime(9, 0)

        val workspace = mockk<Workspace>()

        fun session(id: Long) = mockk<OrderSession> {
            every { this@mockk.id } returns id
            every { tableNumber } returns id.toInt()
            every { ghostType } returns GhostType.NONE
            every { createdAt } returns referenceDate.atTime(22, 0)
            every { endAt } returns referenceDate.atTime(23, 0)
        }

        fun order(orderedAt: LocalDateTime, orderSession: OrderSession, beerQuantity: Int) = mockk<Order> {
            val beer = mockk<OrderProduct> {
                every { productId } returns 101L
                every { productName } returns "Beer"
                every { quantity } returns beerQuantity
                every { productPrice } returns 10000
                every { totalPrice } returns beerQuantity * 10000
            }
            every { this@mockk.id } returns orderedAt.toLocalTime().toSecondOfDay().toLong()
            every { status } returns OrderStatus.SERVED
            every { tableNumber } returns orderSession.tableNumber
            every { createdAt } returns orderedAt
            every { updatedAt } returns orderedAt.plusMinutes(10)
            every { totalPrice } returns beerQuantity * 10000
            every { this@mockk.orderSession } returns orderSession
            every { orderProducts } returns mutableListOf(beer)
        }

        val session1 = session(1L)
        val session2 = session(2L)

        every { workspaceRepository.findById(workspaceId) } returns Optional.of(workspace)
        every { orderSessionRepository.findAllByWorkspaceIdAndCreatedAtBetween(workspaceId, start, end) } returns
            listOf(session1, session2)
        // Beer: ordered twice in session1, once in session2
        every { orderRepository.findValidOrders(workspaceId, start, end) } returns listOf(
            order(referenceDate.plusDays(1).atTime(1, 0), session1, 1),
            order(referenceDate.atTime(22, 30), session1, 1),
            order(referenceDate.atTime(23, 30), session2, 1),
        )

        When("The previous day has stored statistics") {
            val previous = mockk<DailyOrderStatistic> {
                every { totalRevenue } returns 20000L
                every { totalOrders } returns 1
            }
            every {
                dailyOrderStatisticRepository.findByWorkspaceIdAndReferenceDate(workspaceId, previousDate)
            } returns Optional.of(previous)

            val result = calculator.calculate(workspaceId, referenceDate)

            Then("It lists hours in business-day order, so 1 AM comes after 11 PM") {
                result.salesByHour.map { it.hour } shouldBe listOf(22, 23, 1)
            }

            Then("It counts only sessions that ordered the product more than once as reorders") {
                result.popularProducts.byReorderRate.single().value shouldBe 50.0
            }

            Then("It compares revenue against the stored previous day") {
                result.previousDayComparison shouldBe PreviousDayComparison(50.0, 2)
            }
        }

        When("The previous day has orders but no stored statistics") {
            every {
                dailyOrderStatisticRepository.findByWorkspaceIdAndReferenceDate(workspaceId, previousDate)
            } returns Optional.empty()
            every { orderRepository.findValidOrders(workspaceId, previousDate.atTime(9, 0), start) } returns
                listOf(order(previousDate.atTime(20, 0), session1, 2))

            val result = calculator.calculate(workspaceId, referenceDate)

            Then("It compares revenue against the previous day's orders") {
                result.previousDayComparison shouldBe PreviousDayComparison(50.0, 2)
            }
        }
    }

    Given("19:00에 들어온 주문 10건") {
        val workspaceId = 4L

        fun givenOrders(date: LocalDate, orderStatus: OrderStatus = OrderStatus.SERVED) {
            val orders = (1L..10L).map { orderId ->
                mockk<Order> {
                    every { id } returns orderId
                    every { status } returns orderStatus
                    every { tableNumber } returns 1
                    every { createdAt } returns date.atTime(19, 0)
                    every { updatedAt } returns date.atTime(19, 8)
                    every { orderSession } returns null
                    every { orderProducts } returns mutableListOf()
                }
            }
            every {
                orderRepository.findValidOrders(workspaceId, date.atTime(9, 0), date.plusDays(1).atTime(9, 0))
            } returns orders
        }

        // 저장소처럼 createdAt 오름차순으로 돌려준다
        fun givenServedLogs(date: LocalDate, vararg servedAt: LocalDateTime) {
            val logs = (1L..10L).flatMap { orderId ->
                servedAt.map { loggedAt ->
                    ChangeLog(workspaceId, ChangeTargetType.ORDER, orderId, "status", "PAID", "SERVED")
                        .apply { createdAt = loggedAt }
                }
            }
            every {
                changeLogRepository.findOrderServedLogs(
                    workspaceId, date.atTime(9, 0), date.plusDays(1).atTime(10, 30)
                )
            } returns logs
        }

        Then("변경 이력의 마지막 SERVED를 쓴다") {
            val date = LocalDate.of(2026, 10, 20)
            givenOrders(date)
            givenServedLogs(date, date.atTime(19, 5), date.atTime(19, 12))

            calculator.calculateActivity(workspaceId, date).servingMinutesMedian shouldBe 12
        }

        Then("2026-10-10 전은 이력이 없으면 updatedAt을 쓴다") {
            val date = LocalDate.of(2026, 5, 19)
            givenOrders(date)

            calculator.calculateActivity(workspaceId, date).servingMinutesMedian shouldBe 8
        }

        Then("2026-10-10부터는 이력이 없으면 세지 않는다") {
            val date = LocalDate.of(2026, 10, 10)
            givenOrders(date)

            calculator.calculateActivity(workspaceId, date).servingMinutesMedian shouldBe null
        }

        Then("지금 SERVED가 아닌 주문은 세지 않는다") {
            val date = LocalDate.of(2026, 10, 21)
            givenOrders(date, OrderStatus.PAID)
            givenServedLogs(date, date.atTime(19, 12))

            calculator.calculateActivity(workspaceId, date).servingMinutesMedian shouldBe null
        }
    }

    Given("주문이 없는 날") {
        val workspaceId = 5L
        val date = LocalDate.of(2026, 10, 22)
        every {
            orderRepository.findValidOrders(workspaceId, date.atTime(9, 0), date.plusDays(1).atTime(9, 0))
        } returns emptyList()

        Then("변경 이력을 읽지 않는다") {
            calculator.calculateActivity(workspaceId, date).servingMinutesMedian shouldBe null

            verify(exactly = 0) { changeLogRepository.findOrderServedLogs(workspaceId, any(), any()) }
        }
    }
})
