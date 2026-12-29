package com.kioschool.kioschoolapi.domain.order.facade

import com.kioschool.kioschoolapi.domain.order.dto.common.*
import com.kioschool.kioschoolapi.domain.order.dto.request.OrderProductRequestBody
import com.kioschool.kioschoolapi.domain.order.entity.GhostType
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.entity.OrderProduct
import com.kioschool.kioschoolapi.domain.order.entity.OrderProductComponent
import com.kioschool.kioschoolapi.domain.order.event.OrderProductComponentServedCountChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderProductServedCountChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderSessionExpectedEndAtChangedEvent
import com.kioschool.kioschoolapi.domain.order.event.OrderStatusChangedEvent
import com.kioschool.kioschoolapi.domain.order.service.OrderService
import com.kioschool.kioschoolapi.domain.product.service.ProductService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.global.cache.constant.CacheNames
import com.kioschool.kioschoolapi.global.common.enums.OrderStatus
import com.kioschool.kioschoolapi.global.common.enums.PaymentMethod
import com.kioschool.kioschoolapi.global.common.enums.WebsocketType
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import org.slf4j.LoggerFactory
import org.springframework.cache.annotation.Cacheable
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Component
@Transactional(readOnly = true)
class OrderFacade(
    private val orderService: OrderService,
    private val workspaceService: WorkspaceService,
    private val productService: ProductService,
    private val eventPublisher: ApplicationEventPublisher
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun createOrder(
        workspaceId: Long,
        tableHash: String,
        customerName: String,
        rawOrderProducts: List<OrderProductRequestBody>,
        paymentMethod: PaymentMethod? = null
    ): OrderDto {
        val workspace = workspaceService.getWorkspace(workspaceId)
        val productIds = rawOrderProducts.map { it.productId }
        val table = workspaceService.getWorkspaceTableByHash(workspace, tableHash)
        val currentOrderSession = table.orderSession ?: throw CustomException(ErrorCode.NO_ORDER_SESSION)

        if (rawOrderProducts.any { it.quantity !in 1..MAX_ORDER_QUANTITY }) {
            throw CustomException(ErrorCode.INVALID_ORDER_QUANTITY)
        }
        productService.validateProducts(workspaceId, productIds)

        val orderNumber = orderService.getOrderNumber(workspaceId)
        val order = orderService.saveOrder(
            Order(
                workspace = workspace,
                tableNumber = table.tableNumber,
                customerName = customerName,
                orderNumber = orderNumber,
                orderSession = currentOrderSession,
                paymentMethod = paymentMethod,
            )
        )

        val products = productService.getAllProductsByCondition(workspaceId)
        val productMap = products.associateBy { it.id }
        val orderProducts = rawOrderProducts.filter { productMap.containsKey(it.productId) }.map {
            val product = productMap[it.productId]!!
            OrderProduct(
                order = order,
                productId = product.id,
                productName = product.name,
                productPrice = product.price,
                quantity = it.quantity,
                totalPrice = product.price * it.quantity,
                discountPrice = product.discountPrice
            ).apply {
                // 세트는 그 시점 구성품을 복사한다. 연결 상품은 id만 남긴다(세트로 나간 메뉴를 세기 위함).
                product.components.sortedBy { component -> component.displayOrder }.forEach { component ->
                    components.add(
                        OrderProductComponent(
                            orderProduct = this,
                            name = component.name,
                            quantityPerSet = component.quantity,
                            displayOrder = component.displayOrder,
                            productId = component.conditionProduct?.id
                        )
                    )
                }
            }
        }

        val totalPrice = orderProducts.sumOf { it.productPrice.toLong() * it.quantity }
        if (totalPrice > Int.MAX_VALUE) throw CustomException(ErrorCode.INVALID_ORDER_QUANTITY)

        order.orderProducts.addAll(orderProducts)
        order.totalPrice = totalPrice.toInt()
        return OrderDto.of(
            orderService.saveOrderAndSendWebsocketMessage(
                order,
                WebsocketType.CREATED
            )
        )
    }

    @Cacheable(cacheNames = [CacheNames.ORDERS], key = "#orderId")
    fun getOrder(orderId: Long): OrderDto {
        return OrderDto.of(orderService.getOrder(orderId))
    }

    fun getSessionOrders(
        workspaceId: Long,
        tableHash: String,
        orderId: Long
    ): List<OrderDto> {
        val workspace = workspaceService.getWorkspace(workspaceId)
        val table = workspaceService.getWorkspaceTableByHash(workspace, tableHash)
        val currentSession = table.orderSession ?: return emptyList()

        val order = orderService.getOrderOrNull(orderId) ?: return emptyList()

        if (order.orderSession?.id != currentSession.id) {
            log.warn(
                "Session orders access denied: orderId={} does not belong to the current session. workspaceId={}, tableNumber={}, currentSessionId={}, orderSessionId={}",
                orderId,
                workspaceId,
                table.tableNumber,
                currentSession.id,
                order.orderSession?.id
            )
            return emptyList()
        }

        return orderService.getAllOrdersByOrderSession(currentSession)
            .sortedBy { it.id }
            .map { OrderDto.of(it) }
    }

    fun getOrdersByCondition(
        username: String,
        workspaceId: Long,
        startDate: LocalDateTime?,
        endDate: LocalDateTime?,
        statuses: List<String>?,
        tableNumber: Int?
    ): List<OrderDto> {
        workspaceService.checkAccessible(username, workspaceId)

        val parsedStatuses = statuses?.map { OrderStatus.valueOf(it) }

        return orderService.getAllOrdersByCondition(
            workspaceId,
            startDate,
            endDate,
            parsedStatuses,
            tableNumber
        ).map { OrderDto.of(it) }
    }

    fun getRealtimeOrders(username: String, workspaceId: Long): List<OrderDto> {
        workspaceService.checkAccessible(username, workspaceId)

        val startDate = LocalDateTime.now().minusHours(2)
        val endDate = LocalDateTime.now()

        return orderService.getAllOrdersByCondition(workspaceId, startDate, endDate, null, null)
            .map { OrderDto.of(it) }
    }

    @Transactional
    fun changeOrderStatus(
        username: String,
        workspaceId: Long,
        orderId: Long,
        status: String
    ): OrderDto {
        workspaceService.checkAccessible(username, workspaceId)

        val order = orderService.getOrder(orderId)
        if (order.workspace.id != workspaceId) throw CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)
        val before = order.status
        order.status = OrderStatus.valueOf(status)

        val saved = orderService.saveOrderAndSendWebsocketMessage(order, WebsocketType.UPDATED)
        eventPublisher.publishEvent(OrderStatusChangedEvent(order.workspace.id, order.id, before, order.status))
        return OrderDto.of(saved)
    }

    fun getOrderSessionsByDate(
        username: String,
        workspaceId: Long,
        targetDate: LocalDate,
        includeGhost: Boolean
    ): List<OrderSessionWithOrderDto> {
        workspaceService.checkAccessible(username, workspaceId)

        val startDate = targetDate.atTime(9, 0)
        val endDate = targetDate.plusDays(1).atTime(9, 0)

        val sessions = orderService.getAllOrderSessionsByCondition(
            workspaceId,
            startDate,
            endDate,
            includeGhost
        )

        if (sessions.isEmpty()) {
            return emptyList()
        }

        val sessionIds = sessions.map { it.id }

        val orders = orderService.getAllOrdersByOrderSessionIds(sessionIds)

        val ordersBySessionId = orders
            .mapNotNull { order -> order.orderSession?.let { it.id to order } }
            .groupBy({ it.first }, { it.second })

        return sessions.map { session ->
            val sessionOrders = ordersBySessionId[session.id] ?: emptyList()
            OrderSessionWithOrderDto.of(session, sessionOrders)
        }
    }

    @Transactional
    fun changeOrderProductServedCount(
        username: String,
        workspaceId: Long,
        orderProductId: Long,
        servedCount: Int
    ): OrderProductDto {
        workspaceService.checkAccessible(username, workspaceId)

        // 잠그는 조회를 이 트랜잭션의 첫 읽기로 둔다. 잠그기 전에 읽은 값이 남아 있으면 그사이 다른 요청이 바꾼 값을 못 보고,
        // 그 값을 같은 값으로 되돌릴 때 UPDATE가 빠져 세트와 구성품 서빙 수가 어긋난다. 일반 상품도 같이 잠근다(행 하나라 비용이 작다).
        val orderProduct = orderService.lockOrderProduct(orderProductId)
        if (orderProduct.order.workspace.id != workspaceId) throw CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)
        val before = orderProduct.servedCount
        if (orderProduct.isSet()) {
            // 세트는 세트 완료 수에 맞춰 구성품도 함께 늘리거나 줄인다. 일반 상품은 지금처럼 범위 검사를 하지 않는다.
            if (servedCount !in 0..orderProduct.quantity) throw CustomException(ErrorCode.INVALID_INPUT)
            orderProduct.serveAllComponents(servedCount)
        } else {
            orderProduct.servedCount = servedCount
            orderProduct.isServed = orderProduct.servedCount == orderProduct.quantity
        }

        val saved = orderService.saveOrderProductAndSendWebsocketMessage(orderProduct)
        eventPublisher.publishEvent(
            OrderProductServedCountChangedEvent(
                orderProduct.order.workspace.id,
                orderProduct.id,
                before,
                orderProduct.servedCount
            )
        )
        return OrderProductDto.of(saved)
    }

    @Transactional
    fun changeOrderProductComponentServedCount(
        username: String,
        workspaceId: Long,
        orderProductComponentId: Long,
        servedCount: Int
    ): OrderProductDto {
        workspaceService.checkAccessible(username, workspaceId)

        // 세트 서빙 수는 다른 구성품 값으로 계산한다. 같은 세트를 동시에 서빙해도 어긋나지 않게 구성품은 id로 부모만 찾고,
        // 부모 행을 잠근 뒤에 구성품을 읽는다. 잠그기 전에 엔티티를 읽어 두면 그사이 바뀐 값을 못 보고 UPDATE가 빠질 수 있다.
        val orderProductId = orderService.getOrderProductIdOfComponent(orderProductComponentId)
        val orderProduct = orderService.lockOrderProduct(orderProductId)
        if (orderProduct.order.workspace.id != workspaceId) {
            throw CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)
        }
        val component = orderProduct.components.first { it.id == orderProductComponentId }
        if (servedCount !in 0..component.totalQuantity()) throw CustomException(ErrorCode.INVALID_INPUT)

        val componentBefore = component.servedCount
        val setBefore = orderProduct.servedCount
        component.servedCount = servedCount
        orderProduct.recalculateServedCountFromComponents()

        val saved = orderService.saveOrderProductAndSendWebsocketMessage(orderProduct)
        // 같은 값이면 ChangeLogService.record가 거르므로 항상 발행한다.
        eventPublisher.publishEvent(
            OrderProductComponentServedCountChangedEvent(workspaceId, component.id, componentBefore, servedCount)
        )
        eventPublisher.publishEvent(
            OrderProductServedCountChangedEvent(workspaceId, orderProduct.id, setBefore, orderProduct.servedCount)
        )
        return OrderProductDto.of(saved)
    }

    fun resetOrderNumber(username: String, workspaceId: Long) {
        workspaceService.checkAccessible(username, workspaceId)

        orderService.resetOrderNumber(workspaceId)
        log.info("[AUDIT] action=RESET_ORDER_NUMBER workspaceId={}", workspaceId)
    }

    fun getOrderPricePrefixSum(
        username: String,
        workspaceId: Long,
        startDate: LocalDateTime?,
        endDate: LocalDateTime?,
        status: String?
    ): List<OrderPrefixSumPrice> {
        workspaceService.checkAccessible(username, workspaceId)

        val parsedStatuses = status?.let { listOf(OrderStatus.valueOf(it)) }

        val orders = orderService.getAllOrdersByCondition(
            workspaceId,
            startDate,
            endDate,
            parsedStatuses,
            null
        )

        val grouped = orders
            .groupBy { it.createdAt!!.truncatedTo(ChronoUnit.HOURS) }
            .toSortedMap()

        var sum = 0L
        return grouped.map { (time, ordersAtTime) ->
            sum += ordersAtTime.sumOf { it.totalPrice }
            OrderPrefixSumPrice(time, sum)
        }
    }

    fun getOrderHourlyPrice(
        username: String,
        workspaceId: Long,
        startDate: LocalDateTime,
        endDate: LocalDateTime,
        status: String?
    ): List<OrderHourlyPrice> {
        workspaceService.checkAccessible(username, workspaceId)

        val parsedStatuses = status?.let { listOf(OrderStatus.valueOf(it)) }

        val orders = orderService.getAllOrdersByCondition(
            workspaceId,
            startDate,
            endDate,
            parsedStatuses,
            null
        )

        val grouped = orders
            .groupBy { it.createdAt!!.truncatedTo(ChronoUnit.HOURS) }
            .toSortedMap()

        return grouped.map { (time, ordersAtTime) ->
            OrderHourlyPrice(time, ordersAtTime.sumOf { it.totalPrice }.toLong())
        }
    }

    @Transactional
    fun startOrderSession(
        username: String,
        workspaceId: Long,
        tableNumber: Int
    ): OrderSessionDto {
        workspaceService.checkAccessible(username, workspaceId)

        val workspace = workspaceService.getWorkspace(workspaceId)
        val setting = workspace.workspaceSetting
        val table = workspaceService.getWorkspaceTable(workspace, tableNumber)

        if (table.orderSession != null) throw CustomException(ErrorCode.ORDER_SESSION_ALREADY_EXIST)

        val orderSession = orderService.createOrderSession(workspace, table, setting)
        table.orderSession = orderSession
        workspaceService.saveWorkspaceTable(table)

        return OrderSessionDto.of(
            orderSession
        )
    }

    @Transactional
    fun updateOrderSessionExpectedEndAt(
        username: String,
        workspaceId: Long,
        orderSessionId: Long,
        expectedEndAt: LocalDateTime,
    ): OrderSessionDto {
        workspaceService.checkAccessible(username, workspaceId)

        val orderSession = orderService.getOrderSession(orderSessionId)
        workspaceService.checkAccessible(username, orderSession.workspace.id)
        val before = orderSession.expectedEndAt
        orderSession.expectedEndAt = expectedEndAt

        val saved = orderService.saveOrderSession(orderSession)
        eventPublisher.publishEvent(
            OrderSessionExpectedEndAtChangedEvent(orderSession.workspace.id, orderSession.id, before, expectedEndAt)
        )
        return OrderSessionDto.of(saved)
    }

    @Transactional(rollbackFor = [CustomException::class])
    fun endOrderSession(
        username: String,
        workspaceId: Long,
        tableNumber: Int,
        orderSessionId: Long,
        isGhost: Boolean? = null
    ): OrderSessionDto {
        workspaceService.checkAccessible(username, workspaceId)

        val orderSession = orderService.getOrderSession(orderSessionId)
        if (orderSession.workspace.id != workspaceId) throw CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

        val table = workspaceService.getWorkspaceTable(
            workspaceService.getWorkspace(workspaceId),
            tableNumber
        )
        // 오래된 화면에서 온 종료 요청이 그사이 시작된 다른 세션을 테이블에서 떼어내면 안 된다.
        if (table.orderSession?.id == orderSession.id) {
            table.orderSession = null
            workspaceService.saveWorkspaceTable(table)
        }

        if (orderSession.endAt != null) return OrderSessionDto.of(orderSession)

        orderSession.endAt = LocalDateTime.now()

        val orders = orderService.getAllOrdersByOrderSession(orderSession)
        val validOrders = orders.filter { it.status != OrderStatus.CANCELLED }

        if (validOrders.isEmpty()) {
            if (isGhost == null) {
                throw CustomException(ErrorCode.EMPTY_ORDER_SESSION)
            }
            orderSession.ghostType = if (isGhost) GhostType.USER else GhostType.NONE
        } else {
            orderSession.ghostType = GhostType.NONE
            orderSession.customerName = validOrders.first().customerName
        }

        orderSession.totalOrderPrice = validOrders.sumOf { it.totalPrice.toLong() }
        orderSession.orderCount = validOrders.size

        val start = orderSession.createdAt
        orderSession.usageTime = ChronoUnit.MINUTES.between(start, orderSession.endAt).toInt()

        return OrderSessionDto.of(orderService.saveOrderSession(orderSession))
    }

    fun getOrdersByOrderSession(
        username: String,
        workspaceId: Long,
        orderSessionId: Long
    ): List<OrderDto> {
        workspaceService.checkAccessible(username, workspaceId)

        val orderSession = orderService.getOrderSession(orderSessionId)

        workspaceService.checkAccessible(username, orderSession.workspace.id)

        return orderService.getAllOrdersByOrderSession(orderSession).map { OrderDto.of(it) }
    }

    fun isOrderAvailable(workspaceId: Long, tableNumber: Int): Boolean {
        val workspace = workspaceService.getWorkspace(workspaceId)
        val table = workspaceService.getWorkspaceTable(workspace, tableNumber)

        val isOrderSessionStarted = table.orderSession != null
        return isOrderSessionStarted
    }

    fun getAllOrdersGlobal(
        workspaceId: Long?,
        startDate: LocalDateTime?,
        endDate: LocalDateTime?,
        statuses: List<String>?,
        page: Int,
        size: Int
    ): org.springframework.data.domain.Page<SuperAdminOrderDto> {
        val parsedStatuses = statuses?.map { OrderStatus.valueOf(it) }
        val pageable = org.springframework.data.domain.PageRequest.of(page, size)
        return orderService.getAllOrdersGlobal(workspaceId, startDate, endDate, parsedStatuses, pageable)
            .map { SuperAdminOrderDto.of(it) }
    }

    companion object {
        // 한 주문에서 상품 하나를 이보다 많이 담는 경우는 없다.
        const val MAX_ORDER_QUANTITY = 999
    }
}