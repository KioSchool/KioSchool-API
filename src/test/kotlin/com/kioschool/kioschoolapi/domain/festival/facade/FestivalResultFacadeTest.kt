package com.kioschool.kioschoolapi.domain.festival.facade

import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkGroup
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkService
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalSource
import com.kioschool.kioschoolapi.domain.festival.dto.SettlementTotalsDto
import com.kioschool.kioschoolapi.domain.festival.dto.UpdateSettlementRequestBody
import com.kioschool.kioschoolapi.domain.festival.entity.FestivalSettlement
import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festival.service.FestivalSettlementService
import com.kioschool.kioschoolapi.domain.festivalpass.facade.FestivalPassGate
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.factory.SampleEntity.SalesItem
import com.kioschool.kioschoolapi.factory.SampleEntity.newSalesOrder
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import org.springframework.dao.DataIntegrityViolationException
import java.time.LocalDate

class FestivalResultFacadeTest : DescribeSpec({
    val userService = mockk<UserService>()
    val workspaceService = mockk<WorkspaceService>()
    val festivalPassService = mockk<FestivalPassService>()
    val benchmarkService = mockk<BenchmarkService>()
    val settlementService = mockk<FestivalSettlementService>()
    val festivalFinder = mockk<FestivalFinder>()
    val orderRepository = mockk<OrderRepository>()
    val sut = FestivalResultFacade(
        FestivalPassGate(userService, workspaceService, festivalPassService), benchmarkService,
        settlementService, festivalFinder, orderRepository
    )

    val date = LocalDate.of(2027, 5, 20)
    val user = SampleEntity.user
    val workspace = SampleEntity.newWorkspace(1)
    val body = UpdateSettlementRequestBody(emptyList(), 0, 0, "", 0)

    fun givenFestival(phase: FestivalPhase) {
        every { festivalFinder.find(1L, any()) } returns listOf(
            FestivalDto(date, date.plusDays(2), FestivalSource.PLANNED, phase, listOf(FestivalDayDto(date, 1, true)))
        )
    }

    beforeTest {
        every { workspaceService.checkAccessible("admin", 1L) } just Runs
        every { workspaceService.getWorkspace(1L) } returns workspace
        every { userService.getUser("admin") } returns user
        every { festivalPassService.checkUnlocked(any(), any(), any()) } just Runs
        every { benchmarkService.getAllTime(workspace) } returns BenchmarkGroup(BenchmarkGroupCode.ALL_TIME, emptyList())
        every { orderRepository.findValidOrders(1L, date.atTime(9, 0), date.plusDays(3).atTime(9, 0)) } returns
            listOf(newSalesOrder(1, date.atTime(19, 0), SalesItem(11, price = 50_000)))
        every { settlementService.find(1L, date) } returns null
        givenFestival(FestivalPhase.ENDED)
    }
    afterTest { clearAllMocks() }

    val calls = mapOf<String, () -> Any>(
        "getResults" to { sut.getResults("admin", 1L, date) },
        "getSettlement" to { sut.getSettlement("admin", 1L, date) },
        "updateSettlement" to { sut.updateSettlement("admin", 1L, date, body) }
    )

    calls.forEach { (name, call) ->
        describe(name) {
            it("접근할 수 없는 주점이면 기록을 읽지 않는다") {
                every { workspaceService.checkAccessible("admin", 1L) } throws
                    CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

                shouldThrow<CustomException> { call() }.errorCode shouldBe ErrorCode.WORKSPACE_INACCESSIBLE

                verify { listOf(festivalFinder, orderRepository, settlementService) wasNot Called }
            }

            it("그 축제가 든 시즌의 패스가 없으면 기록을 읽지 않는다") {
                every { festivalPassService.checkUnlocked(user, workspace, date) } throws
                    CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)

                shouldThrow<CustomException> { call() }.errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED

                verify { listOf(festivalFinder, orderRepository, settlementService) wasNot Called }
            }

            it("그날 시작한 축제가 없으면 404") {
                every { festivalFinder.find(1L, any()) } returns emptyList()

                shouldThrow<CustomException> { call() }.errorCode shouldBe ErrorCode.FESTIVAL_NOT_FOUND
            }

            it("첫날 전이면 막는다") {
                givenFestival(FestivalPhase.UPCOMING)

                shouldThrow<CustomException> { call() }.errorCode shouldBe ErrorCode.FESTIVAL_NOT_STARTED
            }
        }
    }

    it("축제 첫날부터 마지막 날까지의 주문으로 성과를 계산한다") {
        givenFestival(FestivalPhase.ONGOING)

        sut.getResults("admin", 1L, date).run {
            endDate shouldBe date.plusDays(2)
            revenue shouldBe 50_000
        }
    }

    it("저장한 적이 없으면 매출만 든 빈 결산을 준다") {
        sut.getSettlement("admin", 1L, date).run {
            version shouldBe 0
            orderRevenue shouldBe 50_000
            items shouldBe emptyList()
            memo shouldBe ""
            totals shouldBe SettlementTotalsDto(50_000, 0, 50_000, null, null)
        }
    }

    it("저장한 결산을 준다") {
        every { settlementService.find(1L, date) } returns
            FestivalSettlement(workspace, date, reserveAmount = 10_000, memberCount = 4, memo = "메모", version = 3)

        sut.getSettlement("admin", 1L, date).run {
            version shouldBe 3
            memo shouldBe "메모"
            totals.perMember shouldBe 10_000
        }
    }

    it("저장하면 저장한 결산을 준다") {
        every { settlementService.replace(workspace, date, body) } returns FestivalSettlement(workspace, date, version = 1)

        sut.updateSettlement("admin", 1L, date, body).version shouldBe 1
    }

    it("두 기기가 처음으로 같이 저장하면 늦은 쪽을 막는다") {
        every { settlementService.replace(workspace, date, body) } throws DataIntegrityViolationException("duplicate")

        shouldThrow<CustomException> { sut.updateSettlement("admin", 1L, date, body) }
            .errorCode shouldBe ErrorCode.SETTLEMENT_CONFLICT
    }
})
