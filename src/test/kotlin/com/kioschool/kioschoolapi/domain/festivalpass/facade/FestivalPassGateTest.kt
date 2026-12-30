package com.kioschool.kioschoolapi.domain.festivalpass.facade

import com.kioschool.kioschoolapi.domain.festivalpass.service.FestivalPassService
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

class FestivalPassGateTest : DescribeSpec({
    val userService = mockk<UserService>()
    val workspaceService = mockk<WorkspaceService>()
    val festivalPassService = mockk<FestivalPassService>()
    val sut = FestivalPassGate(userService, workspaceService, festivalPassService)

    val date = LocalDate.of(2027, 6, 30)
    val user = SampleEntity.user
    val workspace = SampleEntity.newWorkspace(1)

    beforeTest {
        every { workspaceService.checkAccessible("admin", 1L) } just Runs
        every { workspaceService.getWorkspace(1L) } returns workspace
        every { userService.getUser("admin") } returns user
        every { festivalPassService.checkUnlocked(any(), any(), any()) } just Runs
    }
    afterTest { clearAllMocks() }

    it("들어갈 수 있고 패스가 있으면 주점을 준다") {
        sut.open("admin", 1L, date) shouldBe workspace

        verify { festivalPassService.checkUnlocked(user, workspace, date) }
    }

    it("들어갈 수 없는 주점이면 패스가 있는지 보지 않는다") {
        every { workspaceService.checkAccessible("admin", 1L) } throws CustomException(ErrorCode.WORKSPACE_INACCESSIBLE)

        shouldThrow<CustomException> { sut.open("admin", 1L, date) }.errorCode shouldBe ErrorCode.WORKSPACE_INACCESSIBLE

        verify { festivalPassService wasNot Called }
    }

    it("그 날짜의 패스가 없으면 막는다") {
        every { festivalPassService.checkUnlocked(user, workspace, date) } throws
            CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)

        shouldThrow<CustomException> { sut.open("admin", 1L, date) }.errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED
    }

    it("기간은 시작일과 종료일의 패스를 모두 본다") {
        sut.open("admin", 1L, BusinessPeriod(date.minusDays(2), date)) shouldBe workspace

        verify { festivalPassService.checkUnlocked(user, workspace, date.minusDays(2)) }
        verify { festivalPassService.checkUnlocked(user, workspace, date) }
    }

    it("시작일의 패스만 있으면 다음 시즌에 걸친 기간은 막는다") {
        every { festivalPassService.checkUnlocked(user, workspace, date.plusDays(1)) } throws
            CustomException(ErrorCode.FESTIVAL_PASS_REQUIRED)

        shouldThrow<CustomException> { sut.open("admin", 1L, BusinessPeriod(date, date.plusDays(1))) }
            .errorCode shouldBe ErrorCode.FESTIVAL_PASS_REQUIRED
    }
})
