package com.kioschool.kioschoolapi.order.repository

import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.repository.CustomOrderRepository
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.common.enums.OrderStatus
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.querydsl.jpa.impl.JPAQueryFactory
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy
import org.springframework.boot.orm.jpa.hibernate.SpringImplicitNamingStrategy
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter
import java.time.LocalDateTime

/**
 * 쿼리 조건은 mock으로 확인할 수 없어 메모리 DB(H2)에 실제로 실행한다. 스프링 컨텍스트는 띄우지 않는다.
 * 테이블은 엔티티로 만들므로 Liquibase changelog나 PostgreSQL 전용 동작은 검증하지 않는다.
 */
class CustomOrderRepositoryTest : DescribeSpec({
    val factoryBean = LocalContainerEntityManagerFactoryBean().apply {
        dataSource = DriverManagerDataSource("jdbc:h2:mem:custom-order-repository;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
        setPackagesToScan("com.kioschool.kioschoolapi")
        jpaVendorAdapter = HibernateJpaVendorAdapter()
        setJpaPropertyMap(
            mapOf(
                "hibernate.hbm2ddl.auto" to "create-only",
                "hibernate.hbm2ddl.halt_on_error" to true,
                "hibernate.physical_naming_strategy" to CamelCaseToUnderscoresNamingStrategy::class.java.name,
                "hibernate.implicit_naming_strategy" to SpringImplicitNamingStrategy::class.java.name,
                // order, user는 H2 예약어라 따옴표가 필요하다.
                "hibernate.auto_quote_keyword" to true,
            )
        )
        afterPropertiesSet()
    }
    val entityManager = factoryBean.`object`!!.createEntityManager()
    val sut = CustomOrderRepository(JPAQueryFactory(entityManager))

    beforeEach { entityManager.transaction.begin() }
    afterEach {
        entityManager.transaction.rollback()
        entityManager.clear()
    }
    afterSpec {
        entityManager.close()
        factoryBean.destroy()
    }

    val start = LocalDateTime.of(2026, 5, 20, 9, 0)
    val end = LocalDateTime.of(2026, 5, 21, 9, 0)

    fun <T : BaseEntity> persist(entity: T, at: LocalDateTime = start): T = entity.apply {
        createdAt = at
        updatedAt = at
        entityManager.persist(this)
    }

    fun newWorkspace(): Workspace {
        val owner = persist(
            User(loginId = "test", loginPassword = "test", name = "test", email = null, role = UserRole.ADMIN, members = mutableListOf())
        )
        return persist(Workspace(name = "test", owner = owner, workspaceSetting = persist(WorkspaceSetting())))
    }

    fun order(workspace: Workspace, price: Int, at: LocalDateTime, status: OrderStatus = OrderStatus.PAID) = persist(
        Order(workspace, 1, "손님", totalPrice = price, status = status, orderNumber = 1, orderSession = null),
        at
    )

    describe("getSalesSum") {
        it("취소된 주문은 빼고 더한다") {
            val workspace = newWorkspace()
            order(workspace, 1000, start.plusHours(10), OrderStatus.NOT_PAID)
            order(workspace, 2000, start.plusHours(10), OrderStatus.PAID)
            order(workspace, 4000, start.plusHours(10), OrderStatus.SERVED)
            order(workspace, 8000, start.plusHours(10), OrderStatus.CANCELLED)

            sut.getSalesSum(workspace.id, start, end) shouldBe 7000L
        }

        it("다른 주점의 주문은 더하지 않는다") {
            val workspace = newWorkspace()
            order(workspace, 1000, start.plusHours(10))
            order(newWorkspace(), 2000, start.plusHours(10))

            sut.getSalesSum(workspace.id, start, end) shouldBe 1000L
        }

        it("기간 밖의 주문은 더하지 않는다") {
            val workspace = newWorkspace()
            order(workspace, 1000, start.minusSeconds(1))
            order(workspace, 2000, start)
            order(workspace, 4000, end.minusSeconds(1))
            order(workspace, 8000, end.plusSeconds(1))

            sut.getSalesSum(workspace.id, start, end) shouldBe 6000L
        }

        it("주문이 없으면 0을 돌려준다") {
            sut.getSalesSum(newWorkspace().id, start, end) shouldBe 0L
        }
    }
})
