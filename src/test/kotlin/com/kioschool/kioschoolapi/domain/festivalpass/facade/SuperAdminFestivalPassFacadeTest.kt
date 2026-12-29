package com.kioschool.kioschoolapi.domain.festivalpass.facade

import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassReasonRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFreeFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassRequestService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import org.springframework.dao.DataIntegrityViolationException
import java.time.LocalDate

class SuperAdminFestivalPassFacadeTest : DescribeSpec({
    val userService = mockk<UserService>()
    val workspaceService = mockk<WorkspaceService>()
    val festivalPassService = mockk<FestivalPassService>()
    val festivalPassRequestService = mockk<FestivalPassRequestService>()
    val sut = SuperAdminFestivalPassFacade(
        userService,
        workspaceService,
        festivalPassService,
        festivalPassRequestService
    )

    val admin = SampleEntity.user.apply { setId(32L) }
    val owner = SampleEntity.otherUser.apply { setId(31L) }
    val workspace = Workspace(
        name = "컴공 주점",
        owner = owner,
        workspaceSetting = WorkspaceSetting()
    ).apply { setId(207L) }
    val season = FestivalPassSeason(
        code = "2027-SPRING",
        startsOn = LocalDate.of(2027, 1, 1),
        endsOn = LocalDate.of(2027, 6, 30),
        onSaleFrom = LocalDate.of(2027, 5, 1),
        price = 4900,
        regularPrice = 9900,
        refundPolicyVersion = "2027-01"
    )

    beforeTest {
        every { userService.getUser("admin-login") } returns admin
        every { workspaceService.getWorkspace(207L) } returns workspace
    }

    afterTest { clearAllMocks() }

    describe("요청 처리") {
        it("처리한 사람의 이름과 다듬은 값을 넘긴다") {
            every { festivalPassRequestService.issue(any(), any(), any(), any()) } just Runs
            every { festivalPassRequestService.markDepositNotFound(any(), any(), any()) } just Runs
            every { festivalPassRequestService.reopen(any(), any(), any()) } just Runs
            every { festivalPassRequestService.refund(any(), any(), any(), any()) } just Runs
            every { festivalPassRequestService.revoke(any(), any(), any(), any()) } just Runs

            sut.issue("admin-login", 77L, IssueFestivalPassRequestBody(" 김하늘 "))
            sut.markDepositNotFound("admin-login", 78L)
            sut.reopen("admin-login", 79L)
            sut.refund("admin-login", 80L, FestivalPassReasonRequestBody(" 중복 입금 "))
            sut.revoke("admin-login", 91L, FestivalPassReasonRequestBody(" 잘못 발급 "))

            verify(exactly = 1) {
                festivalPassRequestService.issue(77L, "김하늘", admin.name, any())
                festivalPassRequestService.markDepositNotFound(78L, admin.name, any())
                festivalPassRequestService.reopen(79L, admin.name, any())
                festivalPassRequestService.refund(80L, "중복 입금", admin.name, any())
                festivalPassRequestService.revoke(91L, "잘못 발급", admin.name, any())
            }
        }

        it("겹쳐서 유일 조건에 걸리면 이미 쓰고 있다고 답한다") {
            every { festivalPassRequestService.issue(any(), any(), any(), any()) } throws
                DataIntegrityViolationException("duplicate")

            shouldThrow<CustomException> { sut.issue("admin-login", 77L, IssueFestivalPassRequestBody("김하늘")) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_ALREADY_ACTIVE
        }
    }

    describe("issueFree") {
        val body = IssueFreeFestivalPassRequestBody(207L, " 행사 지원 ")

        it("주점을 만든 계정에게 파는 시즌의 패스를 준다") {
            every { festivalPassService.findSeasonOnSale(any()) } returns season
            every { festivalPassRequestService.issueFree(any(), any(), any(), any(), any(), any()) } returns 91L

            sut.issueFree("admin-login", body)

            verify(exactly = 1) {
                festivalPassRequestService.issueFree(owner, workspace, season, "행사 지원", admin.name, any())
            }
        }

        it("파는 시즌이 없으면 발급하지 않는다") {
            every { festivalPassService.findSeasonOnSale(any()) } returns null

            shouldThrow<CustomException> { sut.issueFree("admin-login", body) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_NOT_ON_SALE

            verify(exactly = 0) { festivalPassRequestService.issueFree(any(), any(), any(), any(), any(), any()) }
        }

        it("겹쳐서 유일 조건에 걸리면 이미 쓰고 있다고 답한다") {
            every { festivalPassService.findSeasonOnSale(any()) } returns season
            every { festivalPassRequestService.issueFree(any(), any(), any(), any(), any(), any()) } throws
                DataIntegrityViolationException("duplicate")

            shouldThrow<CustomException> { sut.issueFree("admin-login", body) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_ALREADY_ACTIVE
        }
    }
})

private fun BaseEntity.setId(id: Long) {
    BaseEntity::class.java.getDeclaredField("id").apply { isAccessible = true }.set(this, id)
}
