package com.kioschool.kioschoolapi.domain.festival.facade

import com.kioschool.kioschoolapi.domain.festival.dto.OperatingDayDto
import com.kioschool.kioschoolapi.domain.festival.service.WorkspaceOperatingDayService
import com.kioschool.kioschoolapi.domain.statistics.entity.DailyOrderStatistic
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.common.util.BusinessDay
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeIn
import io.kotest.matchers.shouldBe
import io.mockk.*
import java.time.LocalDate
import java.time.LocalDateTime

class FestivalFacadeTest : DescribeSpec({
    val workspaceService = mockk<WorkspaceService>()
    val workspaceOperatingDayService = mockk<WorkspaceOperatingDayService>()
    val dailyOrderStatisticRepository = mockk<DailyOrderStatisticRepository>()

    val sut = FestivalFacade(workspaceService, workspaceOperatingDayService, dailyOrderStatisticRepository)

    fun statistic(date: LocalDate, orders: Int, revenue: Long) = mockk<DailyOrderStatistic> {
        every { referenceDate } returns date
        every { totalOrders } returns orders
        every { totalRevenue } returns revenue
    }

    afterTest { clearAllMocks() }

    describe("getOperatingDays") {
        it("적은 날짜와 주문이 있던 날을 합쳐 날짜순으로 준다") {
            every { workspaceService.checkAccessible("admin", 1L) } just Runs
            every { workspaceOperatingDayService.getDates(1L) } returns
                listOf(LocalDate.of(2027, 5, 20), LocalDate.of(2027, 5, 21))
            val statistics = listOf(
                statistic(LocalDate.of(2027, 5, 20), 72, 1829000),
                statistic(LocalDate.of(2027, 5, 19), 12, 180000)
            )
            every {
                dailyOrderStatisticRepository.findAllByWorkspaceIdAndTotalOrdersGreaterThan(1L, 0)
            } returns statistics

            sut.getOperatingDays("admin", 1L).days shouldBe listOf(
                OperatingDayDto(LocalDate.of(2027, 5, 19), false, 12, 180000),
                OperatingDayDto(LocalDate.of(2027, 5, 20), true, 72, 1829000),
                OperatingDayDto(LocalDate.of(2027, 5, 21), true, null, null)
            )
        }
    }

    describe("updateOperatingDays") {
        it("저장하면 바뀐 목록을 돌려준다") {
            val workspace = SampleEntity.workspaceWithId(1L)
            val date = LocalDate.of(2027, 5, 25)
            val today = slot<LocalDate>()
            every { workspaceService.checkAccessible("admin", 1L) } just Runs
            every { workspaceService.getWorkspace(1L) } returns workspace
            every {
                workspaceOperatingDayService.replaceNotStarted(workspace, listOf(date), capture(today))
            } just Runs
            every { workspaceOperatingDayService.getDates(1L) } returns listOf(date)
            every {
                dailyOrderStatisticRepository.findAllByWorkspaceIdAndTotalOrdersGreaterThan(1L, 0)
            } returns emptyList()

            val before = BusinessDay.of(LocalDateTime.now())
            val result = sut.updateOperatingDays("admin", 1L, listOf(date))
            val after = BusinessDay.of(LocalDateTime.now())

            result.days shouldBe listOf(OperatingDayDto(date, true, null, null))
            today.captured shouldBeIn listOf(before, after)
            verifyOrder {
                workspaceOperatingDayService.replaceNotStarted(workspace, listOf(date), any())
                workspaceOperatingDayService.getDates(1L)
            }
        }

        it("접근할 수 없는 주점이면 저장하지 않는다") {
            every { workspaceService.checkAccessible("admin", 1L) } throws
                CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            shouldThrow<CustomException> {
                sut.updateOperatingDays("admin", 1L, listOf(LocalDate.of(2027, 5, 25)))
            }

            verify(exactly = 0) { workspaceOperatingDayService.replaceNotStarted(any(), any(), any()) }
        }
    }
})
