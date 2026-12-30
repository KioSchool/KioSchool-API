package com.kioschool.kioschoolapi.domain.salesrecord.facade

import com.kioschool.kioschoolapi.domain.benchmark.enums.BenchmarkGroupCode
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkGroup
import com.kioschool.kioschoolapi.domain.benchmark.service.BenchmarkService
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDayDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalDto
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalPhase
import com.kioschool.kioschoolapi.domain.festival.dto.FestivalSource
import com.kioschool.kioschoolapi.domain.festival.service.FestivalFinder
import com.kioschool.kioschoolapi.domain.festival.service.WorkspaceOperatingDayService
import com.kioschool.kioschoolapi.domain.festivalpass.facade.FestivalPassGate
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.salesrecord.dto.PrepQuantityRequest
import com.kioschool.kioschoolapi.domain.salesrecord.service.PrepBase
import com.kioschool.kioschoolapi.domain.salesrecord.service.SalesRecordService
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
import java.time.LocalDate

class PrepQuantityFacadeTest : DescribeSpec({
    val userService = mockk<UserService>()
    val workspaceService = mockk<WorkspaceService>()
    val festivalPassService = mockk<FestivalPassService>()
    val festivalFinder = mockk<FestivalFinder>()
    val workspaceOperatingDayService = mockk<WorkspaceOperatingDayService>()
    val salesRecordService = mockk<SalesRecordService>()
    val benchmarkService = mockk<BenchmarkService>()
    val sut = PrepQuantityFacade(
        FestivalPassGate(userService, workspaceService, festivalPassService), festivalFinder,
        workspaceOperatingDayService, salesRecordService, benchmarkService
    )

    val date = LocalDate.of(2027, 5, 21)
    val user = SampleEntity.user
    val workspace = SampleEntity.newWorkspace(1)

    fun givenDays(vararg days: FestivalDayDto) {
        every { festivalFinder.find(1L, any()) } returns days.map {
            FestivalDto(it.date, it.date, FestivalSource.PLANNED, FestivalPhase.ENDED, listOf(it))
        }
    }

    fun day(date: LocalDate, orderCount: Int = 20, closed: Boolean = true) = FestivalDayDto(date, orderCount, closed)

    beforeTest {
        every { workspaceService.checkAccessible("admin", 1L) } just Runs
        every { workspaceService.getWorkspace(1L) } returns workspace
        every { userService.getUser("admin") } returns user
        every { festivalPassService.checkUnlocked(any(), any(), any()) } just Runs
        every { workspaceOperatingDayService.getDates(1L) } returns emptyList()
        every { benchmarkService.getSimilarTables(workspace, date) } returns
            BenchmarkGroup(BenchmarkGroupCode.SIMILAR_TABLES, emptyList())
        every { salesRecordService.getPrepBase(1L, any()) } answers {
            val day = secondArg<FestivalDayDto>()
            PrepBase(day.date, day.closed, listOf(newSalesOrder(1, day.date.atTime(19, 0), SalesItem(11))), emptyList())
        }
    }
    afterTest { clearAllMocks() }

    fun get() = sut.getPrepQuantities("admin", 1L, PrepQuantityRequest(date, null, null, null))

    it("접근할 수 없는 주점이면 기록을 읽지 않는다") {
        every { workspaceService.checkAccessible("admin", 1L) } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

        shouldThrow<CustomException> { get() }.errorCode shouldBe ErrorCode.WORKSPACE_INACCESSIBLE

        verify { listOf(festivalFinder, salesRecordService, benchmarkService) wasNot Called }
    }

    it("그날의 패스가 없으면 기록을 읽지 않는다") {
        every { festivalPassService.checkUnlocked(user, workspace, date) } throws
            CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)

        shouldThrow<CustomException> { get() }.errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED

        verify { listOf(festivalFinder, salesRecordService, benchmarkService) wasNot Called }
    }

    it("쉰 날과 그날을 건너뛰고 바로 앞 영업일을 쓴다") {
        givenDays(day(date.minusDays(3)), day(date.minusDays(2)), day(date.minusDays(1), orderCount = 0), day(date))

        get().base?.date shouldBe date.minusDays(2)
    }

    it("15건이 안 되는 날은 다른 영업일이 없을 때만 쓴다") {
        givenDays(day(date.minusDays(2)), day(date.minusDays(1), orderCount = 14))
        get().base?.date shouldBe date.minusDays(2)

        givenDays(day(date.minusDays(2), orderCount = 3), day(date.minusDays(1), orderCount = 1))
        get().base?.date shouldBe date.minusDays(1)
    }

    it("아직 안 끝난 영업일도 쓴다") {
        givenDays(day(date.minusDays(1), closed = false))

        get().base?.closed shouldBe false
    }

    it("일주일 전까지만 찾는다") {
        givenDays(day(date.minusDays(7)))
        get().base?.date shouldBe date.minusDays(7)

        givenDays(day(date.minusDays(8)))
        get().base shouldBe null
    }

    it("적어 둔 축제의 마지막 날만 마지막 날로 본다") {
        givenDays(day(date.minusDays(1)))

        every { workspaceOperatingDayService.getDates(1L) } returns listOf(date.minusDays(1), date)
        get().lastDayIncreaseShare shouldBe 0.8

        every { workspaceOperatingDayService.getDates(1L) } returns listOf(date.minusDays(1), date, date.plusDays(1))
        get().lastDayIncreaseShare shouldBe null

        every { workspaceOperatingDayService.getDates(1L) } returns emptyList()
        get().lastDayIncreaseShare shouldBe null

        // 하루짜리 행사는 전날보다 느는 마지막 날이 아니다
        every { workspaceOperatingDayService.getDates(1L) } returns listOf(date.minusDays(3), date)
        get().lastDayIncreaseShare shouldBe null
    }
})
