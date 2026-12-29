package com.kioschool.kioschoolapi.domain.salesrecord.facade

import com.kioschool.kioschoolapi.domain.festivalpass.facade.FestivalPassGate
import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
import com.kioschool.kioschoolapi.domain.salesrecord.dto.HalfHourlyMenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.MenuSalesDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutSummaryDto
import com.kioschool.kioschoolapi.domain.salesrecord.dto.SoldOutsDto
import com.kioschool.kioschoolapi.domain.salesrecord.service.SalesRecordService
import com.kioschool.kioschoolapi.domain.user.service.UserService
import com.kioschool.kioschoolapi.domain.workspace.service.WorkspaceService
import com.kioschool.kioschoolapi.factory.SampleEntity
import com.kioschool.kioschoolapi.global.common.util.BusinessPeriod
import com.kioschool.kioschoolapi.global.error.ErrorCode
import com.kioschool.kioschoolapi.global.error.exception.CustomException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.*
import java.time.LocalDate

class SalesRecordFacadeTest : DescribeSpec({
    val userService = mockk<UserService>()
    val workspaceService = mockk<WorkspaceService>()
    val festivalPassService = mockk<FestivalPassService>()
    val salesRecordService = mockk<SalesRecordService>()
    val sut = SalesRecordFacade(workspaceService, FestivalPassGate(userService, workspaceService, festivalPassService), salesRecordService)

    val date = LocalDate.of(2027, 5, 20)
    val user = SampleEntity.user
    val workspace = SampleEntity.newWorkspace(1)

    beforeTest {
        every { workspaceService.checkAccessible("admin", 1L) } just Runs
        every { workspaceService.getWorkspace(1L) } returns workspace
        every { userService.getUser("admin") } returns user
        every { festivalPassService.checkUnlocked(any(), any(), any()) } just Runs
    }
    afterTest { clearAllMocks() }

    fun givenInaccessible() {
        every { workspaceService.checkAccessible("admin", 1L) } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)
    }

    fun givenLocked(date: LocalDate) {
        every { festivalPassService.checkUnlocked(user, workspace, date) } throws
            CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)
    }

    describe("getMenuSales") {
        it("접근할 수 없는 주점이면 기록을 읽지 않는다") {
            givenInaccessible()

            shouldThrow<CustomException> { sut.getMenuSales("admin", 1L, date, date) }
                .errorCode shouldBe ErrorCode.WORKSPACE_INACCESSIBLE

            verify { salesRecordService wasNot Called }
        }

        it("패스가 없어도 준다") {
            val sales = MenuSalesDto(0, emptyList())
            every { salesRecordService.getMenuSales(1L, BusinessPeriod(date, date.plusDays(1))) } returns sales

            sut.getMenuSales("admin", 1L, date, date.plusDays(1)) shouldBe sales

            verify { festivalPassService wasNot Called }
        }
    }

    describe("getHalfHourlyMenuSales") {
        it("접근할 수 없는 주점이면 기록을 읽지 않는다") {
            givenInaccessible()

            shouldThrow<CustomException> { sut.getHalfHourlyMenuSales("admin", 1L, date) }
                .errorCode shouldBe ErrorCode.WORKSPACE_INACCESSIBLE

            verify { salesRecordService wasNot Called }
        }

        it("그날의 패스가 없으면 기록을 읽지 않는다") {
            givenLocked(date)

            shouldThrow<CustomException> { sut.getHalfHourlyMenuSales("admin", 1L, date) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED

            verify { salesRecordService wasNot Called }
        }

        it("패스가 있으면 준다") {
            val sales = HalfHourlyMenuSalesDto(date, emptyList())
            every { salesRecordService.getHalfHourlyMenuSales(1L, date) } returns sales

            sut.getHalfHourlyMenuSales("admin", 1L, date) shouldBe sales
        }
    }

    describe("getSoldOutSummary") {
        it("접근할 수 없는 주점이면 기록을 읽지 않는다") {
            givenInaccessible()

            shouldThrow<CustomException> { sut.getSoldOutSummary("admin", 1L, date) }
                .errorCode shouldBe ErrorCode.WORKSPACE_INACCESSIBLE

            verify { salesRecordService wasNot Called }
        }

        it("패스가 없어도 준다") {
            val summary = SoldOutSummaryDto(date, 0, null, null)
            every { salesRecordService.getSoldOutSummary(1L, date) } returns summary

            sut.getSoldOutSummary("admin", 1L, date) shouldBe summary

            verify { festivalPassService wasNot Called }
        }
    }

    describe("getSoldOuts") {
        it("접근할 수 없는 주점이면 기록을 읽지 않는다") {
            givenInaccessible()

            shouldThrow<CustomException> { sut.getSoldOuts("admin", 1L, date, date) }
                .errorCode shouldBe ErrorCode.WORKSPACE_INACCESSIBLE

            verify { salesRecordService wasNot Called }
        }

        it("시작일의 패스가 없으면 기록을 읽지 않는다") {
            givenLocked(date)

            shouldThrow<CustomException> { sut.getSoldOuts("admin", 1L, date, date.plusDays(2)) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED

            verify { salesRecordService wasNot Called }
        }

        it("종료일의 패스가 없으면 시작일의 패스가 있어도 막는다") {
            givenLocked(date.plusDays(2))

            shouldThrow<CustomException> { sut.getSoldOuts("admin", 1L, date, date.plusDays(2)) }
                .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED

            verify { salesRecordService wasNot Called }
        }

        it("패스가 있으면 준다") {
            val soldOuts = SoldOutsDto(emptyList())
            every { salesRecordService.getSoldOuts(1L, BusinessPeriod(date, date.plusDays(2))) } returns soldOuts

            sut.getSoldOuts("admin", 1L, date, date.plusDays(2)) shouldBe soldOuts
        }
    }
})
