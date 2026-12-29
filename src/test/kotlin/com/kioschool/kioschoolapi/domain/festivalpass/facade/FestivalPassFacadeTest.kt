package com.kioschool.kioschoolapi.domain.festivalpass.facade

import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalSource
import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festivalpass.dto.CreateFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassRequestDto
import com.kioschool.kioschoolapi.domain.festivalpass.dto.ReportDepositorNameRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassStatus
import com.kioschool.kioschoolapi.domain.festivalpass.property.FestivalPassProperties
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassSeasonRepository
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassRequestService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.entity.Workspace
import com.kioschool.kioschoolapi.domain.workspace.entity.WorkspaceSetting
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.common.entity.BaseEntity
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import org.springframework.dao.DataIntegrityViolationException
import java.time.LocalDate
import java.time.LocalDateTime

class FestivalPassFacadeTest : DescribeSpec({
    val userService = mockk<UserService>()
    val workspaceService = mockk<WorkspaceService>()
    val festivalPassService = mockk<FestivalPassService>()
    val festivalPassRequestService = mockk<FestivalPassRequestService>()
    val festivalFinder = mockk<FestivalFinder>()
    val properties = FestivalPassProperties()
    val sut = FestivalPassFacade(
        userService,
        workspaceService,
        festivalPassService,
        festivalPassRequestService,
        festivalFinder,
        properties
    )

    val owner = SampleEntity.otherUser.apply { setId(31L) }
    val member = SampleEntity.user.apply { setId(32L) }
    val season = FestivalPassSeason(
        code = "2027-SPRING",
        startsOn = LocalDate.of(2027, 1, 1),
        endsOn = LocalDate.of(2027, 6, 30),
        onSaleFrom = LocalDate.of(2027, 5, 1),
        price = 4900,
        regularPrice = 9900,
        refundPolicyVersion = "2027-01"
    )

    fun status(request: FestivalPassRequestDto? = null) = FestivalPassDto(
        season = "2027-SPRING",
        status = if (request == null) FestivalPassStatus.NONE else FestivalPassStatus.REQUESTED,
        price = 4900,
        regularPrice = 9900,
        expiresOn = season.endsOn,
        issuedAt = null,
        issuedSeasons = emptyList(),
        request = request
    )

    val openRequest = FestivalPassRequestDto(
        id = 77L,
        workspaceId = 207L,
        amount = 4500,
        depositorName = "K207",
        reportedDepositorName = null,
        requestedAt = LocalDateTime.of(2027, 5, 20, 12, 0),
        lastSubmittedAt = LocalDateTime.of(2027, 5, 20, 12, 0),
        overdue = false
    )

    fun body(workspaceId: Long = 208L) = CreateFestivalPassRequestBody(workspaceId, "PRODUCT_PAGE", true)

    fun loginAs(username: String, workspaceId: Long) {
        val user = if (username == "owner") owner else member
        every { userService.getUser(username) } returns user
        every { workspaceService.checkAccessible(username, workspaceId) } just Runs
        every { workspaceService.getWorkspace(workspaceId) } returns Workspace(
            name = "컴공 주점",
            owner = owner,
            workspaceSetting = WorkspaceSetting()
        ).apply { setId(workspaceId) }
    }

    beforeTest {
        properties.account = FestivalPassProperties.Account().apply {
            bankName = "은행"
            bankCode = "999"
            accountNumber = "계좌"
            accountHolder = "예금주"
        }
        every { festivalPassService.findSeasonOnSale(any()) } returns season
        every { festivalFinder.find(any(), any()) } returns emptyList()
    }

    afterTest { clearAllMocks() }

    describe("getPaymentInfo") {
        it("요청이 없으면 이 주점의 이름과 시즌 값을 준다") {
            loginAs("owner", 208L)
            every { festivalPassService.getStatus(owner, any()) } returns status()

            val info = sut.getPaymentInfo("owner", 208L)

            info.amount shouldBe 4900
            info.depositorName shouldBe "K208"
            info.account.bankName shouldBe "은행"
            info.account.bankCode shouldBe "999"
            info.account.accountNumber shouldBe "계좌"
            info.account.accountHolder shouldBe "예금주"
        }

        it("다른 주점에서 열어도 처음 요청의 이름을 준다") {
            loginAs("owner", 208L)
            every { festivalPassService.getStatus(owner, any()) } returns status(openRequest)

            val info = sut.getPaymentInfo("owner", 208L)

            info.depositorName shouldBe "K207"
            info.amount shouldBe 4500
        }

        it("이미 패스를 쓰고 있으면 계좌를 주지 않는다") {
            loginAs("owner", 208L)
            every { festivalPassService.getStatus(owner, any()) } returns
                status().copy(status = FestivalPassStatus.ACTIVE)

            shouldThrow<CustomException> { sut.getPaymentInfo("owner", 208L) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_ALREADY_ACTIVE
        }

        it("파는 시즌이 없으면 살 수 없다고 한다") {
            loginAs("owner", 208L)
            every { festivalPassService.findSeasonOnSale(any()) } returns null

            shouldThrow<CustomException> { sut.getPaymentInfo("owner", 208L) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_NOT_ON_SALE
        }

        it("멤버에게는 계좌를 주지 않는다") {
            loginAs("member", 208L)

            shouldThrow<CustomException> { sut.getPaymentInfo("member", 208L) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_OWNER_ONLY
        }
    }

    describe("계좌 설정이 비어 있으면") {
        // 파는지는 서비스가 정하므로 진짜 서비스를 끼운다
        val seasonRepository = mockk<FestivalPassSeasonRepository>()
        val service = FestivalPassService(seasonRepository, mockk(), mockk(), properties)
        val closed = FestivalPassFacade(
            userService, workspaceService, service, festivalPassRequestService, festivalFinder, properties
        )

        fun closeAccount() {
            loginAs("owner", 208L)
            properties.account.accountNumber = ""
            every {
                seasonRepository.findFirstByStartsOnLessThanEqualAndEndsOnGreaterThanEqual(any(), any())
            } returns season
        }

        it("계좌를 주지 않는다") {
            closeAccount()

            shouldThrow<CustomException> { closed.getPaymentInfo("owner", 208L) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_NOT_ON_SALE
        }

        it("요청을 받지 않는다") {
            closeAccount()

            shouldThrow<CustomException> { closed.submitRequest("owner", body()) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_NOT_ON_SALE

            verify(exactly = 0) { festivalPassRequestService.submit(any(), any(), any(), any(), any(), any()) }
        }
    }

    describe("submitRequest") {
        it("주인이 누르면 요청하고 지금 상태를 준다") {
            loginAs("owner", 208L)
            every { festivalPassRequestService.submit(any(), any(), any(), any(), any(), any()) } just Runs
            every { festivalPassService.getStatus(owner, any()) } returns status(openRequest)

            sut.submitRequest("owner", body()) shouldBe status(openRequest)

            verify(exactly = 1) {
                festivalPassRequestService.submit(
                    owner, match { it.id == 208L }, season, "PRODUCT_PAGE", null, any()
                )
            }
            verify(exactly = 1) { festivalFinder.find(208L, any()) }
        }

        it("축제 중인 주점의 요청에는 진행 중이라고 남긴다") {
            loginAs("owner", 208L)
            val today = BusinessDay.of(LocalDateTime.now())
            every { festivalFinder.find(208L, any()) } returns listOf(
                FestivalDto(
                    startDate = today,
                    endDate = today,
                    season = "2027-SPRING",
                    source = FestivalSource.PLANNED,
                    phase = FestivalPhase.ONGOING,
                    days = listOf(FestivalDayDto(today, 1, false))
                )
            )
            every { festivalPassRequestService.submit(any(), any(), any(), any(), any(), any()) } just Runs
            every { festivalPassService.getStatus(owner, any()) } returns status(openRequest)

            sut.submitRequest("owner", body())

            verify(exactly = 1) {
                festivalPassRequestService.submit(
                    owner, any(), season, "PRODUCT_PAGE", FestivalPhase.ONGOING, any()
                )
            }
        }

        it("멤버는 살 수 없다") {
            loginAs("member", 208L)

            shouldThrow<CustomException> { sut.submitRequest("member", body()) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_OWNER_ONLY

            verify(exactly = 0) { festivalPassRequestService.submit(any(), any(), any(), any(), any(), any()) }
        }

        it("접근할 수 없는 주점이면 요청하지 않는다") {
            loginAs("owner", 208L)
            every { workspaceService.checkAccessible("owner", 208L) } throws
                CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            shouldThrow<CustomException> { sut.submitRequest("owner", body()) }

            verify(exactly = 0) { festivalPassRequestService.submit(any(), any(), any(), any(), any(), any()) }
        }

        it("파는 시즌이 없으면 요청하지 않는다") {
            loginAs("owner", 208L)
            every { festivalPassService.findSeasonOnSale(any()) } returns null

            shouldThrow<CustomException> { sut.submitRequest("owner", body()) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_NOT_ON_SALE

            verify(exactly = 0) { festivalPassRequestService.submit(any(), any(), any(), any(), any(), any()) }
        }

        it("동시에 눌러 유일 조건에 걸리면 지금 상태를 준다") {
            loginAs("owner", 208L)
            every { festivalPassRequestService.submit(any(), any(), any(), any(), any(), any()) } throws
                DataIntegrityViolationException("duplicate")
            every { festivalPassService.getStatus(owner, any()) } returns status(openRequest)

            sut.submitRequest("owner", body()) shouldBe status(openRequest)
        }

        it("유일 조건에 걸렸는데 남은 요청이 없으면 오류를 그대로 던진다") {
            loginAs("owner", 208L)
            val error = DataIntegrityViolationException("not null")
            every { festivalPassRequestService.submit(any(), any(), any(), any(), any(), any()) } throws error
            every { festivalPassService.getStatus(owner, any()) } returns status()

            shouldThrow<DataIntegrityViolationException> { sut.submitRequest("owner", body()) } shouldBe error
        }
    }

    describe("reportDepositorName") {
        it("앞뒤 빈칸을 자른 이름을 넘기고 지금 상태를 준다") {
            loginAs("owner", 208L)
            every { festivalPassRequestService.reportDepositorName(any(), any(), any(), any()) } just Runs
            every { festivalPassService.getStatus(owner, any()) } returns status(openRequest)

            sut.reportDepositorName("owner", 77L, ReportDepositorNameRequestBody(208L, "  김하늘 ")) shouldBe
                status(openRequest)

            verify(exactly = 1) {
                festivalPassRequestService.reportDepositorName(owner, 77L, "김하늘", any())
            }
        }

        it("멤버는 이름을 바꿀 수 없다") {
            loginAs("member", 208L)

            shouldThrow<CustomException> {
                sut.reportDepositorName("member", 77L, ReportDepositorNameRequestBody(208L, "김하늘"))
            }.errorCode shouldBe ErrorCode.FESTIVAL_PASS_OWNER_ONLY

            verify(exactly = 0) { festivalPassRequestService.reportDepositorName(any(), any(), any(), any()) }
        }
    }
})

private fun BaseEntity.setId(id: Long) {
    BaseEntity::class.java.getDeclaredField("id").apply { isAccessible = true }.set(this, id)
}
