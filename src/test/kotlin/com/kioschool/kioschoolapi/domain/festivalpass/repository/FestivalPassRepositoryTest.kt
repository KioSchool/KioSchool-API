package com.kioschool.kioschoolapi.domain.festivalpass.repository

import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPass
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassRequest
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy
import org.springframework.boot.orm.jpa.hibernate.SpringImplicitNamingStrategy
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 쿼리 조건은 mock으로 확인할 수 없어 메모리 DB(H2)에 실제로 실행한다(CustomOrderRepositoryTest와 같은 방식).
 * 테이블은 엔티티로 만들므로 Liquibase changelog나 PostgreSQL 전용 동작은 검증하지 않는다.
 */
class FestivalPassRepositoryTest : DescribeSpec({
    val factoryBean = LocalContainerEntityManagerFactoryBean().apply {
        dataSource = DriverManagerDataSource("jdbc:h2:mem:festival-pass-repository;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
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
    val passRepository = repositoryFactory.getRepository(FestivalPassRepository::class.java)
    val requestRepository = repositoryFactory.getRepository(FestivalPassRequestRepository::class.java)

    beforeEach { entityManager.transaction.begin() }
    afterEach {
        entityManager.transaction.rollback()
        entityManager.clear()
    }
    afterSpec {
        entityManager.close()
        factoryBean.destroy()
    }

    val now = LocalDateTime.of(2027, 5, 20, 12, 0)
    val threshold = now.minusMinutes(40)

    fun <T : BaseEntity> persist(entity: T): T = entity.apply {
        createdAt = now
        updatedAt = now
        entityManager.persist(this)
    }

    fun newUser(loginId: String) = persist(
        User(
            loginId = loginId,
            loginPassword = "test",
            name = loginId,
            email = null,
            role = UserRole.ADMIN,
            members = mutableListOf()
        )
    )

    fun newSeason(code: String, startsOn: LocalDate) = persist(
        FestivalPassSeason(
            code = code,
            startsOn = startsOn,
            endsOn = startsOn.plusMonths(6).minusDays(1),
            onSaleFrom = startsOn,
            price = 4900,
            regularPrice = 9900,
            refundPolicyVersion = "2027-01"
        )
    )

    describe("findIssued") {
        it("취소한 패스와 남의 패스는 빼고 시즌 시작일 순으로 준다") {
            val user = newUser("owner")
            val spring = newSeason("2027-SPRING", LocalDate.of(2027, 1, 1))
            val fall = newSeason("2026-FALL", LocalDate.of(2026, 7, 1))
            val revokedSeason = newSeason("2026-SPRING", LocalDate.of(2026, 1, 1))

            fun pass(owner: User, season: FestivalPassSeason) = persist(
                FestivalPass(
                    user = owner,
                    season = season,
                    request = null,
                    workspaceId = 207L,
                    workspaceName = "컴공 주점",
                    issuedAt = now,
                    issuedBy = "관리자"
                )
            )
            val springPass = pass(user, spring)
            val fallPass = pass(user, fall)
            pass(user, revokedSeason).revokedAt = now
            pass(newUser("other"), spring)

            passRepository.findIssued(user.id).map { it.id } shouldBe listOf(fallPass.id, springPass.id)
        }
    }

    describe("findAllIssuedInSeasonsBetween") {
        it("그 기간에 걸친 시즌의 취소하지 않은 패스를 준다") {
            fun pass(name: String, startsOn: LocalDate) = persist(
                FestivalPass(newUser(name), newSeason(name, startsOn), null, 207L, "컴공 주점", now, "관리자")
            )
            val spring = pass("spring", LocalDate.of(2027, 1, 1))
            val fall = pass("fall", LocalDate.of(2027, 7, 1))
            pass("revoked", LocalDate.of(2027, 1, 1)).revokedAt = now
            entityManager.flush()

            fun find(since: LocalDate, until: LocalDate) =
                passRepository.findAllIssuedInSeasonsBetween(since, until).map { it.id }.toSet()

            find(LocalDate.of(2027, 5, 16), LocalDate.of(2027, 5, 23)) shouldBe setOf(spring.id)
            find(LocalDate.of(2027, 6, 28), LocalDate.of(2027, 7, 5)) shouldBe setOf(spring.id, fall.id)
        }
    }

    describe("재알림") {
        fun newRequest(
            lastSubmittedAt: LocalDateTime,
            status: FestivalPassRequestStatus = FestivalPassRequestStatus.REQUESTED,
            remindedAt: LocalDateTime? = null
        ): FestivalPassRequest {
            val key = "u${System.nanoTime()}"
            return persist(
                FestivalPassRequest(
                    user = newUser(key),
                    season = newSeason(key, LocalDate.of(2027, 1, 1)),
                    workspaceId = 207L,
                    workspaceName = "컴공 주점",
                    amount = 4900,
                    depositorName = "K207",
                    status = status,
                    source = "TABLE_LIMIT",
                    refundPolicyVersion = "2027-01",
                    phase = null,
                    requestedAt = lastSubmittedAt,
                    lastSubmittedAt = lastSubmittedAt
                ).also { it.remindedAt = remindedAt }
            )
        }

        it("보낸 것, 아직 이른 것, 확인 중이 아닌 것은 빼고 준다") {
            val due = newRequest(threshold)
            newRequest(threshold.minusMinutes(5), remindedAt = now.minusMinutes(1))
            newRequest(threshold.plusSeconds(1))
            newRequest(threshold.minusMinutes(5), status = FestivalPassRequestStatus.DEPOSIT_NOT_FOUND)

            requestRepository.findAllNotReminded(threshold).map { it.id } shouldBe listOf(due.id)
        }

        it("markReminded는 한 번만 1을 준다") {
            val due = newRequest(threshold)

            requestRepository.markReminded(due.id, now, threshold) shouldBe 1
            requestRepository.markReminded(due.id, now, threshold) shouldBe 0
        }

        it("목록을 읽은 뒤 다시 누른 요청은 잡지 않는다") {
            val resubmitted = newRequest(threshold.plusSeconds(1))

            requestRepository.markReminded(resubmitted.id, now, threshold) shouldBe 0
        }
    }
})
