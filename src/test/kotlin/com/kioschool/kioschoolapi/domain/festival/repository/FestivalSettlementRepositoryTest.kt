package com.kioschool.kioschoolapi.domain.festival.repository

import com.kioschool.kioschoolapi.domain.festival.dto.SettlementItemDto
import com.kioschool.kioschoolapi.domain.festival.dto.UpdateSettlementRequestBody
import com.kioschool.kioschoolapi.domain.festival.enums.SettlementItemKind.EXPENSE
import com.kioschool.kioschoolapi.domain.festival.enums.SettlementItemKind.INCOME
import com.kioschool.kioschoolapi.domain.festival.service.FestivalSettlementService
import com.kioschool.kioschoolapi.domain.user.entity.User
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.factory.newH2EntityManagerFactory
import com.kioschool.kioschoolapi.global.common.enums.UserRole
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory
import java.time.LocalDate

/** 항목을 통째로 바꾸는 것은 매핑에 달려 있어 메모리 DB(H2)에 실제로 저장한다. */
class FestivalSettlementRepositoryTest : DescribeSpec({
    val factoryBean = newH2EntityManagerFactory("festival-settlement-repository")
    val entityManager = factoryBean.`object`!!.createEntityManager()
    val repository = JpaRepositoryFactory(entityManager).getRepository(FestivalSettlementRepository::class.java)
    val sut = FestivalSettlementService(repository)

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

    fun newWorkspace(): Workspace {
        val owner = User("owner", "test", "owner", null, UserRole.ADMIN, members = mutableListOf())
        entityManager.persist(owner)
        return Workspace(name = "공대 주점", owner = owner, workspaceSetting = WorkspaceSetting())
            .also { entityManager.persist(it) }
    }

    fun body(version: Int, vararg items: SettlementItemDto) =
        UpdateSettlementRequestBody(items.toList(), reserveAmount = 1_000, memberCount = 12, memo = "메모", version = version)

    fun reload(workspace: Workspace) = run {
        entityManager.flush()
        entityManager.clear()
        sut.find(workspace.id, date)!!
    }

    it("저장한 적이 없으면 null이다") {
        sut.find(newWorkspace().id, date) shouldBe null
    }

    it("처음 저장하면 버전이 1이고, 항목은 보낸 차례대로 남는다") {
        val workspace = newWorkspace()

        sut.replace(workspace, date, body(0, SettlementItemDto(EXPENSE, "재료비", 100, 1), SettlementItemDto(INCOME, "지원금", 200, 2)))

        reload(workspace).run {
            version shouldBe 1
            reserveAmount shouldBe 1_000
            memberCount shouldBe 12
            memo shouldBe "메모"
            items.map { SettlementItemDto.of(it) } shouldBe
                listOf(SettlementItemDto(EXPENSE, "재료비", 100, 1), SettlementItemDto(INCOME, "지원금", 200, 2))
        }
    }

    it("다시 저장하면 항목을 통째로 바꾸고 버전을 올린다") {
        val workspace = newWorkspace()
        sut.replace(workspace, date, body(0, SettlementItemDto(EXPENSE, "재료비", 100, 1), SettlementItemDto(EXPENSE, "대여", 200, 1)))
        reload(workspace)

        sut.replace(workspace, date, body(1, SettlementItemDto(EXPENSE, "술", 300, 1)))

        reload(workspace).run {
            version shouldBe 2
            items.map { it.name } shouldBe listOf("술")
        }
        entityManager.createQuery("SELECT COUNT(i) FROM FestivalSettlementItem i").singleResult shouldBe 1L
    }

    it("그사이 다른 곳에서 고쳤으면 바꾸지 않는다") {
        val workspace = newWorkspace()
        sut.replace(workspace, date, body(0, SettlementItemDto(EXPENSE, "재료비", 100, 1)))

        listOf(0, 2).forEach { version ->
            shouldThrow<CustomException> { sut.replace(workspace, date, body(version)) }
                .errorCode shouldBe ErrorCode.SETTLEMENT_CONFLICT
        }

        reload(workspace).items.map { it.name } shouldBe listOf("재료비")
    }

    it("축제마다 따로 저장한다") {
        val workspace = newWorkspace()
        sut.replace(workspace, date, body(0))

        sut.find(workspace.id, date.plusDays(1)) shouldBe null
    }
})
