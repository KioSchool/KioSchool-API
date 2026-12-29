package com.kioschool.kioschoolapi.domain.benchmark.repository

import com.kioschool.kioschoolapi.domain.benchmark.dto.BenchmarkDay
import com.kioschool.kioschoolapi.domain.statistics.dto.PopularProducts
import com.kioschool.kioschoolapi.domain.statistics.entity.DailyOrderStatistic
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.workspace.dto.common.WorkspaceTableCount
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceTable
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceTableRepository
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy
import org.springframework.boot.orm.jpa.hibernate.SpringImplicitNamingStrategy
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter
import java.time.LocalDate
import java.time.LocalDateTime

/** 쿼리 조건은 mock으로 확인할 수 없어 메모리 DB(H2)에 실제로 실행한다(FestivalPassRepositoryTest와 같은 방식). */
class BenchmarkDayRepositoryTest : DescribeSpec({
    val factoryBean = LocalContainerEntityManagerFactoryBean().apply {
        dataSource = DriverManagerDataSource("jdbc:h2:mem:benchmark-day-repository;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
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
    val statisticRepository = repositoryFactory.getRepository(DailyOrderStatisticRepository::class.java)
    val tableRepository = repositoryFactory.getRepository(WorkspaceTableRepository::class.java)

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
    val now = LocalDateTime.of(2027, 5, 21, 12, 0)

    fun <T : BaseEntity> persist(entity: T): T = entity.apply {
        createdAt = now
        updatedAt = now
        entityManager.persist(this)
    }

    fun newWorkspace(
        ownerRole: UserRole = UserRole.ADMIN,
        tableCount: Int = 1,
        excludedFromBenchmark: Boolean = false
    ): Workspace {
        val owner = persist(
            User(
                loginId = "owner",
                loginPassword = "test",
                name = "owner",
                email = null,
                role = ownerRole,
                members = mutableListOf()
            )
        )
        val setting = WorkspaceSetting().apply {
            createdAt = now
            updatedAt = now
        }
        return persist(
            Workspace(
                name = "공대 주점",
                owner = owner,
                tableCount = tableCount,
                workspaceSetting = setting,
                excludedFromBenchmark = excludedFromBenchmark
            )
        )
    }

    fun newDay(
        workspace: Workspace,
        totalOrders: Int = 15,
        totalRevenue: Long = 300_000,
        usedTableCount: Int? = 12,
        firstOrderAt: LocalDateTime? = date.atTime(18, 46),
        lastOrderAt: LocalDateTime? = date.atTime(23, 35),
        excludedFromCalendar: Boolean = false
    ) = persist(
        DailyOrderStatistic(
            workspace = workspace,
            referenceDate = date,
            totalSalesVolume = 0,
            totalRevenue = totalRevenue,
            averageOrderAmount = 0,
            totalOrders = totalOrders,
            averageOrdersPerTable = 0.0,
            tableTurnoverRate = 0.0,
            averageStayTimeMinutes = 0.0,
            previousDayComparison = null,
            salesByHour = emptyList(),
            popularProducts = PopularProducts(emptyList(), emptyList(), emptyList()),
            excludedFromCalendar = excludedFromCalendar,
            usedTableCount = usedTableCount,
            firstOrderAt = firstOrderAt,
            lastOrderAt = lastOrderAt,
            stayMinutesMedian = 63,
            servingMinutesMedian = 7,
            soldMenuCount = 11
        )
    )

    describe("findBenchmarkDays") {
        it("15건 이상 주문받은 날은 넣는다") {
            val workspace = newWorkspace()
            newDay(workspace)

            statisticRepository.findBenchmarkDays(15) shouldBe
                listOf(
                    BenchmarkDay(
                        workspaceId = workspace.id,
                        ownerId = workspace.owner.id,
                        date = date,
                        usedTableCount = 12,
                        totalOrders = 15,
                        totalRevenue = 300_000,
                        firstOrderAt = date.atTime(18, 46),
                        lastOrderAt = date.atTime(23, 35),
                        stayMinutes = 63,
                        servingMinutes = 7,
                        soldMenuCount = 11
                    )
                )
        }

        it("주문이 14건이면 뺀다") {
            newDay(newWorkspace(), totalOrders = 14)

            statisticRepository.findBenchmarkDays(15).shouldBeEmpty()
        }

        it("매출이 0원이면 뺀다") {
            newDay(newWorkspace(), totalRevenue = 0)

            statisticRepository.findBenchmarkDays(15).shouldBeEmpty()
        }

        it("숨긴 날이면 뺀다") {
            newDay(newWorkspace(), excludedFromCalendar = true)

            statisticRepository.findBenchmarkDays(15).shouldBeEmpty()
        }

        it("쓴 테이블 수가 비어 있으면 뺀다") {
            newDay(newWorkspace(), usedTableCount = null)

            statisticRepository.findBenchmarkDays(15).shouldBeEmpty()
        }

        it("첫 주문이나 마지막 주문 시각이 비어 있으면 뺀다") {
            newDay(newWorkspace(), firstOrderAt = null)
            newDay(newWorkspace(), lastOrderAt = null)

            statisticRepository.findBenchmarkDays(15).shouldBeEmpty()
        }

        it("팀 계정의 주점이면 뺀다") {
            newDay(newWorkspace(ownerRole = UserRole.SUPER_ADMIN))

            statisticRepository.findBenchmarkDays(15).shouldBeEmpty()
        }

        it("비교에서 뺀 주점이면 뺀다") {
            newDay(newWorkspace(excludedFromBenchmark = true))

            statisticRepository.findBenchmarkDays(15).shouldBeEmpty()
        }
    }

    describe("countByEachWorkspace") {
        it("테이블을 줄인 주점도 만들어 둔 테이블을 모두 센다") {
            val workspace = newWorkspace(tableCount = 2)
            (1..3).forEach { persist(WorkspaceTable(workspace, it, "hash-$it")) }

            tableRepository.countByEachWorkspace() shouldBe listOf(WorkspaceTableCount(workspace.id, 3))
        }
    }
})
