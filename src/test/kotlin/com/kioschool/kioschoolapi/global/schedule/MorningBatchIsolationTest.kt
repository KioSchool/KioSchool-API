package com.kioschool.kioschoolapi.global.schedule

import com.kioschool.kioschoolapi.domain.insight.property.InsightProperties
import com.kioschool.kioschoolapi.domain.insight.repository.DailyInsightCardRepository
import com.kioschool.kioschoolapi.domain.insight.service.CohortResolver
import com.kioschool.kioschoolapi.domain.insight.service.DailyInsightCardGenerationService
import com.kioschool.kioschoolapi.domain.insight.service.InsightScoringService
import com.kioschool.kioschoolapi.domain.insight.service.metric.MenuDiversityMetric
import com.kioschool.kioschoolapi.domain.order.entity.Order
import com.kioschool.kioschoolapi.domain.order.entity.OrderProduct
import com.kioschool.kioschoolapi.domain.order.entity.OrderSession
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.order.repository.OrderSessionRepository
import com.kioschool.kioschoolapi.domain.order.service.OrderService
import com.kioschool.kioschoolapi.domain.product.entity.Product
import com.kioschool.kioschoolapi.domain.statistics.dto.PopularProductItem
import com.kioschool.kioschoolapi.domain.statistics.dto.PopularProducts
import com.kioschool.kioschoolapi.domain.statistics.entity.DailyOrderStatistic
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.statistics.service.ServedTimeReader
import com.kioschool.kioschoolapi.domain.statistics.service.StatisticsCalculator
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceTable
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceRepository
import com.kioschool.kioschoolapi.domain.workspace.repository.WorkspaceTableRepository
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.kioschool.kioschoolapi.global.discord.service.DiscordService
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import jakarta.persistence.EntityManagerFactory
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy
import org.springframework.boot.orm.jpa.hibernate.SpringImplicitNamingStrategy
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.data.jpa.repository.config.EnableJpaAuditing
import org.springframework.data.jpa.repository.config.EnableJpaRepositories
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.orm.jpa.JpaTransactionManager
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean
import org.springframework.orm.jpa.SharedEntityManagerCreator
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.EnableTransactionManagement
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDate
import java.util.UUID
import javax.sql.DataSource

/**
 * 아침 배치에서 한 주점의 DB 오류가 다른 주점까지 되돌리지 않는지 확인한다.
 * 롤백은 mock으로 확인할 수 없어 메모리 DB(H2)에 실제로 저장하고, CHECK 제약을 걸어 한 주점의 저장만 실패시킨다.
 */
class MorningBatchIsolationTest : DescribeSpec({
    val context = AnnotationConfigApplicationContext(MorningBatchTestConfiguration::class.java)
    val scheduler = context.getBean(Scheduler::class.java)
    val orderService = context.getBean(OrderService::class.java)
    val discordService = context.getBean(DiscordService::class.java)
    val orderRepository = context.getBean(OrderRepository::class.java)
    val orderSessionRepository = context.getBean(OrderSessionRepository::class.java)
    val tableRepository = context.getBean(WorkspaceTableRepository::class.java)
    val statisticRepository = context.getBean(DailyOrderStatisticRepository::class.java)
    val cardRepository = context.getBean(DailyInsightCardRepository::class.java)
    val transactionTemplate = context.getBean(TransactionTemplate::class.java)
    val entityManager = SharedEntityManagerCreator.createSharedEntityManager(context.getBean(EntityManagerFactory::class.java))
    val jdbcTemplate = context.getBean(JdbcTemplate::class.java)

    val yesterday = LocalDate.now().minusDays(1)
    var failingTable: String? = null

    fun failSaving(table: String, condition: String) {
        jdbcTemplate.execute("ALTER TABLE $table ADD CONSTRAINT fail_one_workspace CHECK ($condition)")
        failingTable = table
    }

    fun <T> persist(create: () -> T): T = transactionTemplate.execute { create().also { entityManager.persist(it) } }!!

    fun newWorkspace(): Workspace {
        val owner = persist {
            User(UUID.randomUUID().toString(), "test", "test", null, UserRole.ADMIN, members = mutableListOf())
        }
        return persist { Workspace(name = "test", owner = owner, workspaceSetting = WorkspaceSetting()) }
    }

    // 끝나지 않은 어제 세션이 붙어 있는 테이블
    fun newTableInUse(workspace: Workspace): WorkspaceTable {
        val session = persist { OrderSession(workspace = workspace, expectedEndAt = yesterday.atTime(22, 0), tableNumber = 1) }
        return persist { WorkspaceTable(workspace, 1, UUID.randomUUID().toString(), session) }
    }

    fun newOrderYesterday(workspace: Workspace) {
        val order = persist {
            Order(workspace, 1, "test", totalPrice = 10_000, orderNumber = 1, orderSession = null).apply {
                orderProducts.add(OrderProduct(this, 1, "파전", 10_000, 1, totalPrice = 10_000))
            }
        }
        jdbcTemplate.update("UPDATE \"order\" SET created_at = ? WHERE id = ?", yesterday.atTime(20, 0), order.id)
    }

    fun newProduct(workspace: Workspace) = persist { Product(name = "파전", description = "", price = 10_000, workspace = workspace) }

    fun newStatisticYesterday(workspace: Workspace) = persist {
        DailyOrderStatistic(
            workspace, yesterday, 20, 200_000, 10_000, 20, 2.0, 1.5, 60.0, null, emptyList(),
            PopularProducts(listOf(PopularProductItem(1, "파전", 20.0)), emptyList(), emptyList())
        )
    }

    beforeTest {
        clearMocks(orderService, discordService)
        every { orderService.getAllOrdersByOrderSession(any()) } answers { orderRepository.findAllByOrderSession(firstArg()) }
        every { discordService.sendInsightCardSummary(any(), any(), any()) } returns Unit
    }
    afterTest {
        failingTable?.let { jdbcTemplate.execute("ALTER TABLE $it DROP CONSTRAINT fail_one_workspace") }
        failingTable = null
    }
    afterSpec { context.close() }

    describe("resetAllOrderSession") {
        fun isInUse(table: WorkspaceTable) = tableRepository.findById(table.id).get().orderSession != null
        fun endAtOf(table: WorkspaceTable) = orderSessionRepository.findById(table.orderSession!!.id).get().endAt

        it("한 주점의 세션을 끝내지 못해도 다른 주점의 테이블은 비운다") {
            val before = newTableInUse(newWorkspace())
            val failing = newTableInUse(newWorkspace())
            val after = newTableInUse(newWorkspace())
            failSaving("order_session", "workspace_id <> ${failing.workspace.id} OR end_at IS NULL")

            scheduler.resetAllOrderSession()

            listOf(before, failing, after).filter { isInUse(it) }.map { it.id } shouldContainExactlyInAnyOrder listOf(failing.id)
            endAtOf(before).shouldNotBeNull()
            endAtOf(failing).shouldBeNull()
            endAtOf(after).shouldNotBeNull()
        }

        it("잠깐 난 DB 오류는 다시 시도해서 끝낸다") {
            val table = newTableInUse(newWorkspace())
            var failed = false
            every { orderService.getAllOrdersByOrderSession(any()) } answers {
                if (!failed) {
                    failed = true
                    // repository 메서드가 실패할 때처럼 바깥 트랜잭션을 롤백으로 표시한다
                    transactionTemplate.executeWithoutResult { throw IllegalStateException("잠깐 난 DB 오류") }
                }
                orderRepository.findAllByOrderSession(firstArg())
            }

            scheduler.resetAllOrderSession()

            listOf(table).filter { isInUse(it) } shouldContainExactlyInAnyOrder emptyList()
            endAtOf(table).shouldNotBeNull()
        }
    }

    describe("generateDailyStatistics") {
        it("한 주점의 통계를 저장하지 못해도 다른 주점의 통계는 남긴다") {
            val (before, failing, after) = List(3) { newWorkspace().also(::newOrderYesterday) }
            failSaving("daily_order_statistic", "workspace_id <> ${failing.id}")

            scheduler.generateDailyStatistics()

            statisticRepository.findAllByReferenceDate(yesterday).map { it.workspace.id }
                .filter { it in setOf(before.id, failing.id, after.id) } shouldContainExactlyInAnyOrder listOf(before.id, after.id)
        }
    }

    describe("generateDailyInsightCards") {
        it("한 주점의 카드를 저장하지 못해도 다른 주점의 카드는 남기고, 실패한 주점을 알린다") {
            statisticRepository.deleteAll()
            val (before, failing, after) = List(3) { newWorkspace().also(::newProduct).also(::newStatisticYesterday) }
            failSaving("daily_insight_card", "workspace_id <> ${failing.id}")

            scheduler.generateDailyInsightCards()

            cardRepository.findAllByReferenceDate(yesterday).map { it.workspace.id } shouldContainExactlyInAnyOrder
                listOf(before.id, after.id)
            verify(exactly = 1) { discordService.sendInsightCardSummary(yesterday, 2, listOf(failing.id)) }
        }
    }
})

@Configuration
@EnableTransactionManagement
@EnableJpaAuditing
@EnableJpaRepositories("com.kioschool.kioschoolapi")
@Import(
    Scheduler::class,
    StatisticsCalculator::class,
    ServedTimeReader::class,
    DailyInsightCardGenerationService::class,
    CohortResolver::class,
    InsightScoringService::class,
    InsightProperties::class,
    // 비교하는 주점들의 메뉴까지 지연 로딩하는 지표
    MenuDiversityMetric::class,
)
class MorningBatchTestConfiguration {
    @Bean
    fun dataSource(): DataSource =
        DriverManagerDataSource("jdbc:h2:mem:morning-batch;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")

    @Bean
    fun entityManagerFactory(dataSource: DataSource) = LocalContainerEntityManagerFactoryBean().apply {
        this.dataSource = dataSource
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
    }

    @Bean
    fun transactionManager(entityManagerFactory: EntityManagerFactory) = JpaTransactionManager(entityManagerFactory)

    @Bean
    fun transactionTemplate(transactionManager: PlatformTransactionManager) = TransactionTemplate(transactionManager)

    @Bean
    fun jdbcTemplate(dataSource: DataSource) = JdbcTemplate(dataSource)

    @Bean
    fun orderService(): OrderService = mockk()

    @Bean
    fun discordService(): DiscordService = mockk()
}
