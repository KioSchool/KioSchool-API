package com.kioschool.kioschoolapi.domain.salesrecord.repository

import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeLog
import com.kioschool.kioschoolapi.domain.changelog.entity.ChangeTargetType
import com.kioschool.kioschoolapi.domain.changelog.repository.ChangeLogRepository
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy
import org.springframework.boot.orm.jpa.hibernate.SpringImplicitNamingStrategy
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter
import java.time.LocalDateTime

/** 쿼리 조건은 mock으로 확인할 수 없어 메모리 DB(H2)에 실제로 실행한다(FestivalPassRepositoryTest와 같은 방식). */
class ProductStatusLogRepositoryTest : DescribeSpec({
    val factoryBean = LocalContainerEntityManagerFactoryBean().apply {
        dataSource = DriverManagerDataSource("jdbc:h2:mem:product-status-log-repository;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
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
    val repositoryFactory = JpaRepositoryFactory(entityManager)
    val repository = repositoryFactory.getRepository(ChangeLogRepository::class.java)

    beforeEach { entityManager.transaction.begin() }
    afterEach {
        entityManager.transaction.rollback()
        entityManager.clear()
    }
    afterSpec {
        entityManager.close()
        factoryBean.destroy()
    }

    val start = LocalDateTime.of(2027, 5, 20, 9, 0)
    val end = LocalDateTime.of(2027, 5, 21, 9, 0)

    fun saveLog(
        at: LocalDateTime = start.plusHours(1),
        workspaceId: Long = 1,
        targetType: ChangeTargetType = ChangeTargetType.PRODUCT,
        field: String = "status",
        newValue: String = "SOLD_OUT"
    ) = entityManager.persist(
        ChangeLog(workspaceId, targetType, 11, field, "SELLING", newValue).apply {
            createdAt = at
            updatedAt = at
        }
    )

    fun find() = repository.findProductStatusLogs(1, start, end)

    describe("findTableCountLogsSince") {
        it("그때부터 테이블 수를 바꾼 기록만 시각 순으로 읽는다") {
            fun save(at: LocalDateTime, field: String = "table_count", workspaceId: Long = 1) =
                saveLog(at, workspaceId, ChangeTargetType.WORKSPACE, field, "30")
            save(end.plusDays(3))
            save(start)
            save(start.minusSeconds(1))
            save(start.plusHours(1), field = "use_postpaid")
            save(start.plusHours(1), workspaceId = 2)

            repository.findTableCountLogsSince(1, start).map { it.createdAt } shouldBe listOf(start, end.plusDays(3))
        }
    }

    describe("findProductStatusLogs") {
        it("영업일이 시작한 때부터 끝나기 전까지 바뀐 것을 시각 순으로 읽는다") {
            saveLog(at = start.plusHours(3), newValue = "HIDDEN")
            saveLog(at = start)
            saveLog(at = end)
            saveLog(at = start.minusSeconds(1))

            find().map { it.createdAt to it.newValue } shouldBe
                listOf(start to "SOLD_OUT", start.plusHours(3) to "HIDDEN")
        }

        it("같은 시각이면 먼저 남은 것부터 읽는다") {
            saveLog(newValue = "SOLD_OUT")
            saveLog(newValue = "SELLING")

            find().map { it.newValue } shouldBe listOf("SOLD_OUT", "SELLING")
        }

        it("다른 주점의 기록은 읽지 않는다") {
            saveLog(workspaceId = 2)

            find().shouldBeEmpty()
        }

        it("상품 상태가 아닌 기록은 읽지 않는다") {
            saveLog(field = "price")
            saveLog(targetType = ChangeTargetType.ORDER)

            find().shouldBeEmpty()
        }
    }
})
