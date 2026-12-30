package com.kioschool.kioschoolapi.domain.benchmark.repository

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkMenuSale
import com.kioschool.kioschoolapi.domain.benchmark.entity.MenuPriceBenchmark
import com.kioschool.kioschoolapi.domain.menuname.dto.MenuNameCandidate
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuGroup
import com.kioschool.kioschoolapi.domain.menuname.entity.MenuName
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuGroupCode
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuKind
import com.kioschool.kioschoolapi.domain.menuname.enums.MenuNameDecidedBy
import com.kioschool.kioschoolapi.domain.menuname.repository.MenuGroupRepository
import com.kioschool.kioschoolapi.domain.menuname.repository.MenuNameRepository
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.entity.OrderProduct
import com.kioschool.kioschoolapi.domain.order.repository.OrderProductRepository
import com.kioschool.kioschoolapi.domain.product.entity.Product
import com.kioschool.kioschoolapi.domain.product.repository.ProductRepository
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.factory.newH2EntityManagerFactory
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.common.enums.OrderStatus
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory
import java.time.LocalDate
import java.time.LocalDateTime

/** 묶어서 세는 쿼리와 칸 이름은 mock으로 확인할 수 없어 메모리 DB(H2)에 실제로 실행한다. */
class MenuPriceRepositoryTest : DescribeSpec({
    val factoryBean = newH2EntityManagerFactory("menu-price-repository")
    val entityManager = factoryBean.`object`!!.createEntityManager()
    val repositoryFactory = JpaRepositoryFactory(entityManager)
    val orderProductRepository = repositoryFactory.getRepository(OrderProductRepository::class.java)
    val productRepository = repositoryFactory.getRepository(ProductRepository::class.java)
    val menuNameRepository = repositoryFactory.getRepository(MenuNameRepository::class.java)
    val menuGroupRepository = repositoryFactory.getRepository(MenuGroupRepository::class.java)
    val priceRepository = repositoryFactory.getRepository(MenuPriceBenchmarkRepository::class.java)

    beforeEach { entityManager.transaction.begin() }
    afterEach {
        entityManager.transaction.rollback()
        entityManager.clear()
    }
    afterSpec {
        entityManager.close()
        factoryBean.destroy()
    }

    val date = LocalDate.of(2027, 5, 20)

    fun <T : BaseEntity> persist(entity: T, at: LocalDateTime = date.atTime(20, 0)): T = entity.apply {
        createdAt = at
        updatedAt = at
        entityManager.persist(this)
    }

    fun newWorkspace(): Workspace {
        val owner = persist(User("owner", "test", "owner", null, UserRole.ADMIN, members = mutableListOf()))
        val setting = WorkspaceSetting().apply { createdAt = date.atStartOfDay(); updatedAt = date.atStartOfDay() }
        return persist(Workspace(name = "공대 주점", owner = owner, workspaceSetting = setting))
    }

    fun order(workspace: Workspace, at: LocalDateTime, status: OrderStatus = OrderStatus.SERVED, items: (Order) -> List<OrderProduct>) {
        val order = persist(
            Order(
                workspace = workspace, tableNumber = 1, customerName = "손님", orderNumber = 1, totalPrice = 0,
                orderSession = null, status = status
            ),
            at
        )
        items(order).forEach { persist(it, at) }
    }

    it("주점, 영업일, 이름, 가격이 같은 것끼리 개수를 더한다. 새벽 주문은 전날이고 취소된 주문은 뺀다") {
        val workspace = newWorkspace()
        order(workspace, date.atTime(21, 0)) { listOf(OrderProduct(it, 1, "라면", 4_000, 2), OrderProduct(it, 2, "A세트", 20_000, 1, discountPrice = 0)) }
        order(workspace, date.plusDays(1).atTime(1, 0)) { listOf(OrderProduct(it, 1, "라면", 4_000, 3)) }
        order(workspace, date.plusDays(1).atTime(9, 0)) { listOf(OrderProduct(it, 1, "라면", 4_000, 7)) }
        order(workspace, date.atTime(22, 0), OrderStatus.CANCELLED) { listOf(OrderProduct(it, 1, "라면", 4_000, 100)) }
        order(workspace, date.atTime(8, 59)) { listOf(OrderProduct(it, 1, "라면", 4_000, 50)) }
        entityManager.flush()

        orderProductRepository.findBenchmarkMenuSales(date.atTime(9, 0), date.plusDays(2).atTime(9, 0)) shouldContainExactlyInAnyOrder
            listOf(
                BenchmarkMenuSale(workspace.id, date, "라면", 4_000, null, 5),
                BenchmarkMenuSale(workspace.id, date, "A세트", 20_000, 0, 1),
                BenchmarkMenuSale(workspace.id, date.plusDays(1), "라면", 4_000, null, 7)
            )
    }

    it("그 뒤로 고친 상품의 이름만 준다") {
        val workspace = newWorkspace()
        persist(Product("라면", "", 4_000, workspace = workspace), date.atStartOfDay())
        persist(Product("황도", "", 5_000, workspace = workspace), date.atStartOfDay().minusSeconds(1))
        entityManager.flush()

        productRepository.findMenuNamesUpdatedSince(date.atStartOfDay()) shouldBe listOf(MenuNameCandidate("라면", 4_000))
    }

    it("이름으로 적어 둔 묶음을 찾는다. 모르는 이름도 적어 둘 수 있다") {
        persist(MenuName("별밤", null, MenuNameDecidedBy.AI))
        persist(MenuName("교수님의눈물", MenuGroupCode.RAMYEON.name, MenuNameDecidedBy.MANUAL))
        entityManager.flush()
        entityManager.clear()

        menuNameRepository.findAllByNormalizedNameIn(setOf("별밤", "교수님의눈물", "라면"))
            .map { it.normalizedName to it.menuGroupCode } shouldContainExactlyInAnyOrder
            listOf("별밤" to null, "교수님의눈물" to MenuGroupCode.RAMYEON.name)
    }

    it("묶음을 넣은 순서로 주고, 다른 묶음이 쓰는 이름인지 알려 준다") {
        val peach = persist(MenuGroup("CANNED_PEACH", "황도", MenuKind.FOOD, comparable = true))
        val omelet = persist(MenuGroup("added-1", "오믈렛", MenuKind.FOOD, comparable = true))
        entityManager.flush()

        menuGroupRepository.findAllByOrderById().map { it.label } shouldBe listOf("황도", "오믈렛")
        menuGroupRepository.existsByLabelAndIdNot("황도", omelet.id) shouldBe true
        menuGroupRepository.existsByLabelAndIdNot("황도", peach.id) shouldBe false
        menuGroupRepository.existsByLabel("없는 묶음") shouldBe false
    }

    it("칸 이름이 만들어 둔 표와 같다") {
        persist(MenuPriceBenchmark(MenuGroupCode.RAMYEON.name, 20, 3_500, 4_000, 5_000, 0.1, 0.2))
        entityManager.flush()

        entityManager.createNativeQuery("select price_p25, price_median, price_p75 from menu_price_benchmark")
            .singleResult shouldBe arrayOf<Any>(3_500, 4_000, 5_000)
        priceRepository.deleteAllInBatch()
        priceRepository.count() shouldBe 0
    }
})
