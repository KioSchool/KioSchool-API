package com.kioschool.kioschoolapi.domain.festivalpass.facade

import com.kioschool.kioschoolapi.domain.benchmark.service.DailySalesSurvey
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalSource
import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festival.service.FestivalPosition
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassVisit
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassVisits
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassWorkspaceDto
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPass
import com.kioschool.kioschoolapi.domain.festivalpass.enums.FestivalPassRequestStatus
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassRequestRepository
import com.kioschool.kioschoolapi.domain.festivalpass.repository.FestivalPassSeasonRepository
import com.kioschool.kioschoolapi.domain.festivalpass.service.fixturePass
import com.kioschool.kioschoolapi.domain.festivalpass.service.fixtureRequest
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.festivalpass.dto.FestivalPassReasonRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.dto.IssueFreeFestivalPassRequestBody
import com.kioschool.kioschoolapi.domain.festivalpass.entity.FestivalPassSeason
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassRequestService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassVisitReader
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

class SuperAdminFestivalPassFacadeTest : DescribeSpec({
    val userService = mockk<UserService>()
    val workspaceService = mockk<WorkspaceService>()
    val festivalPassService = mockk<FestivalPassService>()
    val festivalPassRequestService = mockk<FestivalPassRequestService>()
    val requestRepository = mockk<FestivalPassRequestRepository>()
    val passRepository = mockk<FestivalPassRepository>()
    val seasonRepository = mockk<FestivalPassSeasonRepository>()
    val dailyOrderStatisticRepository = mockk<DailyOrderStatisticRepository>()
    val festivalFinder = mockk<FestivalFinder>()
    val visitReader = mockk<FestivalPassVisitReader>()
    val sut = SuperAdminFestivalPassFacade(
        userService,
        workspaceService,
        festivalPassService,
        festivalPassRequestService,
        requestRepository,
        passRepository,
        seasonRepository,
        dailyOrderStatisticRepository,
        festivalFinder,
        visitReader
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
    ).apply { setId(3L) }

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
            every { festivalPassRequestService.cancel(any(), any(), any()) } just Runs
            every { festivalPassRequestService.refund(any(), any(), any(), any()) } just Runs
            every { festivalPassRequestService.revoke(any(), any(), any(), any()) } just Runs
            every { festivalPassRequestService.refundPass(any(), any(), any(), any()) } just Runs

            sut.issue("admin-login", 77L, IssueFestivalPassRequestBody(" 김하늘 "))
            sut.markDepositNotFound("admin-login", 78L)
            sut.reopen("admin-login", 79L)
            sut.cancel("admin-login", 81L)
            sut.refund("admin-login", 80L, FestivalPassReasonRequestBody(" 중복 입금 "))
            sut.revoke("admin-login", 91L, FestivalPassReasonRequestBody(" 잘못 발급 "))
            sut.refundPass("admin-login", 92L, FestivalPassReasonRequestBody(" 축제가 취소됨 "))

            verify(exactly = 1) {
                festivalPassRequestService.issue(77L, "김하늘", admin.name, any())
                festivalPassRequestService.markDepositNotFound(78L, admin.name, any())
                festivalPassRequestService.reopen(79L, admin.name, any())
                festivalPassRequestService.cancel(81L, admin.name, any())
                festivalPassRequestService.refund(80L, "중복 입금", admin.name, any())
                festivalPassRequestService.revoke(91L, "잘못 발급", admin.name, any())
                festivalPassRequestService.refundPass(92L, "축제가 취소됨", admin.name, any())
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

        it("계좌 설정이 비어 있으면 발급하지 않는다") {
            // 파는지는 서비스가 정하므로 진짜 서비스를 끼운다
            every {
                seasonRepository.findFirstByStartsOnLessThanEqualAndEndsOnGreaterThanEqual(any(), any())
            } returns season
            val closed = SuperAdminFestivalPassFacade(
                userService,
                workspaceService,
                FestivalPassService(seasonRepository, requestRepository, passRepository),
                festivalPassRequestService,
                requestRepository,
                passRepository,
                seasonRepository,
                dailyOrderStatisticRepository,
                festivalFinder,
                visitReader
            )

            shouldThrow<CustomException> { closed.issueFree("admin-login", body) }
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

    describe("getRequests") {
        it("확인할 입금에 축제 며칠째인지 붙이고, 같은 주점의 축제는 한 번만 센다") {
            val today = BusinessDay.of(LocalDateTime.now())
            val requests = listOf(
                fixtureRequest(11L, FestivalPassRequestStatus.REQUESTED, workspaceId = 207L, user = owner),
                fixtureRequest(12L, FestivalPassRequestStatus.REQUESTED, workspaceId = 207L),
                fixtureRequest(13L, FestivalPassRequestStatus.REQUESTED, workspaceId = 208L)
            )
            every { requestRepository.findAllByStatusWithUser(FestivalPassRequestStatus.REQUESTED) } returns requests
            every { festivalFinder.find(207L, any()) } returns listOf(
                FestivalDto(
                    startDate = today,
                    endDate = today,
                    source = FestivalSource.PLANNED,
                    phase = FestivalPhase.ONGOING,
                    days = listOf(FestivalDayDto(today, 1, false))
                )
            )
            every { festivalFinder.find(208L, any()) } returns emptyList()

            val result = sut.getRequests(FestivalPassRequestStatus.REQUESTED)

            result.map { it.id } shouldBe listOf(11L, 12L, 13L)
            result.map { it.season } shouldBe List(3) { "2027-SPRING" }
            result[0].ownerName shouldBe owner.name
            result[0].workspace shouldBe FestivalPassWorkspaceDto(207L, "컴공 주점")
            result[0].festival shouldBe FestivalPosition(FestivalPhase.ONGOING, 1, null)
            result[2].festival shouldBe null
            verify(exactly = 1) { festivalFinder.find(207L, any()) }
        }
    }

    describe("getSummary") {
        val requestedAt = LocalDateTime.of(2027, 5, 9, 20, 0)

        fun stubToday(vararg passes: FestivalPass) {
            every { requestRepository.findAllByStatusWithUser(FestivalPassRequestStatus.REQUESTED) } returns listOf(
                fixtureRequest(11L, FestivalPassRequestStatus.REQUESTED, requestedAt = requestedAt),
                fixtureRequest(12L, FestivalPassRequestStatus.REQUESTED, requestedAt = requestedAt.plusHours(1))
            )
            every {
                passRepository.findAllByRevokedAtIsNullAndIssuedAtGreaterThanEqualAndIssuedAtLessThan(any(), any())
            } returns passes.toList()
        }

        it("파는 시즌이 없으면 시즌은 비우고 판매 숫자는 0이다") {
            stubToday()
            every { festivalPassService.findSeasonOnSale(any()) } returns null

            val summary = sut.getSummary()

            summary.pendingCount shouldBe 2
            summary.oldestRequestedAt shouldBe requestedAt
            summary.season shouldBe null
            summary.soldCount shouldBe 0
            summary.revenue shouldBe 0L
            summary.dailySalesSurvey.surveyedUntil shouldBe DailySalesSurvey.SURVEYED_UNTIL
        }

        it("오늘 발급한 수와 파는 시즌의 판매를 센다") {
            val issued = fixtureRequest(13L, FestivalPassRequestStatus.ISSUED, handledAt = requestedAt)
            stubToday(fixturePass(21L, issued), fixturePass(22L))
            every { festivalPassService.findSeasonOnSale(any()) } returns season
            every { requestRepository.findAllBySeasonIdWithUser(3L) } returns listOf(
                issued, fixtureRequest(14L, FestivalPassRequestStatus.REFUNDED, handledAt = requestedAt)
            )

            val summary = sut.getSummary()
            val today = BusinessDay.of(LocalDateTime.now())

            summary.issuedTodayCount shouldBe 2
            summary.freeIssuedTodayCount shouldBe 1
            summary.season shouldBe "2027-SPRING"
            summary.soldCount shouldBe 1
            summary.revenue shouldBe 4900L
            verify {
                passRepository.findAllByRevokedAtIsNullAndIssuedAtGreaterThanEqualAndIssuedAtLessThan(
                    BusinessDay.startOf(today), BusinessDay.endOf(today)
                )
            }
        }
    }

    describe("getFunnel") {
        it("GA의 방문 기록과 그 시즌의 입금 요청을 합쳐 센다") {
            val request = fixtureRequest(1, FestivalPassRequestStatus.REQUESTED, workspaceId = 7)
            every { seasonRepository.findByCode("2027-SPRING") } returns season
            every { visitReader.read(season, any()) } returns FestivalPassVisits(listOf(FestivalPassVisit(8, "mail", false)))
            every { requestRepository.findAllBySeasonIdWithUser(season.id) } returns listOf(request)

            val funnel = sut.getFunnel("2027-SPRING")

            funnel.viewedWorkspaceCount shouldBe 2
            funnel.checkoutOpenedWorkspaceCount shouldBe 1
        }

        it("없는 시즌이면 거절한다") {
            every { seasonRepository.findByCode("2020-SPRING") } returns null

            shouldThrow<CustomException> { sut.getFunnel("2020-SPRING") }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_NOT_ON_SALE
        }
    }

    describe("getSales") {
        it("그 시즌의 요청과 패스, 문을 연 주점 수로 계산한다") {
            every { seasonRepository.findByCode("2027-SPRING") } returns season
            every { requestRepository.findAllBySeasonIdWithUser(3L) } returns emptyList()
            every { passRepository.findAllBySeasonIdWithUserAndSeason(3L) } returns emptyList()
            every {
                dailyOrderStatisticRepository.countOpenedWorkspaces(season.startsOn, season.endsOn)
            } returns 44

            sut.getSales("2027-SPRING").openedWorkspaceCount shouldBe 44
        }

        it("없는 시즌은 살 수 없다고 답한다") {
            every { seasonRepository.findByCode("2030-FALL") } returns null

            shouldThrow<CustomException> { sut.getSales("2030-FALL") }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_NOT_ON_SALE
        }
    }
})

private fun BaseEntity.setId(id: Long) {
    BaseEntity::class.java.getDeclaredField("id").apply { isAccessible = true }.set(this, id)
}
