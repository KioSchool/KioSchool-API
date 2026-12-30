package com.kioschool.kioschoolapi.domain.festival.facade

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalSource
import com.kioschool.kioschoolapi.domain.festival.dto.OperatingDayDto
import com.kioschool.kioschoolapi.domain.festival.entity.WorkspaceOperatingDay
import com.kioschool.kioschoolapi.domain.festival.repository.WorkspaceOperatingDayRepository
import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festival.service.WorkspaceOperatingDayService
import com.kioschool.kioschoolapi.domain.order.repository.OrderRepository
import com.kioschool.kioschoolapi.domain.statistics.entity.DailyOrderStatistic
import com.kioschool.kioschoolapi.domain.statistics.repository.DailyOrderStatisticRepository
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.user.service.UserService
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
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder
import java.time.LocalDate
import java.time.LocalDateTime

class FestivalFacadeTest : DescribeSpec({
    val workspaceService = mockk<WorkspaceService>()
    val workspaceOperatingDayService = mockk<WorkspaceOperatingDayService>()
    val dailyOrderStatisticRepository = mockk<DailyOrderStatisticRepository>()

    val orderRepository = mockk<OrderRepository>()
    val workspaceOperatingDayRepository = mockk<WorkspaceOperatingDayRepository>()

    val userService = mockk<UserService>()
    val festivalPassService = mockk<FestivalPassService>()

    val sut = FestivalFacade(
        workspaceService,
        workspaceOperatingDayService,
        dailyOrderStatisticRepository,
        FestivalFinder(workspaceOperatingDayRepository, dailyOrderStatisticRepository, orderRepository),
        userService,
        festivalPassService
    )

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

    describe("getOperatingDays 접근 권한") {
        it("접근할 수 없는 주점이면 날짜를 읽지 않는다") {
            every { workspaceService.checkAccessible("admin", 1L) } throws
                CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            shouldThrow<CustomException> { sut.getOperatingDays("admin", 1L) }

            verify(exactly = 0) { workspaceOperatingDayService.getDates(any()) }
            verify(exactly = 0) {
                dailyOrderStatisticRepository.findAllByWorkspaceIdAndTotalOrdersGreaterThan(any(), any())
            }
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

    describe("getFestivals") {
        val may20 = LocalDate.of(2027, 5, 20)
        val workspace = SampleEntity.workspaceWithId(1L)

        beforeTest {
            every { userService.getUser("admin") } returns SampleEntity.user
            every { workspaceService.getWorkspace(1L) } returns workspace
            every { festivalPassService.findUnlockedDates(any(), any(), any()) } returns emptySet()
        }

        it("패스 기간에 시작한 축제만 열렸다고 알리고, 시즌 이름은 주지 않는다") {
            val october = LocalDate.of(2027, 10, 6)
            every { workspaceService.checkAccessible("admin", 1L) } just Runs
            every { workspaceOperatingDayRepository.findAllByWorkspaceIdOrderByOperatingDate(1L) } returns
                listOf(may20, october).map { WorkspaceOperatingDay(workspace, it) }
            every { orderRepository.findValidOrderTimes(1L) } returns emptyList()
            every { dailyOrderStatisticRepository.findManuallyExcludedDates(1L, any()) } returns emptyList()
            every {
                festivalPassService.findUnlockedDates(SampleEntity.user, workspace, listOf(may20, october))
            } returns setOf(may20)

            val result = sut.getFestivals("admin", 1L)

            result.festivals.map { it.unlocked } shouldBe listOf(true, false)
            val json = Jackson2ObjectMapperBuilder.json().build<ObjectMapper>().valueToTree<JsonNode>(result)["festivals"][0]
            json.fieldNames().asSequence().toSet() shouldBe
                setOf("startDate", "endDate", "source", "phase", "days", "unlocked")
        }

        it("주문이 한 건도 없으면 적은 날짜만으로 만든다") {
            every { workspaceService.checkAccessible("admin", 1L) } just Runs
            every { workspaceOperatingDayRepository.findAllByWorkspaceIdOrderByOperatingDate(1L) } returns
                listOf(may20, may20.plusDays(1)).map {
                    WorkspaceOperatingDay(SampleEntity.workspaceWithId(1L), it)
                }
            every { orderRepository.findValidOrderTimes(1L) } returns emptyList()
            every { dailyOrderStatisticRepository.findManuallyExcludedDates(1L, any()) } returns emptyList()

            val festival = sut.getFestivals("admin", 1L).festivals.single().festival

            festival.startDate shouldBe may20
            festival.endDate shouldBe may20.plusDays(1)
            festival.source shouldBe FestivalSource.PLANNED
        }

        it("15건 이상인데 숨긴 날은 사람이 숨긴 날이라 뺀다") {
            every { workspaceService.checkAccessible("admin", 1L) } just Runs
            every { workspaceOperatingDayRepository.findAllByWorkspaceIdOrderByOperatingDate(1L) } returns emptyList()
            every { orderRepository.findValidOrderTimes(1L) } returns
                List(15) { may20.plusDays(2).atTime(20, 0) } + List(15) { may20.plusDays(1).atTime(1, 19) }
            every { dailyOrderStatisticRepository.findManuallyExcludedDates(1L, 15) } returns listOf(may20)

            sut.getFestivals("admin", 1L).festivals.map { it.festival.startDate } shouldBe listOf(may20.plusDays(2))

            verify { dailyOrderStatisticRepository.findManuallyExcludedDates(1L, 15) }
        }

        it("접근할 수 없는 주점이면 주문을 읽지 않는다") {
            every { workspaceService.checkAccessible("admin", 1L) } throws
                CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

            shouldThrow<CustomException> { sut.getFestivals("admin", 1L) }

            verify(exactly = 0) { orderRepository.findValidOrderTimes(any()) }
        }
    }
})
