package com.kioschool.kioschoolapi.order.facade

import com.kioschool.kioschoolapi.domain.order.dto.request.OrderProductRequestBody
import com.kioschool.kioschoolapi.domain.order.entity.GhostType
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.entity.OrderProduct
import com.kioschool.kioschoolapi.domain.order.entity.OrderSession
import com.kioschool.kioschoolapi.domain.order.event.OrderProductComponentServedCountChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderProductServedCountChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderSessionExpectedEndAtChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderStatusChangedEvent
import com.kioschool.kioschoolapi.domain.order.facade.OrderFacade
import com.kioschool.kioschoolapi.domain.order.service.OrderService
import com.kioschool.kioschoolapi.domain.product.entity.Product
import com.kioschool.kioschoolapi.domain.product.service.ProductService
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceTable
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.common.enums.OrderStatus
import com.kioschool.kioschoolapi.global.common.enums.PaymentMethod
import com.kioschool.kioschoolapi.global.common.enums.WebsocketType
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import org.slf4j.LoggerFactory
import io.mockk.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.assertThrows
import org.springframework.context.ApplicationEventPublisher
import java.time.LocalDate
import java.time.LocalDateTime

class OrderFacadeTest : DescribeSpec({
    val orderService = mockk<OrderService>()
    val workspaceService = mockk<WorkspaceService>()
    val productService = mockk<ProductService>()
    val eventPublisher = mockk<ApplicationEventPublisher>(relaxed = true)

    val sut = OrderFacade(orderService, workspaceService, productService, eventPublisher)

    afterTest {
        clearAllMocks()
    }

    describe("createOrder") {
        beforeTest {
            SampleEntity.order1.orderProducts.clear()
        }

        it("should create order with order products") {
            val workspaceId = 1L
            val tableNumber = 1
            val customerName = "customer"
            val workspace = SampleEntity.workspace
            val rawOrderProducts = listOf(
                OrderProductRequestBody(1L, 1),
            )

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(
                    workspace,
                    "dummy_hash"
                )
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.orderSession }
            every { orderService.getOrderNumber(workspaceId) } returns 1
            every { orderService.saveOrder(any<Order>()) } answers { it.invocation.args[0] as Order }
            every { productService.validateProducts(workspaceId, any()) } just Runs

            every { productService.getAllProductsByCondition(workspaceId) } returns listOf(
                SampleEntity.productWithId(1L)
            )
            every {
                orderService.saveOrderAndSendWebsocketMessage(
                    any<Order>(),
                    WebsocketType.CREATED
                )
            } answers { call ->
                val order = call.invocation.args[0] as Order
                order
            }

            val result = sut.createOrder(workspaceId, "dummy_hash", customerName, rawOrderProducts)

            assert(result.customerName == customerName)
            assert(result.orderProducts.size == 1)
            assert(result.totalPrice == 1000)

            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.getWorkspaceTableByHash(workspace, "dummy_hash") }
            verify { orderService.getOrderNumber(workspaceId) }
            verify { orderService.saveOrder(any<Order>()) }
            verify { productService.validateProducts(workspaceId, any()) }
            verify { productService.getAllProductsByCondition(workspaceId) }
            verify {
                orderService.saveOrderAndSendWebsocketMessage(
                    any<Order>(),
                    WebsocketType.CREATED
                )
            }
        }

        it("세트는 판매가·할인 금액과 구성품을 주문에 복사한다") {
            val workspaceId = 1L
            val set = SampleEntity.newSetProduct(20, listOf(SampleEntity.newProduct(10), SampleEntity.newProduct(11)))
            set.components[0].name = "족발 소"
            set.components[1].name = "막국수"
            set.components[1].quantity = 2
            val saved = slot<Order>()

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(SampleEntity.workspace, "dummy_hash")
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.orderSession }
            every { orderService.getOrderNumber(workspaceId) } returns 1
            every { orderService.saveOrder(any<Order>()) } answers { it.invocation.args[0] as Order }
            every { productService.validateProducts(workspaceId, any()) } just Runs
            every { productService.getAllProductsByCondition(workspaceId) } returns
                listOf(set, SampleEntity.newProduct(10))
            every {
                orderService.saveOrderAndSendWebsocketMessage(capture(saved), WebsocketType.CREATED)
            } answers { firstArg() }

            sut.createOrder(
                workspaceId,
                "dummy_hash",
                "customer",
                listOf(OrderProductRequestBody(20L, 2), OrderProductRequestBody(10L, 1))
            )

            val setItem = saved.captured.orderProducts[0]
            setItem.productPrice shouldBe 25000
            setItem.discountPrice shouldBe 3000
            setItem.totalPrice shouldBe 50000
            setItem.components.map { it.name } shouldBe listOf("족발 소", "막국수")
            setItem.components.map { it.displayOrder } shouldBe listOf(0, 1)
            setItem.components.map { it.quantityPerSet } shouldBe listOf(1, 2)
            setItem.components.all { it.servedCount == 0 } shouldBe true
            setItem.components.all { it.orderProduct === setItem } shouldBe true

            val singleItem = saved.captured.orderProducts[1]
            singleItem.discountPrice shouldBe null
            singleItem.components shouldBe emptyList()

            saved.captured.totalPrice shouldBe 51000
        }

        it("세트 구성품에 연결 상품 id를 남기고, 연결 상품이 없으면 null이다") {
            val workspaceId = 1L
            val set = SampleEntity.newSetProduct(20, listOf(SampleEntity.newProduct(10), null))
            val saved = slot<Order>()

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(SampleEntity.workspace, "dummy_hash")
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.orderSession }
            every { orderService.getOrderNumber(workspaceId) } returns 1
            every { orderService.saveOrder(any<Order>()) } answers { it.invocation.args[0] as Order }
            every { productService.validateProducts(workspaceId, any()) } just Runs
            every { productService.getAllProductsByCondition(workspaceId) } returns listOf(set)
            every {
                orderService.saveOrderAndSendWebsocketMessage(capture(saved), WebsocketType.CREATED)
            } answers { firstArg() }

            sut.createOrder(
                workspaceId,
                "dummy_hash",
                "customer",
                listOf(OrderProductRequestBody(20L, 1))
            )

            saved.captured.orderProducts[0].components.map { it.productId } shouldBe listOf(10L, null)
        }

        it("should add only exists products to order products") {
            val workspaceId = 1L
            val tableNumber = 1
            val customerName = "customer"
            val rawOrderProducts = listOf(
                OrderProductRequestBody(1L, 1),
                OrderProductRequestBody(2L, 1),
            )

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(
                    SampleEntity.workspace,
                    "dummy_hash"
                )
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.orderSession }
            every { orderService.getOrderNumber(workspaceId) } returns 1
            every { orderService.saveOrder(any<Order>()) } answers { it.invocation.args[0] as Order }
            every { productService.validateProducts(workspaceId, any()) } just Runs

            every { productService.getAllProductsByCondition(workspaceId) } returns listOf(
                SampleEntity.productWithId(1L)
            )
            every {
                orderService.saveOrderAndSendWebsocketMessage(
                    any<Order>(),
                    WebsocketType.CREATED
                )
            } answers { call ->
                val order = call.invocation.args[0] as Order
                order
            }

            val result = sut.createOrder(workspaceId, "dummy_hash", customerName, rawOrderProducts)

            assert(result.customerName == customerName)
            assert(result.orderProducts.size == 1)
            assert(result.orderProducts.first().productId == 1L)
            assert(result.totalPrice == 1000)

            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.getWorkspaceTableByHash(SampleEntity.workspace, "dummy_hash") }
            verify { orderService.getOrderNumber(workspaceId) }
            verify { orderService.saveOrder(any<Order>()) }
            verify { productService.validateProducts(workspaceId, any()) }
            verify { productService.getAllProductsByCondition(workspaceId) }
            verify {
                orderService.saveOrderAndSendWebsocketMessage(
                    any<Order>(),
                    WebsocketType.CREATED
                )
            }
        }

        it("should throw CustomException when no order session exists for the table") {
            val workspaceId = 1L
            val tableNumber = 1
            val customerName = "customer"
            val rawOrderProducts = listOf(
                OrderProductRequestBody(1L, 1),
            )

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(
                    SampleEntity.workspace,
                    "dummy_hash"
                )
            } returns SampleEntity.workspaceTable.apply { orderSession = null }

            val ex = assertThrows<CustomException> {
                sut.createOrder(workspaceId, "dummy_hash", customerName, rawOrderProducts)
            }
            assertEquals(ErrorCode.NO_ORDER_SESSION, ex.errorCode)

            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.getWorkspaceTableByHash(SampleEntity.workspace, "dummy_hash") }
            verify(exactly = 0) { orderService.getOrderNumber(workspaceId) }
            verify(exactly = 0) { orderService.saveOrder(any<Order>()) }
            verify(exactly = 0) { productService.validateProducts(workspaceId, any()) }
            verify(exactly = 0) { productService.getAllProductsByCondition(workspaceId) }
        }

        it("should save the payment method the customer chose") {
            val workspaceId = 1L
            val savedOrder = slot<Order>()

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(SampleEntity.workspace, "dummy_hash")
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.orderSession }
            every { orderService.getOrderNumber(workspaceId) } returns 1
            every { orderService.saveOrder(capture(savedOrder)) } answers { savedOrder.captured }
            every { productService.validateProducts(workspaceId, any()) } just Runs
            every { productService.getAllProductsByCondition(workspaceId) } returns listOf(
                SampleEntity.productWithId(1L)
            )
            every {
                orderService.saveOrderAndSendWebsocketMessage(any<Order>(), WebsocketType.CREATED)
            } answers { it.invocation.args[0] as Order }

            sut.createOrder(
                workspaceId,
                "dummy_hash",
                "customer",
                listOf(OrderProductRequestBody(1L, 1)),
                PaymentMethod.TOSS
            )

            assertEquals(PaymentMethod.TOSS, savedOrder.captured.paymentMethod)
        }

        it("should save a null payment method when the request has none") {
            val workspaceId = 1L
            val savedOrder = slot<Order>()

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(SampleEntity.workspace, "dummy_hash")
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.orderSession }
            every { orderService.getOrderNumber(workspaceId) } returns 1
            every { orderService.saveOrder(capture(savedOrder)) } answers { savedOrder.captured }
            every { productService.validateProducts(workspaceId, any()) } just Runs
            every { productService.getAllProductsByCondition(workspaceId) } returns listOf(
                SampleEntity.productWithId(1L)
            )
            every {
                orderService.saveOrderAndSendWebsocketMessage(any<Order>(), WebsocketType.CREATED)
            } answers { it.invocation.args[0] as Order }

            sut.createOrder(workspaceId, "dummy_hash", "customer", listOf(OrderProductRequestBody(1L, 1)))

            assertEquals(null, savedOrder.captured.paymentMethod)
        }
    }

    describe("createOrder 수량 검증") {
        val workspaceId = 1L

        beforeTest {
            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(SampleEntity.workspace, "dummy_hash")
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.orderSession }
        }

        listOf(0, -1, OrderFacade.MAX_ORDER_QUANTITY + 1).forEach { quantity ->
            it("수량이 $quantity 이면 주문을 만들지 않는다") {
                val ex = assertThrows<CustomException> {
                    sut.createOrder(workspaceId, "dummy_hash", "customer", listOf(OrderProductRequestBody(1L, quantity)))
                }
                assertEquals(ErrorCode.INVALID_ORDER_QUANTITY, ex.errorCode)

                verify(exactly = 0) { orderService.getOrderNumber(any()) }
                verify(exactly = 0) { orderService.saveOrder(any<Order>()) }
            }
        }

        it("합계가 Int 범위를 넘으면 주문을 만들지 않는다") {
            val expensive = Product(
                name = "expensive",
                description = "",
                price = Int.MAX_VALUE / 2,
                workspace = SampleEntity.workspace
            )

            every { orderService.getOrderNumber(workspaceId) } returns 1
            every { orderService.saveOrder(any<Order>()) } answers { it.invocation.args[0] as Order }
            every { productService.validateProducts(workspaceId, any()) } just Runs
            every { productService.getAllProductsByCondition(workspaceId) } returns listOf(expensive)

            val ex = assertThrows<CustomException> {
                sut.createOrder(workspaceId, "dummy_hash", "customer", listOf(OrderProductRequestBody(expensive.id, 3)))
            }
            assertEquals(ErrorCode.INVALID_ORDER_QUANTITY, ex.errorCode)

            verify(exactly = 0) { orderService.saveOrderAndSendWebsocketMessage(any<Order>(), any()) }
        }
    }

    describe("getOrder") {
        it("should call orderService.getOrder") {
            val orderId = 1L

            every { orderService.getOrder(orderId) } returns SampleEntity.order1

            val result = sut.getOrder(orderId)

            assert(result.id == SampleEntity.order1.id)

            verify { orderService.getOrder(orderId) }
        }
    }

    describe("getSessionOrders") {
        val workspaceId = 1L
        val tableHash = "testHash"

        it("should return orders of the current session when the order belongs to it") {
            val orderId = SampleEntity.order1s1.id

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(SampleEntity.workspace, tableHash)
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.testSession1 }
            every { orderService.getOrderOrNull(orderId) } returns SampleEntity.order1s1
            every {
                orderService.getAllOrdersByOrderSession(SampleEntity.testSession1)
            } returns listOf(SampleEntity.order2s1, SampleEntity.order1s1)

            val result = sut.getSessionOrders(workspaceId, tableHash, orderId)

            assert(result.size == 2)
            assert(result.map { it.id } == listOf(SampleEntity.order1s1.id, SampleEntity.order2s1.id))

            verify { orderService.getOrderOrNull(orderId) }
            verify { orderService.getAllOrdersByOrderSession(SampleEntity.testSession1) }
        }

        it("should return empty list when the order belongs to a different session") {
            val orderId = SampleEntity.order1s1.id

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(SampleEntity.workspace, tableHash)
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.testSession2 }
            every { orderService.getOrderOrNull(orderId) } returns SampleEntity.order1s1

            val result = sut.getSessionOrders(workspaceId, tableHash, orderId)

            assert(result.isEmpty())

            verify(exactly = 0) { orderService.getAllOrdersByOrderSession(any()) }
        }

        it("should return empty list when the table has no active session") {
            val orderId = SampleEntity.order1s1.id

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(SampleEntity.workspace, tableHash)
            } returns SampleEntity.workspaceTable.apply { orderSession = null }

            val result = sut.getSessionOrders(workspaceId, tableHash, orderId)

            assert(result.isEmpty())

            verify(exactly = 0) { orderService.getOrderOrNull(any()) }
            verify(exactly = 0) { orderService.getAllOrdersByOrderSession(any()) }
        }

        it("should return empty list when the order does not exist") {
            val orderId = 999L

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTableByHash(SampleEntity.workspace, tableHash)
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.testSession1 }
            every { orderService.getOrderOrNull(orderId) } returns null

            val result = sut.getSessionOrders(workspaceId, tableHash, orderId)

            assert(result.isEmpty())

            verify(exactly = 0) { orderService.getAllOrdersByOrderSession(any()) }
        }
    }

    describe("getOrdersByCondition") {
        it("should call workspaceService.checkAccessible and orderService.getAllOrdersByCondition with parsed parameters") {
            val username = "test"
            val workspaceId = 1L
            val tableNumber = 1
            val startDate = LocalDateTime.of(2021, 1, 1, 0, 0)
            val endDate = LocalDateTime.of(2021, 1, 2, 0, 0)
            val statusStrs = listOf(OrderStatus.PAID.name)
            val statuses = listOf(OrderStatus.PAID)

            every { workspaceService.checkAccessible(username, workspaceId) } just Runs
            every {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    startDate,
                    endDate,
                    statuses,
                    tableNumber
                )
            } returns listOf(SampleEntity.order1)

            val result = sut.getOrdersByCondition(
                username,
                workspaceId,
                startDate,
                endDate,
                statusStrs,
                tableNumber
            )

            assert(result.first().id == SampleEntity.order1.id)

            verify { workspaceService.checkAccessible(username, workspaceId) }
            verify {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    startDate,
                    endDate,
                    statuses,
                    tableNumber
                )
            }
        }

        it("should call workspaceService.checkAccessible and orderService.getAllOrdersByCondition with null parameters") {
            val username = "test"
            val workspaceId = 1L
            val tableNumber = 1

            every { workspaceService.checkAccessible(username, workspaceId) } just Runs
            every {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    null,
                    null,
                    null,
                    tableNumber
                )
            } returns listOf(SampleEntity.order1)

            val result = sut.getOrdersByCondition(
                username,
                workspaceId,
                null,
                null,
                null,
                tableNumber
            )

            assert(result.first().id == SampleEntity.order1.id)

            verify { workspaceService.checkAccessible(username, workspaceId) }
            verify {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    null,
                    null,
                    null,
                    tableNumber
                )
            }
        }

        it("should throw CustomException(WORKSPACE_INACCESSIBLE) when workspace is not accessible") {
            val username = "test"
            val workspaceId = 1L
            val tableNumber = 1

            every {
                workspaceService.checkAccessible(
                    username,
                    workspaceId
                )
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            val ex = assertThrows<CustomException> {
                sut.getOrdersByCondition(
                    username,
                    workspaceId,
                    null,
                    null,
                    null,
                    tableNumber
                )
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            verify { workspaceService.checkAccessible(username, workspaceId) }
            verify(exactly = 0) {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    null,
                    null,
                    null,
                    tableNumber
                )
            }
        }
    }

    describe("getRealtimeOrders") {
        it("should call orderService.getRealtimeOrders with 2 hours ago") {
            val workspaceId = 1L
            val nowDateTime = LocalDateTime.now()
            val twoHoursAgo = nowDateTime.minusHours(2)

            mockkStatic(LocalDateTime::class)
            every { LocalDateTime.now() } returns nowDateTime
            every { workspaceService.checkAccessible("test", workspaceId) } just Runs
            every {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    twoHoursAgo,
                    nowDateTime,
                    null,
                    null
                )
            } returns listOf(SampleEntity.order1)

            val result = sut.getRealtimeOrders("test", workspaceId)

            assert(result.first().id == SampleEntity.order1.id)

            verify { workspaceService.checkAccessible("test", workspaceId) }
            verify {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    twoHoursAgo,
                    nowDateTime,
                    null,
                    null
                )
            }
        }

        it("should throw CustomException(WORKSPACE_INACCESSIBLE) when workspace is not accessible") {
            val workspaceId = 1L

            every {
                workspaceService.checkAccessible(
                    "test",
                    workspaceId
                )
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            val ex = assertThrows<CustomException> {
                sut.getRealtimeOrders("test", workspaceId)
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            verify { workspaceService.checkAccessible("test", workspaceId) }
            verify(exactly = 0) {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    any(),
                    any(),
                    null,
                    null
                )
            }
        }
    }

    describe("changeOrderStatus") {
        it("should call orderService.getOrder and orderService.saveOrderAndSendWebsocketMessage") {
            val orderId = 1L
            val status = OrderStatus.PAID.name
            val workspaceId = SampleEntity.order1.workspace.id

            every { workspaceService.checkAccessible("test", workspaceId) } just Runs
            every { orderService.getOrder(orderId) } returns SampleEntity.order1
            every {
                orderService.saveOrderAndSendWebsocketMessage(
                    any<Order>(),
                    WebsocketType.UPDATED
                )
            } returns SampleEntity.order1

            val result = sut.changeOrderStatus("test", workspaceId, orderId, status)

            assert(result.id == SampleEntity.order1.id)

            verify { workspaceService.checkAccessible("test", workspaceId) }
            verify { orderService.getOrder(orderId) }
            verify {
                orderService.saveOrderAndSendWebsocketMessage(
                    any<Order>(),
                    WebsocketType.UPDATED
                )
            }
        }

        it("should throw CustomException(WORKSPACE_INACCESSIBLE) when workspace is not accessible") {
            val orderId = 1L
            val status = OrderStatus.PAID.name

            every {
                workspaceService.checkAccessible(
                    "test",
                    1L
                )
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            val ex = assertThrows<CustomException> {
                sut.changeOrderStatus("test", 1L, orderId, status)
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            verify { workspaceService.checkAccessible("test", 1L) }
            verify(exactly = 0) { orderService.getOrder(orderId) }
            verify(exactly = 0) {
                orderService.saveOrderAndSendWebsocketMessage(
                    any<Order>(),
                    WebsocketType.UPDATED
                )
            }
        }

        it("should throw CustomException(WORKSPACE_INACCESSIBLE) when the order belongs to another workspace") {
            val otherWorkspace = SampleEntity.workspace(SampleEntity.user).withId(7L)
            val order = Order(otherWorkspace, 1, "customer", orderNumber = 1, orderSession = null).withId(10L)

            every { workspaceService.checkAccessible("test", 1L) } just Runs
            every { orderService.getOrder(10L) } returns order

            val ex = assertThrows<CustomException> {
                sut.changeOrderStatus("test", 1L, 10L, OrderStatus.PAID.name)
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            assertEquals(OrderStatus.NOT_PAID, order.status)
            verify(exactly = 0) { orderService.saveOrderAndSendWebsocketMessage(any(), any()) }
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }
    }

    describe("changeOrderStatus change log") {
        it("should publish the status change with the order's workspace") {
            val workspace = SampleEntity.workspace(SampleEntity.user).withId(7L)
            val order = Order(workspace, 1, "customer", orderNumber = 1, orderSession = null).withId(10L)

            every { workspaceService.checkAccessible("test", 7L) } just Runs
            every { orderService.getOrder(10L) } returns order
            every { orderService.saveOrderAndSendWebsocketMessage(order, WebsocketType.UPDATED) } returns order

            sut.changeOrderStatus("test", 7L, 10L, OrderStatus.PAID.name)

            verify(exactly = 1) {
                eventPublisher.publishEvent(OrderStatusChangedEvent(7L, 10L, OrderStatus.NOT_PAID, OrderStatus.PAID))
            }
        }
    }

    describe("getOrdersByTable") {
        it("should return orders grouped by session") {
            // 1. Arrange
            val username = "test"
            val workspaceId = 1L
            val startDate = LocalDate.now()

            val mockSessions = listOf(SampleEntity.testSession1, SampleEntity.testSession2)
            val mockSessionIds = mockSessions.map { it.id }
            val mockOrders =
                listOf(SampleEntity.order1s1, SampleEntity.order2s1, SampleEntity.order1s2)

            every { workspaceService.checkAccessible(username, workspaceId) } just Runs
            every {
                orderService.getAllOrderSessionsByCondition(
                    workspaceId,
                    any(),
                    any(),
                    any()
                )
            } returns mockSessions
            every { orderService.getAllOrdersByOrderSessionIds(mockSessionIds) } returns mockOrders

            // 2. Act
            val result =
                sut.getOrderSessionsByDate(username, workspaceId, startDate, false)

            // 3. Assert
            assert(result.size == 2)

            val resultSession1 = result.find { it.id == 1L }
            assert(resultSession1 != null)
            assert(resultSession1!!.orders.size == 2)
            assert(resultSession1.orders.any { it.id == 10L })
            assert(resultSession1.orders.any { it.id == 11L })

            val resultSession2 = result.find { it.id == 2L }
            assert(resultSession2 != null)
            assert(resultSession2!!.orders.size == 1)
            assert(resultSession2.orders.any { it.id == 20L })

            verify { workspaceService.checkAccessible(username, workspaceId) }
            verify {
                orderService.getAllOrderSessionsByCondition(
                    workspaceId,
                    any(),
                    any(),
                    false
                )
            }
            verify { orderService.getAllOrdersByOrderSessionIds(mockSessionIds) }
        }

        it("고른 날짜 오전 9시부터 다음 날 오전 9시까지의 세션을 조회한다") {
            val start = LocalDateTime.of(2026, 5, 20, 9, 0)
            val end = LocalDateTime.of(2026, 5, 21, 9, 0)

            every { workspaceService.checkAccessible("test", 1L) } just Runs
            every { orderService.getAllOrderSessionsByCondition(any(), any(), any(), any()) } returns emptyList()

            sut.getOrderSessionsByDate("test", 1L, LocalDate.of(2026, 5, 20), false)

            verify(exactly = 1) { orderService.getAllOrderSessionsByCondition(1L, start, end, false) }
        }

        it("should return empty list when no sessions are found") {
            // 1. Arrange
            val username = "test"
            val workspaceId = 1L
            val startDate = LocalDate.now()

            every { workspaceService.checkAccessible(username, workspaceId) } just Runs
            every {
                orderService.getAllOrderSessionsByCondition(
                    workspaceId,
                    any(),
                    any(),
                    any()
                )
            } returns emptyList()

            // 2. Act
            val result =
                sut.getOrderSessionsByDate(username, workspaceId, startDate, false)

            // 3. Assert
            assert(result.isEmpty())

            verify {
                orderService.getAllOrderSessionsByCondition(
                    workspaceId,
                    any(),
                    any(),
                    false
                )
            }
            verify(exactly = 0) { orderService.getAllOrdersByOrderSessionIds(any()) }
        }

        it("should throw CustomException(WORKSPACE_INACCESSIBLE) when workspace is not accessible") {
            val username = "test"
            val workspaceId = 1L
            val startDate = LocalDate.now()

            every {
                workspaceService.checkAccessible(
                    username,
                    workspaceId
                )
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            val ex = assertThrows<CustomException> {
                sut.getOrderSessionsByDate(username, workspaceId, startDate, false)
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            verify { workspaceService.checkAccessible(username, workspaceId) }
            verify(exactly = 0) {
                orderService.getAllOrderSessionsByCondition(
                    any(),
                    any(),
                    any(),
                    any()
                )
            }
        }
    }

    describe("changeOrderProductServedCount on set") {
        it("세트에 n을 보내면 부모 주문 항목을 잠그고 모든 구성품을 quantity × n으로 맞춘다") {
            val orderProduct = SampleEntity.newSetOrderProduct(1, quantity = 2, componentQuantities = listOf(1, 2))
            every { workspaceService.checkAccessible("test", 1L) } just Runs
            every { orderService.lockOrderProduct(1L) } returns orderProduct
            every { orderService.saveOrderProductAndSendWebsocketMessage(orderProduct) } returns orderProduct

            val result = sut.changeOrderProductServedCount("test", 1L, 1L, 1)

            result.components.map { it.servedCount } shouldBe listOf(1, 2)
            result.servedCount shouldBe 1
            result.isServed shouldBe false
            verifyOrder {
                orderService.lockOrderProduct(1L)
                orderService.saveOrderProductAndSendWebsocketMessage(orderProduct)
            }
        }

        listOf(3, -1).forEach { servedCount ->
            it("세트에 범위 밖 값($servedCount)을 보내면 INVALID_INPUT") {
                val orderProduct = SampleEntity.newSetOrderProduct(1, quantity = 2, componentQuantities = listOf(1, 2))
                every { workspaceService.checkAccessible("test", 1L) } just Runs
                every { orderService.lockOrderProduct(1L) } returns orderProduct

                val ex = assertThrows<CustomException> {
                    sut.changeOrderProductServedCount("test", 1L, 1L, servedCount)
                }

                ex.errorCode shouldBe ErrorCode.INVALID_INPUT
                verify(exactly = 0) { orderService.saveOrderProductAndSendWebsocketMessage(any()) }
            }
        }

        it("일반 상품은 지금처럼 범위 검사 없이 저장한다(잠금은 같이 건다)") {
            val orderProduct = SampleEntity.orderProduct1.apply {
                this.servedCount = 0
                this.quantity = 1
            }
            val workspaceId = orderProduct.order.workspace.id
            every { workspaceService.checkAccessible("test", workspaceId) } just Runs
            every { orderService.lockOrderProduct(1L) } returns orderProduct
            every { orderService.saveOrderProductAndSendWebsocketMessage(orderProduct) } returns orderProduct

            val result = sut.changeOrderProductServedCount("test", workspaceId, 1L, 5)

            result.servedCount shouldBe 5
            verify(exactly = 1) { orderService.lockOrderProduct(1L) }
        }
    }

    describe("changeOrderProductComponentServedCount") {
        fun setOrderProduct(order: Order? = null) =
            (if (order == null) SampleEntity.newSetOrderProduct(1, quantity = 2, componentQuantities = listOf(1, 1))
            else SampleEntity.newSetOrderProduct(1, quantity = 2, componentQuantities = listOf(1, 1), order = order))
                .apply {
                    components[0].servedCount = 2
                    components[1].servedCount = 1
                    recalculateServedCountFromComponents()
                }

        it("구성품 서빙 수를 바꾸고 세트 서빙 수를 다시 계산한다") {
            val orderProduct = setOrderProduct()
            val component = orderProduct.components[1]
            every { workspaceService.checkAccessible("test", 1L) } just Runs
            every { orderService.getOrderProductIdOfComponent(201L) } returns 1L
            every { orderService.lockOrderProduct(1L) } returns orderProduct
            every { orderService.saveOrderProductAndSendWebsocketMessage(orderProduct) } returns orderProduct

            val result = sut.changeOrderProductComponentServedCount("test", 1L, 201L, 2)

            result.servedCount shouldBe 2
            result.isServed shouldBe true
            result.components[1].servedCount shouldBe 2
            verify { orderService.saveOrderProductAndSendWebsocketMessage(orderProduct) }
            verify { eventPublisher.publishEvent(OrderProductComponentServedCountChangedEvent(1L, 201L, 1, 2)) }
            verify { eventPublisher.publishEvent(OrderProductServedCountChangedEvent(1L, 1L, 1, 2)) }
        }

        it("부모 주문 항목을 잠근 뒤 읽은 다른 구성품 값으로 세트 서빙 수를 계산한다") {
            // 동시에 들어온 다른 구성품 서빙이 먼저 커밋됐다면 잠금을 얻은 뒤에야 그 값이 보인다.
            val orderProduct = SampleEntity.newSetOrderProduct(1, quantity = 1, componentQuantities = listOf(1, 1))
            val component = orderProduct.components[1]
            every { workspaceService.checkAccessible("test", 1L) } just Runs
            every { orderService.getOrderProductIdOfComponent(201L) } returns 1L
            every { orderService.lockOrderProduct(1L) } answers {
                orderProduct.components[0].servedCount = 1
                orderProduct
            }
            every { orderService.saveOrderProductAndSendWebsocketMessage(orderProduct) } returns orderProduct

            val result = sut.changeOrderProductComponentServedCount("test", 1L, 201L, 1)

            result.servedCount shouldBe 1
            result.isServed shouldBe true
            verifyOrder {
                orderService.getOrderProductIdOfComponent(201L)
                orderService.lockOrderProduct(1L)
                orderService.saveOrderProductAndSendWebsocketMessage(orderProduct)
            }
        }

        listOf(3, -1).forEach { servedCount ->
            it("구성품 전체 수량 밖 값($servedCount)이면 INVALID_INPUT") {
                val orderProduct = setOrderProduct()
                every { workspaceService.checkAccessible("test", 1L) } just Runs
                every { orderService.getOrderProductIdOfComponent(201L) } returns 1L
                every { orderService.lockOrderProduct(1L) } returns orderProduct

                val ex = assertThrows<CustomException> {
                    sut.changeOrderProductComponentServedCount("test", 1L, 201L, servedCount)
                }

                ex.errorCode shouldBe ErrorCode.INVALID_INPUT
                verify(exactly = 0) { orderService.saveOrderProductAndSendWebsocketMessage(any()) }
            }
        }

        it("구성품 주문이 다른 주점이면 WORKSPACE_INACCESSIBLE") {
            val otherOrder = Order(
                workspace = SampleEntity.newWorkspace(2),
                tableNumber = 1,
                customerName = "test",
                orderNumber = 1,
                orderSession = null
            )
            val orderProduct = setOrderProduct(otherOrder)
            every { workspaceService.checkAccessible("test", 1L) } just Runs
            every { orderService.getOrderProductIdOfComponent(201L) } returns 1L
            every { orderService.lockOrderProduct(1L) } returns orderProduct

            val ex = assertThrows<CustomException> {
                sut.changeOrderProductComponentServedCount("test", 1L, 201L, 2)
            }

            ex.errorCode shouldBe ErrorCode.WORKSPACE_INACCESSIBLE
            verify(exactly = 0) { orderService.saveOrderProductAndSendWebsocketMessage(any()) }
        }
    }

    describe("changeOrderProductServedCount") {
        it("should update servedCount and update isServed to true when servedCount is equal to quantity") {
            val orderProductId = 1L
            val servedCount = 1
            val orderProduct = SampleEntity.orderProduct1.apply {
                this.servedCount = 0
                this.quantity = 1
            }
            val workspaceId = orderProduct.order.workspace.id

            every { workspaceService.checkAccessible("test", workspaceId) } just Runs
            every { orderService.lockOrderProduct(orderProductId) } returns orderProduct
            every { orderService.saveOrderProductAndSendWebsocketMessage(orderProduct) } returns orderProduct

            val result = sut.changeOrderProductServedCount("test", workspaceId, orderProductId, servedCount)

            assert(result.id == orderProduct.id)
            assert(result.servedCount == servedCount)
            assert(result.isServed)

            verify { workspaceService.checkAccessible("test", workspaceId) }
            verify { orderService.lockOrderProduct(orderProductId) }
            verify { orderService.saveOrderProductAndSendWebsocketMessage(orderProduct) }
        }

        it("should update servedCount and update isServed to false when servedCount is less than quantity") {
            val orderProductId = 1L
            val servedCount = 1
            val orderProduct = SampleEntity.orderProduct1.apply {
                this.servedCount = 0
                this.quantity = 2
            }
            val workspaceId = orderProduct.order.workspace.id

            every { workspaceService.checkAccessible("test", workspaceId) } just Runs
            every { orderService.lockOrderProduct(orderProductId) } returns orderProduct
            every { orderService.saveOrderProductAndSendWebsocketMessage(orderProduct) } returns orderProduct

            val result = sut.changeOrderProductServedCount("test", workspaceId, orderProductId, servedCount)

            assert(result.id == orderProduct.id)
            assert(result.servedCount == servedCount)
            assert(!result.isServed)

            verify { workspaceService.checkAccessible("test", workspaceId) }
            verify { orderService.lockOrderProduct(orderProductId) }
            verify { orderService.saveOrderProductAndSendWebsocketMessage(orderProduct) }
        }

        it("should throw CustomException(WORKSPACE_INACCESSIBLE) when workspace is not accessible") {
            val orderProductId = 1L
            val servedCount = 1

            every {
                workspaceService.checkAccessible(
                    "test",
                    1L
                )
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            val ex = assertThrows<CustomException> {
                sut.changeOrderProductServedCount("test", 1L, orderProductId, servedCount)
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            verify { workspaceService.checkAccessible("test", 1L) }
            verify(exactly = 0) { orderService.lockOrderProduct(orderProductId) }
            verify(exactly = 0) { orderService.saveOrderProductAndSendWebsocketMessage(any()) }
        }

        it("should throw CustomException(WORKSPACE_INACCESSIBLE) when the order product belongs to another workspace") {
            val otherWorkspace = SampleEntity.workspace(SampleEntity.user).withId(7L)
            val order = Order(otherWorkspace, 1, "customer", orderNumber = 1, orderSession = null).withId(10L)
            val orderProduct = OrderProduct(
                order = order,
                productId = 1L,
                productName = "product",
                productPrice = 1000,
                quantity = 3,
                servedCount = 1
            ).withId(20L)

            every { workspaceService.checkAccessible("test", 1L) } just Runs
            every { orderService.lockOrderProduct(20L) } returns orderProduct

            val ex = assertThrows<CustomException> {
                sut.changeOrderProductServedCount("test", 1L, 20L, 3)
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            assertEquals(1, orderProduct.servedCount)
            verify(exactly = 0) { orderService.saveOrderProductAndSendWebsocketMessage(any()) }
            verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
        }
    }

    describe("resetOrderNumber") {
        it("should call orderService.resetOrderNumber") {
            every { workspaceService.checkAccessible("test", 1L) } just Runs
            every { orderService.resetOrderNumber(1L) } just Runs

            sut.resetOrderNumber("test", 1L)

            verify { workspaceService.checkAccessible("test", 1L) }
            verify { orderService.resetOrderNumber(1L) }
        }

        it("should leave an [AUDIT] log with the workspace id") {
            val appender = ListAppender<ILoggingEvent>().apply { start() }
            val logger = LoggerFactory.getLogger(OrderFacade::class.java) as Logger
            logger.addAppender(appender)
            every { workspaceService.checkAccessible("test", 1L) } just Runs
            every { orderService.resetOrderNumber(1L) } just Runs

            try {
                sut.resetOrderNumber("test", 1L)
            } finally {
                logger.detachAppender(appender)
            }

            appender.list.map { it.formattedMessage } shouldContain "[AUDIT] action=RESET_ORDER_NUMBER workspaceId=1"
        }

        it("should throw CustomException(WORKSPACE_INACCESSIBLE) when workspace is not accessible") {
            every {
                workspaceService.checkAccessible(
                    "test",
                    1L
                )
            } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            val ex = assertThrows<CustomException> {
                sut.resetOrderNumber("test", 1L)
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            verify { workspaceService.checkAccessible("test", 1L) }
            verify(exactly = 0) { orderService.resetOrderNumber(1L) }
        }
    }

    describe("getOrderPricePrefixSum") {
        it("should calculate the prefix sum of order prices") {
            val workspaceId = 1L
            val startDate = LocalDateTime.of(2021, 1, 1, 0, 0)
            val endDate = LocalDateTime.of(2021, 1, 2, 0, 0)
            val status = null

            every { workspaceService.checkAccessible("test", workspaceId) } just Runs
            every {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    startDate,
                    endDate,
                    null,
                    null
                )
            } returns listOf(SampleEntity.order1.apply {
                createdAt = LocalDateTime.of(2021, 1, 1, 0, 0)
            }, SampleEntity.order2.apply {
                createdAt = LocalDateTime.of(2021, 1, 1, 1, 0)
            }, SampleEntity.order3.apply {
                createdAt = LocalDateTime.of(2021, 1, 1, 2, 0)
            })

            val result = sut.getOrderPricePrefixSum("test", workspaceId, startDate, endDate, status)

            assert(result.size == 3)
            assert(result[0].prefixSumPrice == 1000L)
            assert(result[1].prefixSumPrice == 4000L)
            assert(result[2].prefixSumPrice == 6000L)

            verify { workspaceService.checkAccessible("test", workspaceId) }
            verify {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    startDate,
                    endDate,
                    null,
                    null
                )
            }
        }
    }

    describe("getOrderHourlyPrice") {
        it("should calculate the hourly price of orders") {
            val workspaceId = 1L
            val startDate = LocalDateTime.of(2021, 1, 1, 0, 0)
            val endDate = LocalDateTime.of(2021, 1, 2, 0, 0)
            val status = null

            every { workspaceService.checkAccessible("test", workspaceId) } just Runs
            every {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    startDate,
                    endDate,
                    null,
                    null
                )
            } returns listOf(SampleEntity.order1.apply {
                createdAt = LocalDateTime.of(2021, 1, 1, 0, 0)
                totalPrice = 1000
            }, SampleEntity.order2.apply {
                createdAt = LocalDateTime.of(2021, 1, 1, 1, 0)
                totalPrice = 3000
            }, SampleEntity.order3.apply {
                createdAt = LocalDateTime.of(2021, 1, 1, 2, 0)
                totalPrice = 2000
            })

            val result = sut.getOrderHourlyPrice("test", workspaceId, startDate, endDate, status)

            assert(result.size == 3)
            assert(result[0].price == 1000L)
            assert(result[1].price == 3000L)
            assert(result[2].price == 2000L)

            verify { workspaceService.checkAccessible("test", workspaceId) }
            verify {
                orderService.getAllOrdersByCondition(
                    workspaceId,
                    startDate,
                    endDate,
                    null,
                    null
                )
            }
        }
    }

    describe("startOrderSession") {
        it("should start order session") {
            val username = "test"
            val workspaceId = 1L
            val tableNumber = 1

            every { workspaceService.checkAccessible(username, workspaceId) } just Runs
            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTable(
                    SampleEntity.workspace,
                    tableNumber
                )
            } returns SampleEntity.workspaceTable.apply { orderSession = null }
            every {
                orderService.createOrderSession(
                    any(),
                    any(),
                    any()
                )
            } returns SampleEntity.orderSession
            every { workspaceService.saveWorkspaceTable(any()) } returns SampleEntity.workspaceTable

            val result = sut.startOrderSession(username, workspaceId, tableNumber)

            assert(result.id == SampleEntity.orderSession.id)

            verify { workspaceService.checkAccessible(username, workspaceId) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.getWorkspaceTable(SampleEntity.workspace, tableNumber) }
            verify { orderService.createOrderSession(any(), any(), any()) }
            verify { workspaceService.saveWorkspaceTable(any()) }
        }

        it("should throw CustomException when order session already exists") {
            val username = "test"
            val workspaceId = 1L
            val tableNumber = 1

            every { workspaceService.checkAccessible(username, workspaceId) } just Runs
            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTable(
                    SampleEntity.workspace,
                    tableNumber
                )
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.orderSession }

            val ex = assertThrows<CustomException> {
                sut.startOrderSession(username, workspaceId, tableNumber)
            }
            assertEquals(ErrorCode.ORDER_SESSION_ALREADY_EXIST, ex.errorCode)

            verify { workspaceService.checkAccessible(username, workspaceId) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.getWorkspaceTable(SampleEntity.workspace, tableNumber) }
            verify(exactly = 0) { orderService.createOrderSession(any(), any(), any()) }
            verify(exactly = 0) { workspaceService.saveWorkspaceTable(any()) }
        }
    }

    describe("updateOrderSessionExpectedEndAt") {
        it("should update order session expected end at") {
            val username = "test"
            val workspaceId = 1L
            val orderSessionId = 1L
            val expectedEndAt = LocalDateTime.now()

            every { workspaceService.checkAccessible(username, workspaceId) } just Runs
            every { orderService.getOrderSession(orderSessionId) } returns SampleEntity.orderSession
            every {
                workspaceService.checkAccessible(
                    username,
                    SampleEntity.orderSession.workspace.id
                )
            } just Runs
            every { orderService.saveOrderSession(any()) } returns SampleEntity.orderSession

            val result = sut.updateOrderSessionExpectedEndAt(
                username,
                workspaceId,
                orderSessionId,
                expectedEndAt
            )

            assert(result.id == SampleEntity.orderSession.id)

            verify { workspaceService.checkAccessible(username, workspaceId) }
            verify { orderService.getOrderSession(orderSessionId) }
            verify {
                workspaceService.checkAccessible(
                    username,
                    SampleEntity.orderSession.workspace.id
                )
            }
            verify { orderService.saveOrderSession(any()) }
        }
    }

    describe("changeOrderProductServedCount change log") {
        it("should publish the served count change with the order's own workspace") {
            val workspace = SampleEntity.workspace(SampleEntity.user).withId(7L)
            val order = Order(workspace, 1, "customer", orderNumber = 1, orderSession = null).withId(10L)
            val orderProduct = OrderProduct(
                order = order,
                productId = 1L,
                productName = "product",
                productPrice = 1000,
                quantity = 3,
                servedCount = 1
            ).withId(20L)

            every { workspaceService.checkAccessible("test", 7L) } just Runs
            every { orderService.lockOrderProduct(20L) } returns orderProduct
            every { orderService.saveOrderProductAndSendWebsocketMessage(orderProduct) } returns orderProduct

            sut.changeOrderProductServedCount("test", 7L, 20L, 2)

            verify(exactly = 1) {
                eventPublisher.publishEvent(OrderProductServedCountChangedEvent(7L, 20L, 1, 2))
            }
        }
    }

    describe("updateOrderSessionExpectedEndAt change log") {
        it("should publish the expected end change with the session's own workspace") {
            val workspace = SampleEntity.workspace(SampleEntity.user).withId(7L)
            val before = LocalDateTime.of(2026, 10, 5, 21, 30)
            val after = LocalDateTime.of(2026, 10, 5, 22, 0)
            val orderSession = OrderSession(workspace, expectedEndAt = before, tableNumber = 1).withId(30L)

            every { workspaceService.checkAccessible("test", 1L) } just Runs
            every { workspaceService.checkAccessible("test", 7L) } just Runs
            every { orderService.getOrderSession(30L) } returns orderSession
            every { orderService.saveOrderSession(orderSession) } returns orderSession

            sut.updateOrderSessionExpectedEndAt("test", 1L, 30L, after)

            verify(exactly = 1) {
                eventPublisher.publishEvent(OrderSessionExpectedEndAtChangedEvent(7L, 30L, before, after))
            }
        }
    }

    describe("endOrderSession") {
        it("should throw CustomException when order session has no valid orders and isGhost is null") {
            val username = "test"
            val workspaceId = SampleEntity.workspace.id
            val tableNumber = 1
            val orderSessionId = 1L
            val session = SampleEntity.orderSessionWithId(orderSessionId)
            val table = SampleEntity.workspaceTableWithId(1L).apply { orderSession = session }

            every { workspaceService.checkAccessible(username, workspaceId) } just Runs
            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTable(
                    SampleEntity.workspace,
                    tableNumber
                )
            } returns table
            every { workspaceService.saveWorkspaceTable(any()) } returns table
            every { orderService.getOrderSession(orderSessionId) } returns session
            every { orderService.getAllOrdersByOrderSession(any()) } returns emptyList()

            val ex = assertThrows<CustomException> {
                sut.endOrderSession(username, workspaceId, tableNumber, orderSessionId)
            }
            assertEquals(ErrorCode.EMPTY_ORDER_SESSION, ex.errorCode)

            verify { workspaceService.checkAccessible(username, workspaceId) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.getWorkspaceTable(SampleEntity.workspace, tableNumber) }
            verify { workspaceService.saveWorkspaceTable(any()) }
            verify { orderService.getOrderSession(orderSessionId) }
            verify { orderService.getAllOrdersByOrderSession(session) }
            verify(exactly = 0) { orderService.saveOrderSession(any()) }
        }

        it("should end order session when order session has no valid orders and isGhost is true") {
            val username = "test"
            val workspaceId = SampleEntity.workspace.id
            val tableNumber = 1
            val orderSessionId = 1L
            val session = SampleEntity.orderSessionWithId(orderSessionId)
            val table = SampleEntity.workspaceTableWithId(1L).apply { orderSession = session }

            every { workspaceService.checkAccessible(username, workspaceId) } just Runs
            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTable(
                    SampleEntity.workspace,
                    tableNumber
                )
            } returns table
            every { workspaceService.saveWorkspaceTable(any()) } returns table
            every { orderService.getOrderSession(orderSessionId) } returns session
            every { orderService.getAllOrdersByOrderSession(session) } returns emptyList()
            every { orderService.saveOrderSession(any()) } returns session

            val result =
                sut.endOrderSession(username, workspaceId, tableNumber, orderSessionId, true)

            assert(result.id == session.id)

            verify { workspaceService.checkAccessible(username, workspaceId) }
            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.getWorkspaceTable(SampleEntity.workspace, tableNumber) }
            verify { workspaceService.saveWorkspaceTable(any()) }
            verify { orderService.getOrderSession(orderSessionId) }
            verify { orderService.getAllOrdersByOrderSession(session) }
            verify { orderService.saveOrderSession(any()) }
        }

        it("should throw CustomException(WORKSPACE_INACCESSIBLE) when the order session belongs to another workspace") {
            val otherWorkspace = SampleEntity.workspace(SampleEntity.user).withId(7L)
            val orderSession = OrderSession(otherWorkspace, expectedEndAt = null, tableNumber = 1).withId(30L)

            every { workspaceService.checkAccessible("test", 1L) } just Runs
            every { orderService.getOrderSession(30L) } returns orderSession

            val ex = assertThrows<CustomException> {
                sut.endOrderSession("test", 1L, 1, 30L, true)
            }
            assertEquals(ErrorCode.WORKSPACE_INACCESSIBLE, ex.errorCode)

            assertEquals(null, orderSession.endAt)
            verify(exactly = 0) { workspaceService.saveWorkspaceTable(any()) }
            verify(exactly = 0) { orderService.saveOrderSession(any()) }
        }

        describe("테이블에 지금 붙은 세션") {
            val workspaceId = SampleEntity.workspace.id
            val startedAt = LocalDateTime.now().minusMinutes(90)
            val endedAt = startedAt.plusMinutes(60)

            fun stub(table: WorkspaceTable, orderSession: OrderSession, orders: List<Order>) {
                every { workspaceService.checkAccessible("test", workspaceId) } just Runs
                every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
                every { workspaceService.getWorkspaceTable(SampleEntity.workspace, 1) } returns table
                every { workspaceService.saveWorkspaceTable(table) } returns table
                every { orderService.getOrderSession(orderSession.id) } returns orderSession
                every { orderService.getAllOrdersByOrderSession(orderSession) } returns orders
                every { orderService.saveOrderSession(orderSession) } returns orderSession
            }

            fun endedSession() = SampleEntity.orderSessionWithId(5L, orderCount = 2, totalOrderPrice = 10000).apply {
                createdAt = startedAt
                endAt = endedAt
                usageTime = 60
                ghostType = GhostType.USER
                customerName = "앞손님"
            }

            it("종료하는 세션이 붙어 있으면 테이블을 비운다") {
                val session = SampleEntity.orderSessionWithId(5L).apply { createdAt = startedAt }
                val table = SampleEntity.workspaceTableWithId(1L).apply { orderSession = session }
                stub(table, session, listOf(Order(SampleEntity.workspace, 1, "손님", totalPrice = 7000, orderNumber = 1, orderSession = session)))

                val result = sut.endOrderSession("test", workspaceId, 1, 5L)

                table.orderSession shouldBe null
                (session.endAt != null) shouldBe true
                result.orderCount shouldBe 1
                result.totalOrderPrice shouldBe 7000L
            }

            it("취소된 주문은 주문 수·매출·손님 이름에서 뺀다") {
                val session = SampleEntity.orderSessionWithId(5L).apply { createdAt = startedAt }
                val table = SampleEntity.workspaceTableWithId(1L).apply { orderSession = session }
                val cancelled = Order(
                    SampleEntity.workspace, 1, "취소손님", totalPrice = 5000, status = OrderStatus.CANCELLED,
                    orderNumber = 1, orderSession = session
                )
                val served = Order(
                    SampleEntity.workspace, 1, "손님", totalPrice = 7000, status = OrderStatus.SERVED,
                    orderNumber = 2, orderSession = session
                )
                stub(table, session, listOf(cancelled, served))

                val result = sut.endOrderSession("test", workspaceId, 1, 5L)

                result.orderCount shouldBe 1
                result.totalOrderPrice shouldBe 7000L
                session.customerName shouldBe "손님"
            }

            it("시작부터 종료까지의 시간을 분 단위로 남긴다") {
                val session = SampleEntity.orderSessionWithId(5L).apply { createdAt = LocalDateTime.now().minusMinutes(90) }
                val table = SampleEntity.workspaceTableWithId(1L).apply { orderSession = session }
                stub(table, session, listOf(Order(SampleEntity.workspace, 1, "손님", totalPrice = 7000, orderNumber = 1, orderSession = session)))

                sut.endOrderSession("test", workspaceId, 1, 5L).usageTime shouldBe 90
            }

            listOf(true to GhostType.USER, false to GhostType.NONE).forEach { (isGhost, expected) ->
                it("주문이 없는 세션을 isGhost=${isGhost}로 종료하면 ghostType은 ${expected}다") {
                    val session = SampleEntity.orderSessionWithId(5L).apply { createdAt = startedAt }
                    val table = SampleEntity.workspaceTableWithId(1L).apply { orderSession = session }
                    stub(table, session, emptyList())

                    sut.endOrderSession("test", workspaceId, 1, 5L, isGhost).ghostType shouldBe expected
                }
            }

            it("이미 끝난 세션을 다시 종료해도 새 손님 세션은 테이블에 남는다") {
                val nextSession = SampleEntity.orderSessionWithId(6L)
                val table = SampleEntity.workspaceTableWithId(1L).apply { orderSession = nextSession }
                val session = endedSession()
                stub(table, session, listOf(Order(SampleEntity.workspace, 1, "앞손님", totalPrice = 10000, orderNumber = 1, orderSession = session)))

                sut.endOrderSession("test", workspaceId, 1, 5L)

                table.orderSession shouldBe nextSession
            }

            it("이미 끝난 세션을 다시 종료하면 종료 시각과 집계를 그대로 돌려준다") {
                val table = SampleEntity.workspaceTableWithId(1L)
                val session = endedSession()
                stub(table, session, listOf(Order(SampleEntity.workspace, 1, "다른이름", totalPrice = 7000, orderNumber = 1, orderSession = session)))

                val result = sut.endOrderSession("test", workspaceId, 1, 5L)

                result.endAt shouldBe endedAt
                result.usageTime shouldBe 60
                result.orderCount shouldBe 2
                result.totalOrderPrice shouldBe 10000L
                result.ghostType shouldBe GhostType.USER
                session.customerName shouldBe "앞손님"
            }

            it("이미 끝난 빈 세션을 다시 종료해도 EMPTY_ORDER_SESSION을 던지지 않는다") {
                val table = SampleEntity.workspaceTableWithId(1L)
                val session = endedSession()
                stub(table, session, emptyList())

                sut.endOrderSession("test", workspaceId, 1, 5L).endAt shouldBe endedAt
            }

            it("끝난 세션이 테이블에 남아 있으면 종료 시각은 두고 테이블만 비운다") {
                val session = endedSession()
                val table = SampleEntity.workspaceTableWithId(1L).apply { orderSession = session }
                stub(table, session, emptyList())

                sut.endOrderSession("test", workspaceId, 1, 5L, true).endAt shouldBe endedAt

                table.orderSession shouldBe null
            }

            it("끝나지 않았지만 테이블에 붙어 있지 않은 세션은 종료하고 테이블은 그대로 둔다") {
                val nextSession = SampleEntity.orderSessionWithId(6L)
                val table = SampleEntity.workspaceTableWithId(1L).apply { orderSession = nextSession }
                val session = SampleEntity.orderSessionWithId(5L).apply { createdAt = startedAt }
                stub(table, session, emptyList())

                sut.endOrderSession("test", workspaceId, 1, 5L, false)

                table.orderSession shouldBe nextSession
                (session.endAt != null) shouldBe true
            }
        }
    }

    describe("getOrdersByOrderSession") {
        it("should get orders by order session") {
            val username = "test"
            val workspaceId = 1L
            val orderSessionId = 1L

            every { workspaceService.checkAccessible(username, workspaceId) } just Runs
            every { orderService.getOrderSession(orderSessionId) } returns SampleEntity.orderSession
            every {
                workspaceService.checkAccessible(
                    username,
                    SampleEntity.orderSession.workspace.id
                )
            } just Runs
            every { orderService.getAllOrdersByOrderSession(SampleEntity.orderSession) } returns listOf(
                SampleEntity.order1
            )

            val result = sut.getOrdersByOrderSession(username, workspaceId, orderSessionId)

            assert(result.first().id == SampleEntity.order1.id)

            verify { workspaceService.checkAccessible(username, workspaceId) }
            verify { orderService.getOrderSession(orderSessionId) }
            verify {
                workspaceService.checkAccessible(
                    username,
                    SampleEntity.orderSession.workspace.id
                )
            }
            verify { orderService.getAllOrdersByOrderSession(SampleEntity.orderSession) }
        }
    }

    describe("isOrderAvailable") {
        it("should return true if order session is started") {
            val workspaceId = 1L
            val tableNumber = 1

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTable(
                    SampleEntity.workspace,
                    tableNumber
                )
            } returns SampleEntity.workspaceTable.apply { orderSession = SampleEntity.orderSession }

            val result = sut.isOrderAvailable(workspaceId, tableNumber)

            assert(result)

            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.getWorkspaceTable(SampleEntity.workspace, tableNumber) }
        }

        it("should return false if order session is not started") {
            val workspaceId = 1L
            val tableNumber = 1

            every { workspaceService.getWorkspace(workspaceId) } returns SampleEntity.workspace
            every {
                workspaceService.getWorkspaceTable(
                    SampleEntity.workspace,
                    tableNumber
                )
            } returns SampleEntity.workspaceTable.apply { orderSession = null }

            val result = sut.isOrderAvailable(workspaceId, tableNumber)

            assert(!result)

            verify { workspaceService.getWorkspace(workspaceId) }
            verify { workspaceService.getWorkspaceTable(SampleEntity.workspace, tableNumber) }
        }
    }
})

private fun <T : BaseEntity> T.withId(id: Long): T = apply {
    BaseEntity::class.java.getDeclaredField("id").apply { isAccessible = true }.set(this, id)
}
