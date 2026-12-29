package com.kioschool.kioschoolapi.factory

import com.kioschool.kioschoolapi.domain.account.entity.Account
import com.kioschool.kioschoolapi.domain.account.entity.Bank
import com.kioschool.kioschoolapi.domain.email.entity.EmailCode
import com.kioschool.kioschoolapi.domain.email.entity.EmailDomain
import com.kioschool.kioschoolapi.domain.email.enum.EmailKind
import com.kioschool.kioschoolapi.domain.inquiry.entity.Inquiry
import com.kioschool.kioschoolapi.domain.inquiry.enum.InquiryStatus
import com.kioschool.kioschoolapi.domain.mailbox.entity.MailThread
import com.kioschool.kioschoolapi.domain.mailbox.enum.MailDirection
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.entity.OrderProduct
import com.kioschool.kioschoolapi.domain.order.entity.OrderProductComponent
import com.kioschool.kioschoolapi.domain.order.entity.OrderSession
import com.kioschool.kioschoolapi.domain.product.entity.Product
import com.kioschool.kioschoolapi.domain.product.entity.ProductCategory
import com.kioschool.kioschoolapi.domain.product.entity.SetComponent
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.user.entity.UserSession
import com.kioschool.kioschoolapi.domain.workspace.entity.*
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.common.enums.ProductStatus
import com.kioschool.kioschoolapi.global.common.enums.ProductType
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import java.time.LocalDateTime
import kotlin.reflect.full.superclasses

object SampleEntity {
    val user = User(
        loginId = "test",
        loginPassword = "test",
        name = "test",
        email = "test@test.com",
        role = UserRole.ADMIN,
        accountUrl = "test",
        members = mutableListOf()
    )

    val otherUser = User(
        loginId = "test2",
        loginPassword = "test2",
        name = "test2",
        email = "test2@other.com",
        role = UserRole.ADMIN,
        accountUrl = "test2",
        members = mutableListOf()
    )

    fun userWithId(id: Long) = user.apply { setId(id) }

    fun newMailThread(
        resendThreadId: String = "thread-1",
        workspace: Workspace? = null,
        lastMessageAt: LocalDateTime = LocalDateTime.of(2026, 11, 1, 12, 0),
        lastDirection: MailDirection = MailDirection.INBOUND,
        lastReadAt: LocalDateTime? = null,
        resolvedAt: LocalDateTime? = null,
        spamAt: LocalDateTime? = null,
    ) = MailThread(
        resendThreadId = resendThreadId,
        subject = "제목",
        workspace = workspace,
        counterpartEmail = "owner@test.com",
        counterpartName = "사장",
        lastMessageAt = lastMessageAt,
        lastDirection = lastDirection,
        lastReadAt = lastReadAt,
        resolvedAt = resolvedAt,
        spamAt = spamAt,
        purgeAt = lastMessageAt.plusDays(365),
    )

    val workspaceSetting = WorkspaceSetting()

    val workspace = Workspace(
        name = "test",
        owner = user,
        workspaceSetting = workspaceSetting,
    )

    val workspaceImage1 = WorkspaceImage(
        workspace = workspace,
        url = "test"
    ).apply { setId(1) }

    val workspaceImage2 = WorkspaceImage(
        workspace = workspace,
        url = "test2"
    ).apply { setId(2) }

    val workspaceImage3 = WorkspaceImage(
        workspace = workspace,
        url = "test3"
    ).apply { setId(3) }

    val workspaceImages = listOf(workspaceImage1, workspaceImage2, workspaceImage3)

    fun workspace(user: User) = Workspace(
        name = "test",
        owner = user,
        workspaceSetting = workspaceSetting,
    )

    val workspaceInvitation = WorkspaceInvitation(
        workspace = workspace,
        user = user
    )

    fun workspaceInvitation(user: User, workspace: Workspace) = WorkspaceInvitation(
        workspace = workspace,
        user = user
    )

    val workspaceMember = WorkspaceMember(
        workspace = workspace,
        user = user
    )

    fun workspaceMember(user: User, workspace: Workspace) = WorkspaceMember(
        workspace = workspace,
        user = user
    )

    fun workspaceWithId(id: Long) = workspace.apply { setId(id) }

    val productCategory = ProductCategory(
        name = "test",
        workspace = workspace
    ).apply { setId(1) }

    val productCategory2 = ProductCategory(
        name = "test2",
        workspace = workspace
    ).apply { setId(2) }

    val productCategory3 = ProductCategory(
        name = "test3",
        workspace = workspace
    ).apply { setId(3) }

    fun productCategoryWithId(id: Long) = productCategory.apply { setId(id) }

    val productCategories = listOf(productCategory, productCategory2, productCategory3)

    val product = Product(
        name = "test",
        description = "test",
        price = 1000,
        imageUrl = "testImageUrl",
        workspace = workspace,
        productCategory = productCategory
    )

    fun productWithId(id: Long) = product.apply { setId(id) }

    val orderSession = OrderSession(
        workspace = workspace,
        tableNumber = 1,
        expectedEndAt = null
    )

    val order1 = Order(
        workspace,
        0,
        "test",
        orderNumber = 1,
        totalPrice = 1000,
        orderSession = orderSession
    )

    val orderProduct1 = OrderProduct(
        order = order1,
        productId = product.id,
        productName = product.name,
        productPrice = product.price,
        quantity = 1
    )

    val order2 = Order(
        workspace,
        0,
        "test",
        orderNumber = 2,
        totalPrice = 3000,
        orderSession = orderSession
    )

    val orderProduct2 = OrderProduct(
        order = order2,
        productId = product.id,
        productName = product.name,
        productPrice = product.price,
        quantity = 3
    )

    val order3 = Order(
        workspace,
        0,
        "test",
        orderNumber = 3,
        totalPrice = 2000,
        orderSession = orderSession
    )

    val orderProduct3 = OrderProduct(
        order = order3,
        productId = product.id,
        productName = product.name,
        productPrice = product.price,
        quantity = 2
    )

    val emailDomain = EmailDomain(
        name = "test",
        domain = "test.com"
    )

    val emailCode = EmailCode(
        email = "test@test.com",
        code = "123456789",
        kind = EmailKind.REGISTER
    )

    val bank = Bank(
        name = "test",
        code = "123"
    )

    val account = Account(
        bank = bank,
        accountNumber = "123456789",
        accountHolder = "test"
    )

    val workspaceTable = WorkspaceTable(
        workspace = workspace,
        tableNumber = 1,
        tableHash = "testHash"
    )

    fun workspaceTableWithId(
        id: Long,
        tableNumber: Int = 1,
        positionX: Int? = null,
        positionY: Int? = null
    ) = WorkspaceTable(
        workspace = workspace,
        tableNumber = tableNumber,
        tableHash = "testHash$tableNumber",
        positionX = positionX,
        positionY = positionY
    ).apply { setId(id) }

    val testSession1 = OrderSession(
        workspace = workspace,
        tableNumber = 1,
        expectedEndAt = null
    ).apply { setId(1L) }

    val testSession2 = OrderSession(
        workspace = workspace,
        tableNumber = 1,
        expectedEndAt = null
    ).apply { setId(2L) }

    val order1s1 = Order(
        workspace = workspace,
        tableNumber = 1,
        customerName = "c1",
        orderNumber = 1,
        totalPrice = 1000,
        orderSession = testSession1
    ).apply { setId(10L) }

    val order2s1 = Order(
        workspace = workspace,
        tableNumber = 1,
        customerName = "c2",
        orderNumber = 2,
        totalPrice = 2000,
        orderSession = testSession1
    ).apply { setId(11L) }

    val order1s2 = Order(
        workspace = workspace,
        tableNumber = 1,
        customerName = "c3",
        orderNumber = 3,
        totalPrice = 3000,
        orderSession = testSession2
    ).apply { setId(20L) }

    fun newInquiry(
        id: Long = 1L,
        status: InquiryStatus = InquiryStatus.PENDING,
        replyEmail: String = "customer@example.com",
        purgeAt: LocalDateTime = LocalDateTime.of(2027, 1, 1, 0, 0),
    ) = Inquiry(
        title = "결제 문의",
        content = "결제 후 화면이 멈췄습니다.",
        replyEmail = replyEmail,
        privacyAgreedAt = LocalDateTime.of(2026, 8, 29, 12, 0),
        purgeAt = purgeAt,
        status = status,
    ).apply { setId(id) }

    fun orderSessionWithId(
        id: Long,
        tableNumber: Int = 1,
        orderCount: Int = 0,
        totalOrderPrice: Long = 0
    ) = OrderSession(
        workspace = workspace,
        tableNumber = tableNumber,
        expectedEndAt = null,
        orderCount = orderCount,
        totalOrderPrice = totalOrderPrice
    ).apply { setId(id) }

    fun userSession(
        id: Long = 1L,
        tokenHash: String,
        expiresAt: LocalDateTime,
        previousTokenHash: String? = null,
        rotatedAt: LocalDateTime? = null,
    ) = UserSession(
        user = user,
        tokenHash = tokenHash,
        expiresAt = expiresAt,
        previousTokenHash = previousTokenHash,
        rotatedAt = rotatedAt,
    ).apply { setId(id) }

    // 공유 workspace는 다른 테스트가 id를 바꾸므로 세트 메뉴 팩토리는 id 1짜리 새 주점을 기본으로 쓴다.
    fun newWorkspace(id: Long) = workspace(user).apply { setId(id) }

    fun newProduct(
        id: Long,
        name: String = "product$id",
        status: ProductStatus = ProductStatus.SELLING,
        price: Int = 1000,
        workspace: Workspace = newWorkspace(1),
    ) = Product(name = name, description = "", price = price, status = status, workspace = workspace)
        .apply { setId(id) }

    /** 그 시각에 들어온 주문. 메뉴 하나는 SalesItem이다. */
    fun newSalesOrder(
        id: Long,
        at: LocalDateTime,
        vararg items: SalesItem,
        tableNumber: Int = 1,
        orderSession: OrderSession? = null
    ) = Order(
        workspace = newWorkspace(1),
        tableNumber = tableNumber,
        customerName = "test",
        orderNumber = id,
        totalPrice = items.sumOf { it.price * it.quantity },
        orderSession = orderSession
    ).apply {
        setId(id)
        createdAt = at
        items.forEach {
            orderProducts.add(
                OrderProduct(this, it.productId, it.name, it.price, it.quantity, totalPrice = it.price * it.quantity)
            )
        }
    }

    data class SalesItem(val productId: Long, val quantity: Int = 1, val price: Int = 1000, val name: String = "product$productId")

    // 연결 상품 목록의 원소 하나가 구성품 하나. null이면 연결 상품 없는 구성품
    fun newSetProduct(
        id: Long,
        conditionProducts: List<Product?>,
        status: ProductStatus = ProductStatus.SELLING,
        originalPrice: Int = 28000,
        discountPrice: Int = 3000,
        workspace: Workspace = newWorkspace(1),
    ) = Product(
        name = "set$id",
        description = "",
        price = originalPrice - discountPrice,
        status = status,
        workspace = workspace,
        type = ProductType.SET,
        originalPrice = originalPrice,
        discountPrice = discountPrice,
    ).apply {
        setId(id)
        conditionProducts.forEachIndexed { i, condition ->
            components.add(SetComponent(this, "component$i", 1, i, condition).apply { setId(100L + i) })
        }
    }

    // 세트 20(25000원, 할인 3000원)을 quantity개 주문한 항목. 구성품 수량은 componentQuantities 순서대로
    fun newSetOrderProduct(
        id: Long,
        quantity: Int,
        componentQuantities: List<Int>,
        order: Order = Order(
            workspace = newWorkspace(1),
            tableNumber = 1,
            customerName = "test",
            orderNumber = 1,
            orderSession = null
        ),
    ) = OrderProduct(
        order = order,
        productId = 20,
        productName = "set20",
        productPrice = 25000,
        quantity = quantity,
        totalPrice = 25000 * quantity,
        discountPrice = 3000,
    ).apply {
        setId(id)
        componentQuantities.forEachIndexed { i, componentQuantity ->
            components.add(
                OrderProductComponent(this, "component$i", componentQuantity, i).apply { setId(200L + i) }
            )
        }
    }

    private fun BaseEntity.setId(id: Long) {
        val f = this::class.superclasses.first().java.getDeclaredField("id")
        f.isAccessible = true
        f.set(this, id)
    }
}